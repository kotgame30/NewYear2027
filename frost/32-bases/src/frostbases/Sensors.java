package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.VanillaGameEvent;
import static frostbases.PowerType.*;

/** Contact reads a neighbour. Optics cross a line. Presence uses a cone and sight.
 * The last pickup receives discrete Minecraft events, never microphone data. */
final class Sensors {
    private Sensors(){}
    static Vec3 front(Station f){return Vec3.atLowerCornerOf(f.n.front().getNormal());}
    static Vec3 origin(Station f){return Vec3.atCenterOf(f.at).add(front(f).scale(.51));}
    static boolean clear(Station f,Vec3 source,Vec3 end) {
        if(!open(f,source,end))return false;
        if(f.n.grid!=null && (!f.n.grid.clouds.isEmpty() || f.n.grid.air.haze())){
            int steps=Math.max(1,(int)Math.ceil(source.distanceTo(end)*1.6));
            for(int i=0;i<=steps;i++)if(f.n.grid.veil(BlockPos.containing(source.lerp(end,(double)i/steps))))return false;
        }
        return true;
    }
    static boolean open(Station f,Vec3 source,Vec3 end) {
        return open(f,source,end,ClipContext.Fluid.NONE);
    }
    static boolean open(Station f,Vec3 source,Vec3 end,ClipContext.Fluid fluids) {
        BlockPos a=BlockPos.containing(source), b=BlockPos.containing(end);
        for(int x=Math.min(a.getX(),b.getX())>>4;x<=Math.max(a.getX(),b.getX())>>4;x++)
            for(int z=Math.min(a.getZ(),b.getZ())>>4;z<=Math.max(a.getZ(),b.getZ())>>4;z++)
                if(!f.here(new BlockPos(x<<4,a.getY(),z<<4)))return false;
        return f.level().clip(new ClipContext(source,end,ClipContext.Block.COLLIDER,fluids,
            net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()==HitResult.Type.MISS;
    }
    static boolean valid(Station f,Entity e) {
        if(!e.isAlive() || e.isSpectator() || e.isRemoved() || !f.here(e.blockPosition()))return false;
        if(e instanceof ServerPlayer p && !f.service().player(p))return false;
        return !RaidPolicy.frozen(f.level(),e.blockPosition()) && !f.service().reserved(e.blockPosition());
    }
    static boolean trusted(Station f,Entity e) {return trusted(f,YardPractice.actor(e));}
    static boolean trusted(Station f,UUID id) {
        return id!=null && (id.equals(f.n.owner()) || f.guestRole==GuestRole.VIEW && id.equals(f.guest) && f.guestEnd>f.clock());
    }
    private static boolean friendlyTarget(Station f,Entity e){
        if(trusted(f,e))return true;
        if(e instanceof ItemEntity item && trusted(f,item.getOwner()))return true;
        // A vehicle with only friendly riders is not a second hostile target.
        if(transport(e) && e.isVehicle()){
            boolean any=false;
            for(var rider:e.getIndirectPassengers()){
                if(!trusted(f,rider))return false;
                any=true;
            }
            return any;
        }
        return false;
    }
    private record DoorPulse(UUID actor,long until,boolean open){}
    private static final Map<ServerLevel,Map<BlockPos,DoorPulse>> DOOR_EVENTS=new WeakHashMap<>();
    static void doorEvent(VanillaGameEvent e){
        if(!(e.getLevel() instanceof ServerLevel w))return;
        if(ShelterService.forLevel(w)==null)return;
        var pos=BlockPos.containing(e.getEventPosition());
        if(!w.hasChunkAt(pos))return;
        var state=w.getBlockState(pos);
        if(!state.hasProperty(BlockStateProperties.OPEN))return;
        if(state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)
            pos=pos.below();
        var events=DOOR_EVENTS.computeIfAbsent(w,k->new HashMap<>());
        long t=w.getGameTime();
        events.values().removeIf(x->x.until()<t);
        if(events.size()>=256)events.clear();
        var cause=e.getCause();
        events.put(pos.immutable(),new DoorPulse(YardPractice.actor(cause),t+4,e.getVanillaEvent()==GameEvent.BLOCK_OPEN));
    }
    private static UUID doorActor(Station f,BlockPos pos,BlockState state,boolean open){
        var level=f.level();
        var gate=GateBlock.root(level,pos);
        if(gate!=null && gate.access.contactTick+4>=level.getGameTime())return gate.access.contactActor;
        if(state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)
            pos=pos.below();
        var events=DOOR_EVENTS.get(level);
        var pulse=events==null?null:events.get(pos);
        return pulse!=null && pulse.until()>=level.getGameTime() && pulse.open()==open?pulse.actor():null;
    }
    static boolean sector(Station f,LivingEntity e,int distance,double threshold) {
        if(!valid(f,e))return false;
        var start=origin(f);
        var target=e.getBoundingBox().getCenter();
        var delta=target.subtract(start);
        return delta.lengthSqr()<=distance*distance && delta.normalize().dot(front(f))>=threshold &&
            clear(f,start,target);
    }
    private static boolean presence(Station f) {
        int reach=Rules.VIEW_RANGE.get();
        var eye=origin(f);
        for(var e:f.level().getEntitiesOfClass(LivingEntity.class,new AABB(eye,eye).inflate(reach))) {
            if(f.mode!=1 && !(e instanceof ServerPlayer) || friendlyTarget(f,e)) continue;
            if(f.mode==0 && e.isShiftKeyDown() && e.position().distanceToSqr(eye)>6.25)continue;
            if(f.mode==0 && e.getX()==e.xo && e.getZ()==e.zo && Math.abs(e.getY()-e.yo)<.02)continue;
            if(!sector(f,e,reach,.73))continue;
            if(f.mode==0 && e instanceof ServerPlayer p && e.position().distanceToSqr(eye)>9 &&
                f.level().random.nextInt(20)<FieldTraining.points(FieldTraining.Task.EVADE,p,f.at))continue;
            return true;
        }
        return false;
    }
    static int reflector(Station f){
        for(int i=1;i<=Rules.BEAM_RANGE.get();i++){
            var p=f.at.relative(f.n.front(),i);
            if(!f.here(p) || RaidPolicy.frozen(f.level(),p))return 0;
            var state=f.level().getBlockState(p);
            if(state.is(Blocks.AMETHYST_BLOCK) || state.is(Blocks.POLISHED_ANDESITE))return i>1?i:0;
            if(!state.getCollisionShape(f.level(),p).isEmpty())return 0;
        }
        return 0;
    }
    static boolean transport(Entity e) {
        return e instanceof net.minecraft.world.entity.vehicle.AbstractMinecart ||
            e instanceof net.minecraft.world.entity.vehicle.Boat;
    }
    private static boolean ray(Station f,long t) {
        int distance=reflector(f);
        f.damaged=distance==0;f.message="Луч · нет отражателя";
        if(f.damaged){f.started=-1;return false;}
        Vec3 a=origin(f), b=a.add(front(f).scale(distance-1.02));
        var volume=new AABB(a,b).inflate(.045);
        for(var e:f.level().getEntities((Entity)null,volume)) {
            boolean selected=switch(f.mode){
                case 1 -> e instanceof ServerPlayer;
                case 3 -> transport(e);
                default -> e instanceof LivingEntity || e instanceof ItemEntity || transport(e);
            };
            if(!selected)continue;
            if(friendlyTarget(f,e))continue;
            if(!valid(f,e))continue;
            if(f.started<0)f.started=t;
            return f.mode!=2 || t-f.started>=6;
        }
        f.started=-1;return false;
    }
    // Legacy contacts point into a neighbouring door. A wall-mounted unit can
    // also sit on the lintel, with a short feeler reaching DOWN the exposed jamb.
    // Do not sample across a solid partition or invent an edge when retargeted.
    private static BlockPos contactTarget(Station f){
        var w=f.level();
        var ahead=f.at.relative(f.n.front());
        if(!f.here(ahead))return null;
        if(w.getBlockState(ahead).hasProperty(BlockStateProperties.OPEN))return ahead;
        var backing=f.at.relative(f.n.front().getOpposite());
        var jamb=backing.below();
        if(f.n.lined() || !f.here(backing) || !f.here(jamb) ||
            RaidPolicy.frozen(w,backing) || f.service().reserved(backing))return null;
        var mount=w.getBlockState(backing);
        if(!mount.isFaceSturdy(w,backing,f.n.front()) &&
            !(mount.getBlock() instanceof PowerBlock wire && wire.type==CABLE))return null;
        var clearance=w.getBlockState(f.at.below());
        if(!clearance.isAir() && !(clearance.getBlock() instanceof MechanicalSeal))return null;
        return MechanicalSeal.entrance(w.getBlockState(jamb))?jamb:null;
    }
    private static boolean contact(Station f) {
        var p=contactTarget(f);
        if(p==null || RaidPolicy.frozen(f.level(),p) || f.service().reserved(p)){
            f.damaged=true;f.started=-1;f.contactDoor=null;
            f.message="Поставь над дверью или язычком к ней";return false;
        }
        var s=f.level().getBlockState(p);
        f.damaged=false;
        int next=s.getValue(BlockStateProperties.OPEN)?1:0;
        boolean edge=p.equals(f.contactDoor) && f.started!=-1 && f.started!=next;
        f.contactDoor=p;
        f.started=next;
        return edge && !trusted(f,doorActor(f,p,s,next==1)) && (f.mode==2 || next==(f.mode==1?0:1));
    }
    static void event(Station f,VanillaGameEvent e) {
        if(f.type!=GEOPHONE || !f.live || f.jam || !f.n.active || !f.n.livePort() || f.group==null)return;
        var k=e.getVanillaEvent();
        if(!(k==GameEvent.BLOCK_DESTROY || f.mode>=1 && k==GameEvent.BLOCK_PLACE ||
            f.mode==2 && (k==GameEvent.STEP || k==GameEvent.HIT_GROUND)))return;
        if(e.getCause() instanceof LivingEntity entity &&
            (trusted(f,entity) || entity.isShiftKeyDown() && k==GameEvent.STEP))return;
        vibration(f,e.getEventPosition(),"Удар · кладка");
    }
    static void tool(Station f,BlockPos at,String noise,ServerPlayer actor){
        if(f.type!=GEOPHONE || !f.live || f.jam || !f.n.active || !f.n.livePort() || f.group==null ||
            actor!=null && trusted(f,actor))return;
        vibration(f,Vec3.atCenterOf(at),noise);
    }
    private static void vibration(Station f,Vec3 end,String event){
        Vec3 start=Vec3.atCenterOf(f.at);
        if(start.distanceToSqr(end)>36 || !f.here(BlockPos.containing(end)) ||
            RaidPolicy.frozen(f.level(),BlockPos.containing(end)) || f.service().reserved(BlockPos.containing(end)))return;
        // A wool lining muffles vibration; avoid resolving any cell outside a loaded border.
        for(int i=1;i<=12;i++) {
            var p=BlockPos.containing(start.lerp(end,i/12d));
            if(!f.here(p) || f.level().getBlockState(p).is(net.minecraft.tags.BlockTags.DAMPENS_VIBRATIONS))return;
        }
        pulse(f,f.level().getGameTime(),event);
    }
    static void pulse(Station f,long t,String text) {
        if(t>=f.until) SignalLine.call(f,t,text);
        f.until=t+48;
    }
    static void sample(Station f,long t) {
        if(f.jam){f.lit=false;f.output(0);return;}
        if(f.nextSample==0 && f.type!=TRIP)f.nextSample=t+Math.floorMod(f.at.hashCode(),f.type==BEAM?2:5);
        if(f.type==TRIP || f.type!=GEOPHONE && t>=f.nextSample){
            boolean hit=switch(f.type){
                case TRIP -> contact(f);
                case BEAM -> ray(f,t);
                case WATCH -> presence(f);
                default -> false;
            };
            f.nextSample=t+(f.type==BEAM?2:5);
            // Distinguish a new crossing from a person remaining in a live beam.
            if(f.type==BEAM){
                if(hit && !f.beamOccupied)f.crossedAt=t;
                f.beamOccupied=hit;
            }
            if(hit)pulse(f,t,switch(f.type){
                case TRIP -> f.started==1?"Дверь открыта":"Дверь закрыта";
                case BEAM -> f.mode==3?"Прошёл транспорт":"Пересечение луча";
                default -> "Движение в секторе";
            });
        }
        f.lit=t<f.until && !f.damaged;
        // A held dry contact is a mechanical state, not an endless alarm.
        // On load restore the pin, but never replay the opening on the line.
        boolean pin=f.type==TRIP && f.mode==3 ? f.started==1 && !f.damaged : f.lit;
        f.output(pin?15:0);
    }
    static void ring(Station f,ServerPlayer p,int radius){
        for(int i=0;i<36;i++){
            double a=Math.PI*i/18;
            var point=Vec3.atCenterOf(f.at).add(radius*Math.cos(a),0,radius*Math.sin(a));
            if(f.here(BlockPos.containing(point)))mark(f,p,point);
        }
    }
    static void survey(Station f,ServerPlayer p){
        if(f.type==TRIP){
            var door=f.contactDoor;
            if(door!=null && f.here(door)){
                var start=Vec3.atCenterOf(f.at);
                var end=Vec3.atCenterOf(door);
                for(int i=1;i<=5;i++)mark(f,p,start.lerp(end,i/5.));
            }
            return;
        }
        int len=f.type==BEAM?reflector(f)-1:f.type==GEOPHONE?6:Rules.VIEW_RANGE.get();
        var dir=front(f);var side=new Vec3(-dir.z,0,dir.x);var base=Vec3.atCenterOf(f.at);
        if(f.type==GEOPHONE) {
            for(int i=0;i<24;i++)mark(f,p,base.add(Math.cos(i*Math.PI/12)*len,0,Math.sin(i*Math.PI/12)*len));
        } else {
            for(int i=1;i<=len;i++) {
                Vec3 middle=base.add(dir.scale(i));
                if(f.type==WATCH) {
                    for(int j=-1;j<=1;j++){
                        Vec3 pt=middle.add(side.scale(j*i*.92));
                        if(pt.distanceToSqr(base)<=len*len && clear(f,origin(f),pt))mark(f,p,pt);
                    }
                } else mark(f,p,middle);
            }
        }
    }
    static void mark(Station f,ServerPlayer p,Vec3 point){
        f.level().sendParticles(p,ParticleTypes.END_ROD,false,point.x,point.y,point.z,1,0,0,0,0);
    }
}
