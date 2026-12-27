package fw.theatre;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Baked floor marks, hydrated on loaded chunks. Crossing the doorway only arms the existing cast. */
final class RoomFights {
    private static final Map<String,Room> rooms=new LinkedHashMap<>();
    private record Stage(BlockPos center,int rx,int rz){}
    private static final Map<String,Stage> original=new LinkedHashMap<>();
    private RoomFights(){}
    static void add(String id,String kind,BlockPos center,int rx,int rz){
        if(original.putIfAbsent(id,new Stage(center,rx,rz))!=null)
            throw new IllegalArgumentException("Duplicate encounter "+id);
    }
    static int size(){return rooms.size();}
    static boolean unlocked(String control){
        String id=CastTable.lock(control);
        if(id==null)return true;
        var room=rooms.get(id);
        return room!=null && room.finished;
    }
    static void prime(ServerLevel level){prime(level,fw.trials.Returns.round(level,fw.trials.Dungeon.THEATRE));}
    static void recast(ServerLevel level,int round){
        for(var room:rooms.values())room.retire();
        rooms.clear();
        prime(level,round);
    }
    private static void prime(ServerLevel level,int round){
        if(!rooms.isEmpty())throw new IllegalStateException("Duplicate cast initialization");
        int count=0,live=0,fallen=0;
        for(var cue:CastTable.load()){
            BlockPos center=SnowPlay.at(cue.east(),cue.floor(),cue.north());
            Stage stage=original.get(cue.key());
            if(stage!=null&&!stage.equals(new Stage(center,cue.rx(),cue.rz())))
                throw new IllegalStateException("Cast differs from stage geometry "+cue.key());
            Room room=new Room(variation(cue,round),center);
            rooms.put(room.id,room);
            room.populate(level);
            for(Slot slot:room.cast){
                count++;
                if(slot.actor!=null)live++;
                if(slot.defeated)fallen++;
            }
        }
        if(!rooms.keySet().containsAll(original.keySet()))throw new IllegalStateException("Missing stage");
        Theatre.LOG.info("SNOW CAST READY rooms={} slots={} present={} defeated={} pending={}",
                rooms.size(),count,live,fallen,count-live-fallen);
    }
    static CastTable variation(CastTable cue,int round){
        if(round<=1||cue.marks().size()<2)return cue;
        var marks=new ArrayList<>(cue.marks());
        // Keep elite rooms, heavy cues, original offsets and staggered attack clocks.
        for(int i=0;i<marks.size();i++){
            var m=marks.get(i);
            if(!fw.trials.Rotation.change(round,31*cue.key().hashCode()+i))continue;
            var type=switch(m.type()){
                case RAG -> RoomPlan.Type.THREAD;
                case THREAD -> RoomPlan.Type.RAG;
                default -> m.type();
            };
            marks.set(i,new CastTable.Mark(type,m.delay(),m.x(),m.z()));
        }
        return new CastTable(cue.key(),cue.east(),cue.floor(),cue.north(),cue.rx(),cue.rz(),java.util.List.copyOf(marks));
    }
    // Only on a proposed attack. A borrowed actor can still be aiming across the next doorway.
    static boolean clearToAttack(RoomActor actor,ServerPlayer target,long when,boolean heavy){
        for(Room r:rooms.values()){
            if(r.finished)continue;
            for(var slot:r.cast)
                if(slot.actor instanceof RoomActor other && other!=actor && other.conflicts(target,when,heavy))return false;
        }
        return true;
    }
    static void tick(ServerLevel level){
        if(level!=Theatre.world || groundwork.Integrated.freezes(level))return;
        for(var room:rooms.values())room.step(level);
    }
    static void clear(){
        for(var room:rooms.values())room.retire();
        rooms.clear();
        original.clear();
    }

