package fw.market;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Optional presentation port for a trusted server caller. No story, prices,
 * choices or customer data. A performance cannot create a market fact.
 * Body and traffic changes are public. A head turn at a counter and a
 * reserved voice take are local to the specified connected viewers.
 */
public final class MarketDirection {
    public static final int API=1;
    public enum Gesture { LOOK, PAUSE, WAVE, CUFF, SHADES, DOOR, TRUNK, HALT, LEAVE }
    public enum Reply { OFF, BUSY, ABSENT, INVALID, CONFLICT, STARTED, ALREADY, SKIPPED, STOPPED }
    public record Point(String actor,Vec3 feet,Vec3 eyes,Vec3 counter,float yaw,long revision){}
    private static final String LOG="marketDirections";
    private static boolean enabled;
    private static final Map<String,Beat> running=new HashMap<>();
    private static final Map<String,Long> rest=new HashMap<>();
    private record Beat(UUID id,String role,String action,Entity actor,List<UUID> viewers,long start,long end,double turn) {
        boolean speech(){return action.startsWith("voice/");}
    }
    private MarketDirection(){}
    static void configure(boolean on){clear();enabled=on;}
    static void clear(){enabled=false;running.clear();rest.clear();}
    private static boolean server(MinecraftServer server){
        return server!=null&&server.isSameThread()&&Ledger.live(server)&&!Boolean.getBoolean("frost.lodge");
    }
    private static Entity find(MinecraftServer server,String name) {
        if("foma".equals(name)){
            Foma f=Foma.live;
            return f!=null&&f.level()==server.overworld()&&f.intact()?f:null;
        }
        if(!SiteBook.visible(name))return null;
        for(var r:ShopRole.values())if(r.resident()&&r.face.equals(name)){
            var npc=server.overworld().getEntity(r.uuid);
            if(npc!=null&&npc.isAlive()&&name.equals(Settlement.actor(npc)))return npc;
        }
        return null;
    }
    /** Server only, never forces a chunk and never returns a route or an absent actor. */
    public static Optional<Point> pose(MinecraftServer server,String name){
        if(!server(server)||name==null)return Optional.empty();
        if("board".equals(name)){
            var p=Market.noticeAnchor();
            var f=SiteBook.here(name);
            if(p==null||!SiteBook.visible(name)||!server.overworld().hasChunkAt(p)||
               !server.overworld().getBlockState(p).is(Market.BOARD.get()))return Optional.empty();
            var pos=Vec3.atBottomCenterOf(p);
            return Optional.of(new Point(name,pos,pos.add(0,1.55,0),pos.add(0,1.1,0),
                server.overworld().getBlockState(p).getValue(NoticeBlock.FACING).toYRot(),f==null?0:f.revision()));
        }
        var e=find(server,name);
        if(e==null)return Optional.empty();
        var f=SiteBook.here(e instanceof Foma?Journey.currentSite():name);
        Vec3 target=e.getBoundingBox().getCenter();
        if(e instanceof Foma trader)target=trader.local(.5,1.05,2.38);
        else if(f!=null)target=switch(name){
            case "beaver" -> f.local(5.5,.75,5.5);
            case "sable" -> f.design().equals("north-loom")?f.local(-3.1,1.58,.14):target;
            case "crow" -> f.local(3.43,9.3,.05);
            case "grinch" -> !f.design().equals("v1")?f.local(2.6,1.33,.51):target;
            case "yeti" -> !f.design().equals("v1")?f.local(6.11,1.56,-.88):target;
            case "walrus" -> !f.design().equals("v1")?f.local(3.13,1.42,1.15):target;
            default -> target;
        };
        return Optional.of(new Point(name,e.position(),e.getEyePosition(),target,e.getYRot(),f==null?0:f.revision()));
    }
    public static Set<String> held(MinecraftServer server){
        return server(server)?Set.copyOf(VoiceReserve.slots()):Set.of();
    }
    /** Members of the audience are the present witnesses. DOOR opens the
     * front passenger leaf only if the physical sweep is clear. No passenger
     * is created, ejected or forced into the car. LEAVE gives the usual notice.
     * LOOK and PAUSE take 8..120 ticks. All other lengths are fixed. */
    public static Reply play(MinecraftServer server,UUID execution,String role,Gesture gesture,
                             Collection<UUID> audience,int ticks){
        if(gesture==null)return Reply.INVALID;
        return issue(server,execution,role,gesture.name(),audience,ticks);
    }
    /** Only a reserved ID. The local recording never crosses the wire.
     * A client missing the optional resource hears silence. */
    public static Reply speak(MinecraftServer server,UUID execution,String key,Collection<UUID> audience){
        if(!server(server)||!enabled)return Reply.OFF;
        if(key==null||!VoiceReserve.slots().contains(key))return Reply.INVALID;
        return issue(server,execution,"foma","voice/"+key,audience,VoiceClip.ALL.get(key).ticks());
    }

