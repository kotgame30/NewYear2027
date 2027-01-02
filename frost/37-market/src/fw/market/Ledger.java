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

/** Only the logical server thread publishes. A failed operation never posts an event.
 * Recovery is per player and per mutated slot, guarded by its input generation. */
public final class Ledger {
    private static Path file;
    private static MinecraftServer owner;
    private static CompoundTag state;
    private static boolean writing,failed;
    private static long time;
    private static JournalSnapshots snapshots;
    private static final String WAIT="Расчёт недоступен. Попробуй позже.";
    static void start(MinecraftServer server) throws IOException {
        owner=server;failed=false;writing=false;
        file=server.getWorldPath(LevelResource.ROOT).resolve("frost-market.nbt");
        if(Files.notExists(file)){
            state=new CompoundTag();state.putInt("format",2);write(file,state);
        }else{
            state=NbtIo.readCompressed(file,NbtAccounter.create(128L*1024*1024));
            if(state.getInt("format")==1){
                Path backup=file.resolveSibling("frost-market.v1-"+UUID.randomUUID()+".nbt");
                Files.copy(file,backup);
                state.putInt("format",2);
                write(file,state);
            }else if(state.getInt("format")!=2)throw new IOException("Unknown FrostMarket journal format");
        }
        time=state.getLong("active");
        if(state.contains("settling")){
            replay();
            System.out.println("[FrostMarket] Checked interrupted settlement");
        }
        InventoryFence.ownerOnLoad(server);
        MarketEvents.start(server);
        snapshots=new JournalSnapshots(file);
    }
    static boolean live(MinecraftServer server){return owner!=null&&owner==server&&!failed;}
    static boolean blocked(UUID id){return state!=null&&state.getCompound("disputed").contains(id.toString());}
    static boolean idle(){return !writing&&!failed&&owner!=null&&owner.isSameThread();}
    static void grant(ServerPlayer p){
        if(!idle()||!Market.ready(p))return;
        try{InventoryFence.grant(p,state);}
        catch(IOException e){lock(e);}
    }
    static void stop(){
        MarketEvents.stop();
        if(snapshots!=null){snapshots.close();snapshots=null;}
        if(owner!=null&&!failed)checkpoint();
        owner=null;state=null;time=0;
    }
    static CompoundTag data(){return state;}
    static long now(){return time;}
    static void tick(){
        if(++time%600==0)background();
    }
    static void checkSnapshots(MinecraftServer server){
        if(owner==server&&!failed&&snapshots!=null&&snapshots.error()!=null)lock(snapshots.error());
    }
    static void background(){
        if(!idle()||snapshots==null)return;
        state.putLong("active",time);
        snapshots.offer(state);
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
    static void write(Path path,CompoundTag data)throws IOException{
        Path tmp=prepare(path,data);
        try{
            if(snapshots!=null&&path.equals(file))snapshots.supersede();
            replace(tmp,path);
        }finally{Files.deleteIfExists(tmp);}
    }
    static void replace(Path tmp,Path path)throws IOException{
        Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    static Path prepare(Path path,CompoundTag data)throws IOException{
        Files.createDirectories(path.getParent());
        Path tmp=Files.createTempFile(path.getParent(),".market-",".tmp");
        try{
            NbtIo.writeCompressed(data,tmp);
            try(var c=FileChannel.open(tmp,StandardOpenOption.WRITE)){c.force(true);}
            return tmp;
        }catch(IOException|RuntimeException ex){
            try{Files.deleteIfExists(tmp);}catch(IOException cleanup){ex.addSuppressed(cleanup);}
            throw ex;
        }
    }
    private static void replay()throws IOException{
        var rows=state.getCompound("settling");
        var done=state.copy();done.remove("settling");
        for(String id:rows.getAllKeys()){
            boolean settled=false;
            try{settled=InventoryFence.replay(owner,UUID.fromString(id),rows.getCompound(id));}
            catch(Exception e){System.err.println("[FrostMarket] Deferred inventory reconciliation: "+e);}
            if(!settled){
                var held=done.getCompound("disputed");
                held.put(id,rows.getCompound(id));done.put("disputed",held);
                System.err.println("[FrostMarket] Inventory conflict. Preserved player data. Review "+id);
            }
        }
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
        for(var p:players)if(!Market.ready(p)||InventoryFence.foreign(owner,p.getUUID()))return WAIT;
        writing=true;
        Bag[] before=new Bag[2],bags=new Bag[2];
        boolean published=false;
        long lastEvent=state.getLong("eventIndex");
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
                var row=InventoryFence.prepare(players[i],before[i],bags[i],next);
                if(row!=null)rows.put(players[i].getStringUUID(),row);
            }
            for(int i=0;i<players.length;i++)if(!Market.ready(players[i])||!before[i].matches(players[i])||
                bags[i].change()!=null&&!bags[i].change().matches(players[i]))
                return "Инвентарь изменился.";
            next.putLong("active",time);
            if(!rows.isEmpty())next.put("settling",rows);
            write(file,next); // The only irrevocable decision, common to both parties.
            published=true;state=next;
            for(int i=0;i<players.length;i++){
                var p=players[i];var row=rows.getCompound(p.getStringUUID());
                if(!row.isEmpty()){
                    bags[i].apply(p);
                    p.getPersistentData().putLong(InventoryFence.KEY,row.getLong("generation"));
                }
            }
            if(!rows.isEmpty())replay();
            for(var p:players)p.inventoryMenu.broadcastChanges();
        }catch(Exception ex){
            if(published){lock(ex);return null;}
            System.err.println("[FrostMarket] Aborted before commit");ex.printStackTrace();
            return WAIT;
        }finally{writing=false;}
        if(state.getLong("eventIndex")!=lastEvent)MarketEvents.deliver(lastEvent);
        // No sound during validation, rollback or recovery replay.
        for(int i=0;i<players.length;i++)bags[i].playReceipt(players[i]);
        return null;
    }