    static final class Room {
        final String id,kind;
        final RoomPlan plan;
        final Vec3 origin;
        final AABB box;
        final int rx,rz;
        final Slot[] cast;
        final ArrayList<ServerPlayer> audience=new ArrayList<>(4);
        boolean running,finished;
        Room(CastTable cue,BlockPos center){
            this.id=cue.key();
            this.kind=cue.hintKey();
            this.rx=cue.rx();
            this.rz=cue.rz();
            this.plan=new RoomPlan(rx,rz);
            this.origin=Vec3.atBottomCenterOf(center);
            this.box=new AABB(origin.x-rx-.5,origin.y-.18,origin.z-rz-.5,
                              origin.x+rx+.5,origin.y+2.8,origin.z+rz+.5);
            boolean[] fallen=cue.restored(SnowPlay::done);
            cast=new Slot[cue.marks().size()];
            for(int i=0;i<cast.length;i++)cast[i]=new Slot(this,cue.marks().get(i),i,fallen[i]);
            finished=SnowPlay.done(CastTable.clearKey(id));
            if(!finished)finishIfClear();
        }
        boolean contains(ServerPlayer p){
            return p.level()==Theatre.world && p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isCreative()
                && plan.contains(p.getX()-origin.x,p.getY()-origin.y,p.getZ()-origin.z);
        }
        boolean supported(double x,double z){
            var level=Theatre.world;
            if(level==null)return false;
            BlockPos floor=BlockPos.containing(x,origin.y-1,z);
            return level.hasChunkAt(floor) && level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP);
        }
        void populate(ServerLevel level){
            for(var slot:cast)slot.ensure(level);
        }
        void step(ServerLevel level){
            if(finished)return;
            audience.clear();
            for(ServerPlayer p:level.players())if(contains(p))audience.add(p);
            if(audience.isEmpty()){
                if(running){
                    for(var slot:cast)slot.sleep();
                    running=false;
                }
                // Probe already available chunks only. Stagger probes for different rooms.
                if(((level.getGameTime()+id.hashCode())&7)==0)populate(level);
                return;
            }
            if(!running){
                running=true;
                for(var slot:cast)slot.wake();
                Theatre.LOG.info("SNOW_ROOM enter={} kind={} guests={}",id,kind,audience.size());
            }
            for(var slot:cast){
                slot.ensure(level);
                if(slot.solo!=null)slot.solo.step(level,audience);
            }
        }
        boolean finishIfClear(){
            for(Slot slot:cast)if(!slot.defeated)return false;
            if(!finished){
                SnowPlay.complete(CastTable.clearKey(id));
                finished=true;
                Theatre.LOG.info("SNOW_ROOM clear={} slots={}",id,cast.length);
                retire();
            }
            return true;
        }
        void retire(){
            for(var slot:cast)slot.cleanup();
            audience.clear();
            running=false;
        }
    }

    static final class Slot {
        final Room room;
        final CastTable.Mark part;
        final String key;
        final Vec3 mark;
        final int left,right,front,back;
        boolean defeated;
        PathfinderMob actor;
        Solo solo;
        int failures;
        long retry;
        Slot(Room room,CastTable.Mark part,int index,boolean defeated){
            this.room=room;
            this.part=part;
            this.defeated=defeated;
            this.key=CastTable.slotKey(room.id,room.cast.length,index);
            mark=room.origin.add(part.x(),0,part.z());
            var c=BlockPos.containing(mark);
            left=(c.getX()-2)>>4;right=(c.getX()+2)>>4;
            front=(c.getZ()-2)>>4;back=(c.getZ()+2)>>4;
        }
        void cleanup(){
            if(solo!=null){solo.clear();solo=null;}
            // Dead actors finish their ordinary non-pickable death pose, then vanilla removes them.
            if(actor!=null && actor.isAlive()&&!actor.isRemoved())actor.discard();
            actor=null;
            retry=0;
        }
        void sleep(){
            if(solo!=null)solo.pause();
            if(actor instanceof RoomActor m && m.isAlive() && !m.pursuing() && !m.returning())m.restAtDoor();
        }
        void wake(){
            if(actor instanceof RoomActor m && m.isAlive())m.setNoAi(false);
        }
        void killed(PathfinderMob who,DamageSource source){
            if(defeated || who!=actor || !(source.getEntity() instanceof ServerPlayer p)
                || !(who instanceof RoomActor m ? m.eligible(p) : room.contains(p)) || groundwork.Integrated.freezes(p.serverLevel()))return;
            defeated=true;
            if(room.cast.length>1)SnowPlay.complete(key);
            if(solo!=null)solo.defeat();
            Theatre.LOG.info("SNOW_ROOM fallen={} type={}",key,part.type());
            cleanup();
            room.finishIfClear();
        }
        void ensure(ServerLevel level){
            if(defeated)return;
            if(actor!=null){
                if(actor.isAlive()&&!actor.isRemoved()){
                    if(actor instanceof RoomActor m && !room.box.contains(m.position()))m.checkReturn(level);
                    return;
                }
                cleanup();
            }
            if(level.getGameTime()<retry)return;
            // Do not call getChunk(), add tickets or load adjacent floors on behalf of scenery.
            var source=level.getChunkSource();
            for(int cx=left;cx<=right;cx++)for(int cz=front;cz<=back;cz++)
                if(source.getChunkNow(cx,cz)==null)return;
            if(!spawn(level)){
                retry=level.getGameTime()+20;
                if(++failures==3)Theatre.LOG.warn("SNOW_CAST deferred={} mark={}",key,mark);
            }
        }
        private boolean spawn(ServerLevel level){
            PathfinderMob next=switch(part.type()){
                case RAG -> Ragling.TYPE.get().create(level);
                case THREAD -> Threader.TYPE.get().create(level);
                case PROMPT -> StageMob.PROMPTER.get().create(level);
                case CURTAIN -> StageMob.CURTAIN.get().create(level);
                case JUMPER -> Performer.JUMPER.get().create(level);
                case GUARD -> Performer.WARDEN.get().create(level);
            };
            if(next==null)return false;
            Vec3 spot=spot(level,next);
            if(spot==null)return false;
            float facing=Duel.face(room.origin.x-spot.x,room.origin.z-spot.z);
            next.moveTo(spot.x,spot.y,spot.z,facing,0);
            next.setYBodyRot(facing);
            next.setYHeadRot(facing);
            if(next instanceof RoomActor m){
                m.slot=this;
                m.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48);
                if(m instanceof Ragling rag){rag.wait=part.delay();rag.state("ready");}
                if(m instanceof StageMob stage){stage.wait=part.delay();stage.state("ready");}
                if(m instanceof Threader thread){thread.wait=part.delay();thread.state("ready");}
                if(!room.running)m.restAtDoor();
            }else if(next instanceof Performer star){
                star.elite=this;
                SoloBrain.Profile profile=SoloBrain.profile(star.part());
                star.getAttribute(Attributes.MAX_HEALTH).setBaseValue(profile.hp());
                star.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(profile.damage());
                star.setHealth(star.getMaxHealth());
                star.state(spot,facing,"idle",0,0,-1,0,0,spot);
            }
            if(!level.addFreshEntity(next))return false;
            actor=next;
            failures=0;
            if(next instanceof Performer star)solo=new Solo(this,star);
            if(Theatre.TRACE || solo!=null || !mark.equals(spot))
                Theatre.LOG.info("SNOW_ROOM spawn={} type={} hp={} delay={} adjusted={}",key,part.type(),next.getHealth(),part.delay(),!mark.equals(spot));
            return true;
        }

        /** First try the exact mark on the exported floor. Fall back only if occupied or obstructed. */
        Vec3 spot(ServerLevel level,PathfinderMob mob){
            double radius=mob.getBbWidth()*.5+.02;
            for(int i=0;i<5;i++){
                for(int u=-i;u<=i;u++)for(int v=-i;v<=i;v++){
                    if(Math.max(Math.abs(u),Math.abs(v))!=i)continue;
                    Vec3 at=mark.add(u*.5,0,v*.5);
                    if(!room.plan.fits(at.x-room.origin.x,at.z-room.origin.z,radius))continue;
                    if(!mark.equals(at) && !loaded(level,at))continue;
                    AABB body=new AABB(at.x-radius,at.y,at.z-radius,at.x+radius,at.y+mob.getBbHeight()+.06,at.z+radius);
                    if(!room.supported(at.x,at.z) || !room.supported(at.x-radius,at.z-radius)
                            || !room.supported(at.x+radius,at.z-radius) || !room.supported(at.x-radius,at.z+radius)
                            || !room.supported(at.x+radius,at.z+radius) || !level.noCollision(mob,body) || level.containsAnyLiquid(body)
                            || !level.getEntitiesOfClass(LivingEntity.class,body.inflate(.13),e->e.isAlive()&&!e.isSpectator()).isEmpty())continue;
                    return at;
                }
            }
            return null;
        }
        static boolean loaded(ServerLevel level,Vec3 at){
            var src=level.getChunkSource();
            var c=BlockPos.containing(at);
            for(int x=(c.getX()-2)>>4;x<=(c.getX()+2)>>4;x++)for(int z=(c.getZ()-2)>>4;z<=(c.getZ()+2)>>4;z++)
                if(src.getChunkNow(x,z)==null)return false;
            return true;
        }
    }
}