    private static Reply issue(MinecraftServer server,UUID id,String role,String action,Collection<UUID> viewers,int ticks){
        if(!server(server)||!enabled)return Reply.OFF;
        if(id==null||role==null||(!role.equals("foma")&&!NorthHouses.ids().contains(role))||
            viewers==null||viewers.isEmpty()||viewers.size()>6||viewers.stream().anyMatch(Objects::isNull))return Reply.INVALID;
        var ids=viewers.stream().distinct().sorted().toList();
        if(!role.equals("foma")&&!action.equals("LOOK")&&!action.equals("PAUSE"))return Reply.INVALID;
        ticks=switch(action){
            case "LOOK","PAUSE" -> ticks;
            case "WAVE" -> 33;
            case "CUFF" -> 38;
            case "SHADES" -> 32;
            case "DOOR" -> 110;
            case "TRUNK" -> 132;
            case "HALT" -> 240;
            case "LEAVE" -> 240;
            default -> ticks;
        };
        if(ticks<8||ticks>240||((action.equals("LOOK")||action.equals("PAUSE"))&&ticks>120))return Reply.INVALID;
        String key=id.toString();
        UUID signature=UUID.nameUUIDFromBytes((role+"/"+action+"/"+ticks+"/"+ids).getBytes(StandardCharsets.UTF_8));
        var log=Ledger.data().getCompound(LOG);
        var prior=log.getCompound(key);
        if(!prior.isEmpty()){
            if(!prior.hasUUID("tag")||!signature.equals(prior.getUUID("tag")))return Reply.CONFLICT;
            return prior.getBoolean("stop")?Reply.SKIPPED:Reply.ALREADY;
        }
        if(!Ledger.idle()||log.size()>=8192||running.containsKey(role)||rest.getOrDefault(role,0L)>Ledger.now())return Reply.BUSY;
        var actor=find(server,role);
        if(actor==null||!actor.isAlive())return Reply.ABSENT;
        var players=new ArrayList<ServerPlayer>();
        for(UUID person:ids){
            var v=server.getPlayerList().getPlayer(person);
            if(!audible(v,actor))return Reply.ABSENT;
            if(!Market.ready(v)||Page.busy(v))return Reply.BUSY;
            players.add(v);
        }
        var first=players.getFirst();
        if(actor instanceof Foma f){
            if(f.guard.unsafe()||f.dispute.down||Dispute.closed()||f.trunk.busy()||f.parking.busy()||
                f.ridePass.waiting()||Gelik.occupied(f)||!f.voice.room(f)||
                players.stream().anyMatch(p->f.dispute.banned(p)))return Reply.BUSY;
            if(action.equals("HALT")){
                if(!Journey.canHalt(f))return Reply.BUSY;
            }else if(f.travelling()||Journey.leaving()||!f.routine.freeFor(action))return Reply.BUSY;
            if(action.equals("LEAVE")&&!Journey.enabled())return Reply.BUSY;
            if(action.equals("DOOR")&&!Gelik.offerClear(f))return Reply.BUSY;
        }else if(!Settlement.canPause(role,actor))return Reply.BUSY;
        long start=Ledger.now();
        // Use the same angle for every recipient, including a viewer who
        // tracks this entity again after walking around the counter.
        double turn=0;
        if(action.equals("LOOK")&&!(actor instanceof Foma)){
            double dx=0,dz=0;
            for(var p:players){dx+=p.getX()-actor.getX();dz+=p.getZ()-actor.getZ();}
            if(dx*dx+dz*dz>.04){
                double bearing=Math.toDegrees(Math.atan2(-dx,dz))-actor.getYRot();
                turn=Math.clamp(net.minecraft.util.Mth.wrapDegrees(bearing),-38.,38.);
            }
        }
        var beat=new Beat(id,role,action,actor,ids,start,start+ticks,turn);
        // Durable receipt before issuing. Re-sending with reused ID and
        // different parameters is a conflict, never a new command.
        String result=Ledger.update(root->{
            var records=root.getCompound(LOG);
            if(records.contains(key))return "busy";
            var row=new CompoundTag();row.putUUID("tag",signature);
            records.put(key,row);root.put(LOG,records);return null;
        });
        if(result!=null)return Reply.BUSY;
        running.put(role,beat);rest.put(role,beat.end+40);
        if(actor instanceof Foma f){
            if(beat.speech())f.voice.reserve(f,action.substring(6),players);
            else switch(action){
                case "DOOR" -> Gelik.offer(f,true);
                case "TRUNK" -> f.routine.guest(first);
                case "LEAVE" -> Journey.normalDeparture(f);
                case "HALT" -> Journey.haltAtNextBay(f,first);
                default -> f.voice.makeRoom(f);
            }
        }else for(var p:players)send(p,beat,false);
        return Reply.STARTED;
    }
    private static boolean audible(ServerPlayer p,Entity actor){
        return p!=null&&Market.active(p)&&p.level()==actor.level()&&p.distanceToSqr(actor)<=16*16;
    }

