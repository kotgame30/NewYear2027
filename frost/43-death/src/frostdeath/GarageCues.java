package frostdeath;

import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.*;

/** Optional actor channel. It carries no amount, loot, conversation or other player's route.
 * A renderer may disappear or throw without changing admission, workshop or receipts. */
public final class GarageCues {
    private GarageCues(){}
    public enum Cue { FIRST_VISIT, WELCOME, APPROACH, INSPECT_SEAL, INTERCEPTION, DEAL, REFUSAL,
        SHORT_OF_COINS, WORK_START, WORK_STEP, WORK_END, RETURN, LEAVE, IDLE, STOP }
    public record Pose(Vec3 feet,float yaw,Vec3 right,Vec3 left,Vec3 cargo,Vec3 vehicle,Vec3 view,AABB parking,List<Vec3> path){
        public Pose{path=List.copyOf(path);}
    }
    public record Beat(String place,long placement,UUID viewer,Cue cue,Pose pose,boolean audible){}
    @FunctionalInterface public interface Sink {void play(Beat beat);}
    public static void attach(MinecraftServer server,Sink sink){
        var actor=service(server).actor;
        if(actor.sink==sink)return;
        actor.relocate(actor.layout);
        actor.sink=sink;
    }
    public static void skip(ServerPlayer p){service(p.server).actor.skipFor(p);}
    public static void mute(ServerPlayer p,boolean muted){
        var actor=service(p.server).actor;
        p.getPersistentData().putBoolean("frost_death_quiet",muted);
        actor.road.speech.quiet(p.getUUID(),muted);
        if(muted)actor.skipFor(p);
    }
    public static Optional<Pose> pose(MinecraftServer s){
        var layout=service(s).actor.layout;
        return layout==null?Optional.empty():Optional.of(layout.pose());
    }
    private static Shipping service(MinecraftServer s){
        var active=FrostDeath.current;
        if(!s.isSameThread()||active==null||s!=active.server)throw new IllegalStateException("Нет активного мира");
        return active.shipping;
    }
    static final class Queue {
        final Shipping road;
        private Sink sink;
        private GarageLayout layout;
        private record Request(Cue cue,int priority,int expiry){}
        private static final class Visit {
            boolean near,seenBag;
            long last,next;
            final Map<Cue,Integer> played=new EnumMap<>(Cue.class);
            final List<Request> pending=new ArrayList<>();
        }
        private final Map<UUID,Visit> visits=new HashMap<>();
        Queue(Shipping road){this.road=road;}
        boolean live(){return sink!=null||road.floor.active();}
        void relocate(GarageLayout plan){
            if(layout!=null)for(var id:List.copyOf(visits.keySet()))emit(id,Cue.STOP);
            visits.clear();layout=plan;
        }
        void leave(UUID who){if(visits.remove(who)!=null)emit(who,Cue.STOP);}
        boolean present(ServerPlayer p){
            return live()&&layout!=null&&p.serverLevel()==road.game.server.overworld()&&road.site.safe().contains(p.position());
        }
        void skipFor(ServerPlayer p){
            road.direction.skip(p.getUUID());road.speech.skip(p.getUUID());
            var v=visits.get(p.getUUID());
            if(v!=null){v.pending.clear();v.next=road.game.server.getTickCount()+80;emit(p.getUUID(),Cue.STOP);}
        }
        void emit(UUID who,Cue type){
            var p=road.game.server.getPlayerList().getPlayer(who);
            if(layout==null||p==null)return;
            road.floor.reaction(p,type);
            if(sink==null)return;
            try{sink.play(new Beat(GarageLayout.KEY,road.placement,who,type,layout.pose(),
                !p.getPersistentData().getBoolean("frost_death_quiet")));}
            catch(RuntimeException|LinkageError ignored){sink=null;}
        }
        void add(UUID id,Cue type){
            if(!live()||layout==null||id==null)return;
            int tick=road.game.server.getTickCount();
            var v=visits.computeIfAbsent(id,key->new Visit());
            int priority=switch(type){
                case DEAL,WORK_END,RETURN,INTERCEPTION->4;
                case WORK_START,REFUSAL,SHORT_OF_COINS,FIRST_VISIT->3;
                case IDLE->0;default->1;
            };
            if(v.played.getOrDefault(type,-800)>tick-(type==Cue.IDLE?600:50)||
                v.pending.stream().anyMatch(a->a.cue==type))return;
            if(priority>=3&&type!=Cue.FIRST_VISIT){
                v.next=Math.min(v.next,tick);
                v.pending.removeIf(a->a.priority<priority);
            }
            v.pending.add(new Request(type,priority,tick+180));
            v.pending.sort(Comparator.comparingInt(Request::priority).reversed());
            if(v.pending.size()>5)v.pending.removeLast();
            v.last=tick;
        }
        void tick(){
            if(!live()||layout==null)return;
            int tick=road.game.server.getTickCount();
            if(tick%10!=0)return;
            for(var p:road.game.server.getPlayerList().getPlayers()){
                var id=p.getUUID();
                boolean inside=Campaign.present(p)&&road.site.safe().contains(p.position())&&road.garage.remaining(p)==0;
                if(!inside&&!visits.containsKey(id))continue;
                var v=visits.computeIfAbsent(id,key->new Visit());
                if(inside!=v.near){
                    v.near=inside;
                    if(inside){
                        add(id,Cue.APPROACH);
                        boolean first=!p.getPersistentData().getBoolean("frost_death_seen");
                        add(id,first?Cue.FIRST_VISIT:Cue.WELCOME);
                    }else{v.pending.clear();v.seenBag=false;emit(id,Cue.STOP);v.next=tick;add(id,Cue.LEAVE);}
                }
                if(inside){
                    if(!v.seenBag){
                        var bags=road.bags(id);
                        if(!bags.isEmpty()){
                            if(bags.stream().anyMatch(b->b.policy.getCompound("awarded").contains(id.toString())))add(id,Cue.INTERCEPTION);
                            add(id,Cue.INSPECT_SEAL);v.seenBag=true;
                        }
                    }else if(road.bag(id)==null)v.seenBag=false;
                    if(tick-v.last>=900)add(id,Cue.IDLE);
                }
                v.pending.removeIf(a->a.expiry<tick);
                if(v.next<=tick&&!v.pending.isEmpty()){
                    var cue=v.pending.removeFirst().cue;
                    if(cue==Cue.FIRST_VISIT&&live())p.getPersistentData().putBoolean("frost_death_seen",true);
                    v.played.put(cue,tick);emit(id,cue);v.last=tick;v.next=tick+60;
                }
                if(!inside&&tick-v.last>300)visits.remove(id);
            }
        }
        void fact(TrailEvents.Fact f){
            Cue c=switch(f.name()){
                case "cargo.intercepted"->Cue.INTERCEPTION;
                case "cargo.delivered","raid.delivered","goods.sold"->Cue.DEAL;
                case "work.started"->Cue.WORK_START;
                case "work.stage"->Cue.WORK_STEP;
                case "work.finished"->Cue.WORK_END;
                case "goods.returned"->Cue.RETURN;
                default->null;
            };
            if(c!=null&&f.actor()!=null&&visits.containsKey(f.actor())&&visits.get(f.actor()).near)add(f.actor(),c);
        }
    }
}
