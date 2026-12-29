package frostdeath;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Two clocks, in ticks. Disconnects, contest holds and locks use campaign time.
 * First refusal and challenges use their original owner's participation. Neither uses UTC. */
final class JourneyClock {
    private final Path file;
    private final MinecraftServer server;
    private final Map<UUID,Long> played=new HashMap<>();
    private final Map<UUID,Long> hot=new HashMap<>();
    private long now,saved;
    private boolean dirty;
    // At most one immutable, time-only snapshot can be in flight. All ownership,
    // combat entry and stop barriers still wait for durable storage.
    private java.util.concurrent.FutureTask<Void> periodic;
    private long writing;
    private static final int MAX_UNSAVED=100;
    // Leave room for a slow filesystem without a second writer. A simultaneous
    // save and capture took 39 ticks on the test volume; 32 ticks was too short.
    private static final int BEGIN_AT=MAX_UNSAVED/2;
    JourneyClock(MinecraftServer server) throws IOException {
        this.server=server;
        file=server.getWorldPath(LevelResource.ROOT).resolve("frost-death/clock.nbt");
        if(Files.exists(file)){
            var tag=Integrity.read(file);
            int version=tag.getInt("format");
            if(version<1||version>2||tag.getLong("active")<0)throw new IOException("Invalid campaign clock");
            now=saved=tag.getLong("active");
            for(var element:tag.getList("players",Tag.TAG_COMPOUND)){
                var row=(CompoundTag)element;
                var id=row.getUUID("id");
                long ticks=row.getLong("played");
                if(ticks<0||ticks>now||played.put(id,ticks)!=null)throw new IOException("Invalid participant clock");
                if(row.getLong("combat")>now)hot.put(id,row.getLong("combat"));
            }
        }
    }
    long now(){return now;}
    long personal(UUID subject){return played.getOrDefault(subject,0L);}
    long fight(UUID subject){return Math.max(0,hot.getOrDefault(subject,0L)-now);}
    void mark(UUID subject,int ticks){
        if(subject==null||ticks<=0)return;
        long before=hot.getOrDefault(subject,0L);
        if(before>=now+ticks)return;
        hot.put(subject,now+ticks);
        dirty=true;
        if(before<=now)save();
    }
    void tick(boolean occupied){
        if(periodic!=null&&periodic.isDone())joinWrite();
        if(!occupied||Campaign.frozen(server))return;
        now++;
        for(var p:server.getPlayerList().getPlayers())if(Campaign.present(p)&&!(p instanceof Shipping.Training))
            played.merge(p.getUUID(),1L,Long::sum);
        if(now-saved>=MAX_UNSAVED)joinWrite();
        if(now-saved>=BEGIN_AT&&periodic==null){
            final var frozen=snapshot();
            final Path target=file;
            writing=now;dirty=false;
            periodic=new java.util.concurrent.FutureTask<>(()->{Integrity.atomic(target,frozen);return null;});
            Thread.ofVirtual().name("FrostDeath clock").start(periodic);
        }
    }
    private void joinWrite(){
        if(periodic==null)return;
        try{
            periodic.get();
            saved=writing;periodic=null;
        }catch(InterruptedException ex){
            Thread.currentThread().interrupt();server.halt(false);
            throw new IllegalStateException("Delivery clock interrupted",ex);
        }catch(java.util.concurrent.ExecutionException ex){
            server.halt(false);
            throw new IllegalStateException("Cannot checkpoint delivery clock",ex.getCause());
        }
    }
    private CompoundTag snapshot(){
        var tag=new CompoundTag();
        tag.putInt("format",2);tag.putLong("active",now);
        hot.values().removeIf(t->t<=now);
        var ids=new TreeSet<>(played.keySet());ids.addAll(hot.keySet());
        var players=new ListTag();
        for(var id:ids){
            var row=new CompoundTag();
            row.putUUID("id",id);row.putLong("played",personal(id));
            if(hot.containsKey(id))row.putLong("combat",hot.get(id));
            players.add(row);
        }
        tag.put("players",players);
        return tag;
    }
    void save(){
        joinWrite();
        if(saved==now&&!dirty)return;
        try {Integrity.atomic(file,snapshot());saved=now;dirty=false;}
        catch(IOException ex){server.halt(false);throw new IllegalStateException("Cannot save the delivery clock",ex);}
    }
}
