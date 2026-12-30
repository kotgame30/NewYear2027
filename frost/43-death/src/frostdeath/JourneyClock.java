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
    // The same server combat mark drives entry, arena admission and delayed cold deaths.
    // The player's own later shot can keep the garage closed, never renew a previous assailant.
    private record Combat(long until,UUID by,long receivedUntil) {}
    private final Map<UUID,Combat> hot=new HashMap<>();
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
                long until=row.getLong("combat");
                if(until>now){
                    long hit=row.getLong("receivedUntil");
                    UUID by=row.hasUUID("by")?row.getUUID("by"):null;
                    if(hit<=now||hit>until||id.equals(by))by=null;
                    hot.put(id,new Combat(until,by,by==null?0:hit));
                }
            }
        }
    }
    long now(){return now;}
    long personal(UUID subject){return played.getOrDefault(subject,0L);}
    long fight(UUID subject){
        var slot=hot.get(subject);
        return slot==null?0:Math.max(0,slot.until-now);
    }
    void landed(UUID victim,UUID attacker,int ticks,boolean direct,boolean markAttacker){
        if(ticks<=0||victim.equals(attacker))return;
        boolean entering=fight(victim)==0||markAttacker&&fight(attacker)==0;
        long end=now+ticks;
        hot.put(victim,new Combat(Math.max(end,now+fight(victim)),direct?attacker:null,direct?end:0));
        if(markAttacker){
            var old=hot.get(attacker);
            if(old==null||old.until<=now)hot.put(attacker,new Combat(end,null,0));
            else if(old.until<end)hot.put(attacker,new Combat(end,old.by,old.receivedUntil));
        }
        dirty=true;
        if(entering)save();
    }
    UUID assailant(UUID victim){
        var slot=hot.get(victim);
        return slot==null||slot.receivedUntil<=now?null:slot.by;
    }
    void clearAssailant(UUID victim){
        var slot=hot.get(victim);
        if(slot!=null&&slot.by!=null){
            hot.put(victim,new Combat(slot.until,null,0));
            dirty=true;
        }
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
        hot.values().removeIf(t->t.until<=now);
        var ids=new TreeSet<>(played.keySet());ids.addAll(hot.keySet());
        var players=new ListTag();
        for(var id:ids){
            var row=new CompoundTag();
            row.putUUID("id",id);row.putLong("played",personal(id));
            var slot=hot.get(id);
            if(slot!=null){
                row.putLong("combat",slot.until);
                if(slot.by!=null&&slot.receivedUntil>now){
                    row.putUUID("by",slot.by);
                    row.putLong("receivedUntil",slot.receivedUntil);
                }
            }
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