    private static void send(ServerPlayer p,Beat beat,boolean stop){
        var action=new JsonObject();action.addProperty("role",beat.role);action.addProperty("actor",beat.actor.getId());
        var v=new JsonObject();v.add("performance",action);
        v.addProperty("motion",stop?"stop":beat.action);v.addProperty("execution",beat.id.toString());
        long left=Math.clamp(beat.end-Ledger.now(),0L,120L);
        v.addProperty("left",left);
        v.addProperty("turn",beat.turn);
        Wire.send(p,v.toString());
    }
    static void tracked(ServerPlayer p,Entity actor){
        if(!enabled||running.isEmpty()||actor instanceof Foma)return;
        var cue=running.get(Settlement.actor(actor));
        if(cue!=null&&cue.actor==actor&&cue.end>Ledger.now()+3&&cue.viewers.contains(p.getUUID())&&audible(p,actor))
            send(p,cue,false);
    }
    /** May be called by the director for a skip or cancellation. Never undoes a
     * purchase or takes a door or the steering wheel away from a passenger. */
    public static Reply stop(MinecraftServer server,UUID execution){
        if(!server(server)||!enabled)return Reply.OFF;
        if(execution==null)return Reply.INVALID;
        String key=execution.toString();
        var prior=Ledger.data().getCompound(LOG).getCompound(key);
        if(prior.isEmpty())return Reply.ABSENT;
        if(prior.getBoolean("stop"))return Reply.SKIPPED;
        if(Ledger.update(root->{root.getCompound(LOG).getCompound(key).putBoolean("stop",true);return null;})!=null)return Reply.BUSY;
        for(var beat:List.copyOf(running.values()))if(beat.id.equals(execution)){end(beat,true);break;}
        return Reply.STOPPED;
    }
    static boolean speaking(Foma f){
        if(!enabled)return false;
        var cue=running.get("foma");
        return cue!=null&&cue.actor==f&&cue.speech()&&cue.end>Ledger.now();
    }
    static void interrupt(String role){
        if(!enabled||running.isEmpty())return;
        var beat=running.get(role);if(beat!=null)end(beat,true);
    }
    static boolean pose(Foma f){
        if(!enabled)return false;
        var cue=running.get("foma");
        if(cue==null||cue.actor!=f||Ledger.now()>=cue.end)return false;
        var player=f.getServer().getPlayerList().getPlayer(cue.viewers.getFirst());
        if(!audible(player,f))return false;
        return f.routine.perform(cue.action,player);
    }
    static void tick(){
        if(!enabled||running.isEmpty())return;
        for(var beat:List.copyOf(running.values())){
            if(Ledger.now()>=beat.end){end(beat,false);continue;}
            if(beat.actor.isRemoved()||!beat.actor.isAlive()||SiteBook.locked(beat.role)){end(beat,true);continue;}
            if(beat.actor instanceof Foma f){
                var p=f.getServer().getPlayerList().getPlayer(beat.viewers.getFirst());
                if(!audible(p,f)||f.guard.unsafe()||f.dispute.down||f.trunk.busy()||
                    (Journey.leaving()&&!Set.of("LEAVE","HALT").contains(beat.action)))end(beat,true);
            }else if(!Settlement.canPause(beat.role,beat.actor))end(beat,true);
        }
    }
    private static void end(Beat beat,boolean abort){
        if(!running.remove(beat.role,beat))return;
        if(abort)rest.put(beat.role,Ledger.now()+40);
        var e=beat.actor;var server=e.getServer();
        if(e instanceof Foma f){
            if(f!=Foma.live||f.isRemoved())return;
            if(beat.speech())f.voice.release(f,beat.action.substring(6),beat.viewers,abort);
            else if(abort){
                if(beat.action.equals("TRUNK"))f.routine.releaseTrunk();
                if(beat.action.equals("DOOR"))Gelik.offer(f,false);
                if(beat.action.equals("HALT")||beat.action.equals("LEAVE"))Journey.cancelSignal(f,beat.action);
            }
        }else if(server!=null&&abort){
            for(var key:beat.viewers){
                var p=server.getPlayerList().getPlayer(key);
                if(p!=null&&p.level()==e.level())send(p,beat,true);
            }
        }
    }
}
