package frostdeath;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Optional server API for short, local acting beats. No player-facing trigger.
 * A caller owns its narrative, sequencing and rewards. The only remembered facts
 * are opaque execution IDs and the audience of the currently pending gesture.
 */
public final class GarageDirection {
    public static final int API=1;
    public enum Action { STEP_AWAY, LOOK, PAUSE, RESUME }
    public enum Facing { ENTRANCE, MOTOR, BENCH, COUNTER }
    public enum Outcome { PLAYING, ALREADY, BUSY, UNAVAILABLE }
    private GarageDirection(){}
    private static Session session(MinecraftServer server){
        var svc=FrostDeath.current;
        if(!server.isSameThread()||svc==null||svc.server!=server)throw new IllegalStateException("Нет активного сервера");
        return svc.shipping.direction;
    }
    /** Duration uses active campaign ticks. Retry with the same execution after BUSY.
     * Only the first successful call can establish the audience of a given ID. */
    public static Outcome play(MinecraftServer server,UUID execution,Collection<UUID> audience,Action action,Facing facing,int ticks){
        Objects.requireNonNull(action);Objects.requireNonNull(facing);
        var ids=Set.copyOf(audience);
        if(ticks<10||ticks>1200||ids.isEmpty()||ids.contains(Wire.NONE)||Wire.NONE.equals(Objects.requireNonNull(execution)))
            throw new IllegalArgumentException("Invalid acting beat");
        return session(server).begin(execution,ids,action,facing,ticks);
    }
    public static boolean stop(MinecraftServer server,UUID execution){return session(server).cancel(execution);}
    public static boolean skip(ServerPlayer viewer){return session(viewer.server).skip(viewer.getUUID());}
    public static boolean active(MinecraftServer server,UUID execution){return session(server).isActive(execution);}
    private record Shot(UUID id,Action action,Facing facing,long since,int duration,Vec3 feet,float yaw,Set<UUID> viewers){}
    static final class Session {
        private final Shipping road;
        private final Path file;
        private final Set<UUID> used=new TreeSet<>();
        private final Map<UUID,Integer> sent=new HashMap<>();
        private Shot shot;
        private boolean failed;
        Session(Shipping shipping){
            road=shipping;file=Hearing.folder(road).resolve("direction.nbt");
            try{if(Files.exists(file))load(Integrity.read(file));}
            catch(IOException|RuntimeException ex){fault();}
        }
        private void load(CompoundTag t)throws IOException{
            if(t.getInt("format")!=1||!t.contains("seen",Tag.TAG_LIST))throw new IOException();
            for(var id:t.getList("seen",Tag.TAG_STRING))used.add(UUID.fromString(id.getAsString()));
            if(!t.contains("active"))return;
            var a=t.getCompound("active");var people=new TreeSet<UUID>();
            for(var id:a.getList("view",Tag.TAG_STRING))people.add(UUID.fromString(id.getAsString()));
            var f=new Vec3(a.getDouble("x"),0,a.getDouble("z"));
            int duration=a.getInt("duration");float yaw=a.getFloat("angle");
            if(people.isEmpty()||duration<10||duration>1200||!used.contains(a.getUUID("key"))||
                !Double.isFinite(f.x+f.z+yaw)||Math.abs(f.x)>9||Math.abs(f.z)>10)throw new IOException();
            shot=new Shot(a.getUUID("key"),Action.valueOf(a.getString("pose")),Facing.valueOf(a.getString("toward")),
                a.getLong("since"),duration,f,yaw,people);
        }
        private void fault(){
            failed=true;detach();shot=null;
            System.err.println("[FrostDeath] Постановка приостановлена, проверьте direction.nbt. Приёмка работает.");
        }
        private static ListTag uuidList(Set<UUID> ids){
            var list=new ListTag();for(var id:ids)list.add(StringTag.valueOf(id.toString()));return list;
        }
        private boolean save(){
            var t=new CompoundTag();t.putInt("format",1);t.put("seen",uuidList(used));
            if(shot!=null){
                var a=new CompoundTag();a.putUUID("key",shot.id);a.putString("pose",shot.action.name());
                a.putString("toward",shot.facing.name());a.putLong("since",shot.since);a.putInt("duration",shot.duration);
                a.putDouble("x",shot.feet.x);a.putDouble("z",shot.feet.z);a.putFloat("angle",shot.yaw);
                a.put("view",uuidList(shot.viewers));t.put("active",a);
            }
            try{Integrity.atomic(file,t);return true;}
            catch(IOException|RuntimeException ex){fault();return false;}
        }
        boolean busy(){return shot!=null&&remaining()>0;}
        boolean isActive(UUID id){return shot!=null&&shot.id.equals(id)&&remaining()>0;}
        private long remaining(){return shot.duration-Math.max(0,road.clock.now()-shot.since);}
        private ServerPlayer player(UUID id){return road.game.server.getPlayerList().getPlayer(id);}
        private long time(){return road.game.server.overworld().getGameTime();}
        private boolean near(ServerPlayer p){
            return p!=null&&Campaign.present(p)&&road.actor.present(p)&&road.garage.remaining(p)==0;
        }
        Outcome begin(UUID id,Set<UUID> ids,Action action,Facing facing,int ticks){
            if(failed)return Outcome.UNAVAILABLE;
            if(used.contains(id))return Outcome.ALREADY;
            if(shot!=null&&remaining()<=0)cancel(shot.id);
            if(failed)return Outcome.UNAVAILABLE;
            if(shot!=null)return Outcome.BUSY;
            var e=road.floor.root();
            if(e==null||road.move.blocked()||!road.enabled||Campaign.frozen(road.game.server)||
                ids.stream().map(this::player).noneMatch(this::near))return Outcome.UNAVAILABLE;
            if(CabVisit.door(e.motion().task())||BenchBreak.active(e.motion().task()))return Outcome.BUSY;
            var pose=e.motion().sample(time());
            used.add(id);
            shot=new Shot(id,action,facing,road.clock.now(),ticks,pose.feet(),(float)pose.yaw(),new TreeSet<>(ids));
            if(!save())return Outcome.UNAVAILABLE;
            road.speech.hush(3);
            tick();
            return Outcome.PLAYING;
        }
        void leave(UUID id){sent.remove(id);}
        private void stopFor(UUID id){
            if(sent.remove(id)==null||shot==null)return;
            var p=player(id);
            if(p!=null)send(p,Wire.Stage.stop(shot.id));
        }
        void detach(){for(var id:List.copyOf(sent.keySet()))stopFor(id);}
        boolean skip(UUID id){
            if(shot==null||!shot.viewers.remove(id))return false;
            stopFor(id);
            if(shot.viewers.isEmpty())shot=null;
            return save();
        }
        boolean cancel(UUID id){
            if(shot==null||!shot.id.equals(id))return false;
            detach();shot=null;
            return save();
        }
        private static boolean send(ServerPlayer player,Wire.Stage v){
            try{
                if(player.connection==null||!player.connection.isAcceptingMessages())return false;
                Wire.send(player,v);return true;
            }catch(RuntimeException fault){return false;}
        }
        void tick(){
            if(shot==null||failed)return;
            int left=(int)remaining();
            if(left<=0){cancel(shot.id);return;}
            if(road.move.blocked()||road.floor.root()==null){detach();return;}
            var root=road.floor.root();
            road.speech.hush(3);
            for(var who:shot.viewers){
                var p=player(who);
                if(!near(p)){stopFor(who);continue;}
                if(Objects.equals(sent.get(who),root.getId()))continue;
                // The client receives a local position only. The audience and reason stay on the server.
                var packet=new Wire.Stage(shot.id,root.getId(),shot.action.ordinal(),shot.facing.ordinal(),
                    time()-(shot.duration-left),shot.duration,(float)shot.feet.x,(float)shot.feet.z,shot.yaw);
                if(send(p,packet))sent.put(who,root.getId());
            }
        }
    }
}
