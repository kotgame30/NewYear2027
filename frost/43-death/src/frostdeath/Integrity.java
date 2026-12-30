package frostdeath;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** Single-writer transaction. A durable redo contains only the after-images. Replaying a write never adds a stack.
 * The local dedicated profile uses playerdata, never the singleplayer host's second copy in level.dat. */
public final class Integrity {
    private final MinecraftServer server;
    private final Path dir, players, redo;
    private boolean fault;
    public Integrity(MinecraftServer server) throws IOException {
        this.server=server;
        dir=server.getWorldPath(LevelResource.ROOT).resolve("frost-death");
        players=server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        redo=dir.resolve("commit.nbt");
        Files.createDirectories(dir);
        Files.createDirectories(players);
        if(Files.exists(redo)){
            var tx=read(redo);
            // Validate the entire resulting journal before replacing even one player file.
            // A missing mod can invalidate a different active lot than the one in the redo.
            Set<UUID> replacing=new HashSet<>();
            for(var row:tx.getList("records",Tag.TAG_COMPOUND)){
                var lot=Lot.fromDisk(server.registryAccess(),(CompoundTag)row);
                if(!replacing.add(lot.id))throw new IOException("Повтор записи в незавершённой операции.");
            }
            if(replacing.isEmpty())throw new IOException("Пустая операция восстановления.");
            for(var row:records())if(!replacing.contains(row.getCompound("death").getUUID("Id")))
                Lot.fromDisk(server.registryAccess(),row);
            if(tx.contains("player"))Lot.requireItems(tx.getCompound("player"),List.of("Inventory","EnderItems"));
            replay(tx);
            Files.delete(redo);
        }
    }
    static CompoundTag read(Path path) throws IOException {
        return NbtIo.readCompressed(path,NbtAccounter.create(128L*1024*1024));
    }
    // A prepared image is just an unreferenced temp file. We never move it
    // over a live record from the writer thread. Only commit() may publish
    // an exact byte-for-byte match, after all normal ledger checks.
    private record Draft(byte[] bytes,java.util.concurrent.CompletableFuture<Path> file){
        void discard(){
            file.thenAccept(path->{
                if(path!=null)try{Files.deleteIfExists(path);}catch(IOException ignored){}
            });
        }
    }
    private final Map<UUID,Draft> opening=new HashMap<>();
    private boolean stopping;
    boolean canPrepare(UUID id){
        return !stopping&&ready()&&opening.size()<8&&!opening.containsKey(id);
    }
    void prepare(UUID id,CompoundTag image){
        if(!canPrepare(id))return;
        try{
            byte[] data=compressed(image);
            if(data.length>512*1024){
                opening.put(id,new Draft(new byte[0],java.util.concurrent.CompletableFuture.completedFuture(null)));
                return;
            }
            Path target=grave(id);
            var file=new java.util.concurrent.CompletableFuture<Path>();
            opening.put(id,new Draft(data,file));
            Thread.ofVirtual().name("FrostDeath first refusal").start(()->{
                try{file.complete(staged(target,data));}
                catch(IOException|RuntimeException declined){file.complete(null);}
            });
        }catch(IOException ignored){} // the synchronous path remains mandatory
    }
    void closeDrafts(){
        stopping=true;
        opening.values().forEach(Draft::discard);opening.clear();
    }
    private static byte[] compressed(CompoundTag image)throws IOException{
        var encoded=new ByteArrayOutputStream();
        NbtIo.writeCompressed(image,encoded);
        return encoded.toByteArray();
    }
    private static Path staged(Path file,byte[] data)throws IOException{
        Path tmp=Files.createTempFile(file.getParent(),".ice-",".tmp");
        boolean ok=false;
        try{
            var buffer=java.nio.ByteBuffer.wrap(data);
            try(var f=FileChannel.open(tmp,StandardOpenOption.WRITE,StandardOpenOption.SYNC)){
                while(buffer.hasRemaining())f.write(buffer);
            }
            ok=true;return tmp;
        }finally{if(!ok)Files.deleteIfExists(tmp);}
    }
    private static void publish(Path tmp,Path target)throws IOException{
        try{Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        finally{Files.deleteIfExists(tmp);}
    }
    static void atomic(Path file,CompoundTag image)throws IOException{
        publish(staged(file,compressed(image)),file);
    }
    private void single(CompoundTag image)throws IOException{
        var id=image.getCompound("death").getUUID("Id");
        var target=grave(id);
        var draft=opening.remove(id);
        if(draft==null){atomic(target,image);return;}
        try{
            var data=compressed(image);
            var tmp=draft.file.getNow(null);
            if(tmp!=null&&Arrays.equals(data,draft.bytes)){
                publish(tmp,target);return;
            }
            publish(staged(target,data),target);
        }finally{draft.discard();}
    }
    List<CompoundTag> records() throws IOException {
        var result=new ArrayList<CompoundTag>();
        try(var stream=Files.newDirectoryStream(dir,"grave-*.nbt")){
            for(var path:stream) {
                var tag=read(path);
                if(!path.equals(grave(tag.getCompound("death").getUUID("Id"))))throw new IOException("Wrong death ID");
                result.add(tag);
            }
        }
        return result;
    }
    private Path grave(UUID id){return dir.resolve("grave-"+id+".nbt");}
    boolean ready(){return !fault&&server.isSameThread();}
    private void replay(CompoundTag transaction) throws IOException {
        if(transaction.getInt("format")!=1)throw new IOException("Unknown transfer journal");
        // No player can join a dedicated server between these writes.
        if(transaction.contains("player")){
            var p=transaction.getCompound("player");
            var path=players.resolve(p.getUUID("UUID")+".dat");
            if(Files.exists(path)){
                var existing=read(path);
                long live=existing.getCompound("NeoForgeData").getLong("fw_market_generation");
                long target=p.getCompound("NeoForgeData").getLong("fw_market_generation");
                if(live>target)throw new IOException("Более новая кассовая запись игрока. Сохраните оба журнала для сверки.");
            }
            atomic(path,p);
        }
        for(var t:transaction.getList("records",Tag.TAG_COMPOUND)){
            CompoundTag row=(CompoundTag)t;
            atomic(grave(row.getCompound("death").getUUID("Id")),row);
        }
    }
    void commit(ServerPlayer p,Packing image,ListTag records) {
        if(!ready()||Files.exists(redo))throw new IllegalStateException("Unresolved earlier transfer");
        CompoundTag tx=new CompoundTag();
        tx.putInt("format",1);
        tx.put("records",records);
        if(p!=null) {
            var player=image==null?p.saveWithoutId(new CompoundTag()):image.snapshot();
            if(!player.getUUID("UUID").equals(p.getUUID()))throw new IllegalStateException("Wrong profile");
            tx.put("player",player);
        }
        try {
            if(p==null&&records.size()==1){
                single(records.getCompound(0));
            } else {
                for(var t:records){
                    var old=opening.remove(((CompoundTag)t).getCompound("death").getUUID("Id"));
                    if(old!=null)old.discard();
                }
                atomic(redo,tx);
                replay(tx);
                if(image!=null)image.install();
                // If the live inventory update fails, server shutdown may save its old contents.
                // Keep the redo until both the files and the live player agree.
                Files.delete(redo);
            }
        } catch(Exception failure) {
            fault=true;
            server.halt(false);
            throw new IllegalStateException("Cannot commit transfer. Keep the world and its journal together.",failure);
        }
    }
}
