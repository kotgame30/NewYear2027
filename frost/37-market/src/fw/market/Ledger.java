package fw.market;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** All mutations and the commit point run on the server thread. Player snapshots are redo records,
 * never a second spendable inventory. No coins, inventories or statistics are imported on startup. */
public final class Ledger {
    private static Path file;
    private static MinecraftServer owner;
    private static CompoundTag state;
    private static boolean writing,failed;
    private static long time;
    private static final String WAIT="Расчёт недоступен. Попробуй позже.";
    static void start(MinecraftServer server) throws IOException {
        owner=server;failed=false;writing=false;
        file=server.getWorldPath(LevelResource.ROOT).resolve("frost-market.nbt");
        if(Files.notExists(file)){
            state=new CompoundTag();state.putInt("format",1);write(file,state);
        }else{
            state=NbtIo.readCompressed(file,NbtAccounter.create(128L*1024*1024));
            if(state.getInt("format")!=1)throw new IOException("Unknown FrostMarket journal format");
        }
        time=state.getLong("active");
        if(state.contains("settling")){
            replay();
            System.out.println("[FrostMarket] Recovered interrupted settlement");
        }
    }
    static boolean live(MinecraftServer server){return owner!=null&&owner==server&&!failed;}
    static void stop(){
        if(owner!=null&&!failed)checkpoint();
        owner=null;state=null;time=0;
    }
    static CompoundTag data(){return state;}
    static long now(){return time;}
    static void tick(){
        if(++time%600==0)checkpoint();
    }
    static void checkpoint(){
        try{state.putLong("active",time);write(file,state);}
        catch(IOException ex){lock(ex);}
    }
    private static void lock(Exception ex){
        failed=true;
        System.err.println("[FrostMarket] Cannot persist settlement. Restart required.");
        ex.printStackTrace();
        owner.halt(false);
    }
    private static void write(Path path,CompoundTag data)throws IOException{
        Files.createDirectories(path.getParent());
        Path tmp=Files.createTempFile(path.getParent(),".market-",".tmp");
        try{
            NbtIo.writeCompressed(data,tmp);
            try(var c=FileChannel.open(tmp,StandardOpenOption.WRITE)){c.force(true);}
            Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    private static void replay()throws IOException{
        var rows=state.getCompound("settling");
        for(String id:rows.getAllKeys()){
            var after=rows.getCompound(id);
            if(!UUID.fromString(id).equals(after.getUUID("UUID"))||!after.contains("Inventory",Tag.TAG_LIST))
                throw new IOException("Invalid settlement snapshot");
            write(owner.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id+".dat"),after);
        }
        var done=state.copy();done.remove("settling");
        write(file,done);state=done;
    }
    interface PairOp {String run(CompoundTag root,Bag a,Bag b);}
    static String commit(ServerPlayer p,BiFunction<CompoundTag,Bag,String> op){
        return apply(new ServerPlayer[]{p},(root,a,b)->op.apply(root,a));
    }
    static String pair(ServerPlayer p,ServerPlayer q,PairOp op){
        if(p.getUUID().equals(q.getUUID()))return "Нужен другой игрок.";
        return apply(new ServerPlayer[]{p,q},op);
    }
    static String update(Function<CompoundTag,String> op){
        return apply(new ServerPlayer[0],(root,a,b)->op.apply(root));
    }
    private static String apply(ServerPlayer[] players,PairOp op){
        if(writing||owner==null||!owner.isSameThread()||failed)return WAIT;
        for(var p:players)if(!Market.ready(p))return WAIT;
        writing=true;
        Bag[] before=new Bag[2],bags=new Bag[2];
        boolean touched=false,published=false;
        try{
            CompoundTag next=state.copy();
            for(int i=0;i<players.length;i++){
                before[i]=Bag.of(players[i]);bags[i]=Bag.of(players[i]);
            }
            String error=op.run(next,bags[0],bags[1]);if(error!=null)return error;
            for(int i=0;i<players.length;i++){
                if(!Market.ready(players[i])||!before[i].matches(players[i]))return "Инвентарь изменился.";
                if(!bags[i].valid(players[i]))return "Не удалось безопасно сохранить вещи.";
            }
            CompoundTag rows=new CompoundTag();
            for(int i=0;i<players.length;i++){
                touched=true;
                var p=players[i];bags[i].apply(p);
                rows.put(p.getStringUUID(),p.saveWithoutId(new CompoundTag()));
            }
            next.putLong("active",time);
            if(touched)next.put("settling",rows);
            write(file,next); // Durable decision: recover ALL post-images, even if one .dat was replaced.
            published=true;state=next;
            if(touched)replay();
            for(var p:players)p.inventoryMenu.broadcastChanges();
            return null;
        }catch(Exception ex){
            if(published){lock(ex);return null;}
            if(touched)for(int i=0;i<players.length;i++)before[i].apply(players[i]);
            System.err.println("[FrostMarket] Aborted before commit");ex.printStackTrace();
            return WAIT;
        }finally{writing=false;}
    }

    /** Source must supply a globally stable, namespaced reward id. No link to WinterStats. */
    public static String rewardOnce(MinecraftServer server,UUID who,int amount,String sourceId){
        if(!live(server)||!server.isSameThread()||sourceId==null||sourceId.isBlank()||sourceId.length()>128
            ||amount<=0||amount>37*Cash.CAP||who==null)return WAIT;
        return update(root->{queue(root,who,amount,"grant-"+sourceId);return null;});
    }
    static void queue(CompoundTag root,UUID payee,int sum,String id){
        if(sum<=0||sum>37*Cash.CAP)throw new IllegalArgumentException("Invalid reward");
        var receipts=root.getCompound("receipts");
        if(receipts.contains(id))return;
        receipts.putBoolean(id,true);root.put("receipts",receipts);
        var pending=root.getCompound("pending");var entry=new CompoundTag();
        entry.putUUID("to",payee);entry.putInt("amount",sum);pending.put(id,entry);root.put("pending",pending);
    }
    static boolean pendingBoard(CompoundTag root,UUID buyer){
        var rows=root.getCompound("pending");
        for(String id:rows.getAllKeys())if(id.startsWith("board-return-")&&buyer.equals(rows.getCompound(id).getUUID("to")))return true;
        return false;
    }
    static void collect(ServerPlayer p,boolean board){
        var rows=state.getCompound("pending");
        for(String id:rows.getAllKeys()){
            if(board!=id.startsWith("board-return-"))continue;
            var row=rows.getCompound(id);
            if(!row.getUUID("to").equals(p.getUUID()))continue;
            int amount=row.getInt("amount");
            String err=commit(p,(root,b)->{
                var active=root.getCompound("pending");
                if(!active.contains(id)||board&&!Page.atBoard(p))return WAIT;
                if(!b.credit(amount))return "Нужно место для "+amount+" монет. Выплата сохранена.";
                active.remove(id);return null;
            });
            if(err==null)Page.message(p,(board?"Возврат · +":"Награда · +")+amount+" мон.");
            else if(board||now()%600==0)Page.message(p,err);
            return;
        }
    }
}