    /** Source must supply a globally stable, namespaced reward id. No link to WinterStats. */
    public static String rewardOnce(MinecraftServer server,UUID who,int amount,String sourceId){
        if(!live(server)||!server.isSameThread()||sourceId==null||sourceId.isBlank()||sourceId.length()>128
            ||amount<=0||amount>37*Cash.CAP||who==null)return WAIT;
        String key="grant-"+sourceId;
        if(!idle())return WAIT;
        var paid=state.getCompound("receipts");
        if(paid.contains(key)){
            var prior=paid.contains(key,10)?paid.getCompound(key):state.getCompound("pending").getCompound(key);
            // Old boolean markers are conclusive against another issue, never proof of a different transfer.
            if(!prior.hasUUID("to"))return "Старая квитанция. Повторная выдача закрыта.";
            return who.equals(prior.getUUID("to"))&&prior.getInt("amount")==amount?null:"Конфликт условий награды.";
        }
        return update(root->{queue(root,who,amount,key);return null;});
    }
    static void queue(CompoundTag root,UUID payee,int sum,String id){
        if(sum<=0||sum>37*Cash.CAP)throw new IllegalArgumentException("Invalid reward");
        var receipts=root.getCompound("receipts");
        if(receipts.contains(id))return;
        root.put("receipts",receipts);
        var pending=root.getCompound("pending");var entry=new CompoundTag();
        entry.putUUID("to",payee);entry.putInt("amount",sum);receipts.put(id,entry.copy());pending.put(id,entry);root.put("pending",pending);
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
                MarketCash.collected(root,id,p.getUUID(),amount);
                active.remove(id);return null;
            });
            if(err==null)Page.message(p,(board||id.startsWith("foma-refund-")||id.startsWith("cash-back-")?"Возврат · +":"Награда · +")+amount+" мон.");
            else if(board||now()%600==0)Page.message(p,err);
            return;
        }
    }
}
