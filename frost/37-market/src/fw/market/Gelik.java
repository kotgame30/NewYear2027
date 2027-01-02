package fw.market;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/**
 * Moving chassis with four indexed seats. Three body sections collide. Moving doors supply
 * pick volumes only, so neither the tailgate nor a bystander can shove a player into the body.
 * +Z points to the boot, even when the world-space parking spot is rotated.
 */
public final class Gelik extends Entity {
    private static final int CABIN=0, NOSE=1, BOOT=2, GATE=3, PANEL=4, PARTS=8;
    private static final int LAMPS=16,DOME=32,RESERVED=64;
    private static final AABB[] BODY={
        new AABB(-.913,.33,-.894,.913,2.01,1.065),
        new AABB(-.935,.30,-2.324,.935,1.29,-.894),
        new AABB(-.923,.36,1.065,.923,2.01,2.248)
    };
    private static final AABB TAIL=new AABB(.04,.727,-.104,1.66,1.925,.034);
    private static final AABB SPARE=new AABB(.38,.773,.032,1.18,1.58,.432);
    private static final AABB LEAF=new AABB(-.135,.49,-.012,.077,1.903,.939);
    private static final AABB LEFT=new AABB(-LEAF.maxX,LEAF.minY,LEAF.minZ,-LEAF.minX,LEAF.maxY,LEAF.maxZ);
    private static final int NONE=-1, REQUEST=8, SHOP=9, CLOSE=10, ROADSIDE=15;
    private static EntityDataAccessor<Integer> integer(){
        return SynchedEntityData.defineId(Gelik.class,EntityDataSerializers.INT);
    }
    private static final EntityDataAccessor<Integer> ACTOR=integer(),PART=integer(),
        STATE=integer(),RADIO=integer();
    private static final EntityDataAccessor<Long> BEEP=SynchedEntityData.defineId(Gelik.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> LOCK=SynchedEntityData.defineId(Gelik.class,EntityDataSerializers.LONG);
    private static final List<EntityDataAccessor<Integer>> SEATS=List.of(integer(),integer(),integer(),integer());

    private Foma owner;
    private final int[] motion=new int[4],lastMotion=new int[4];
    private final long[] closeAt=new long[4],nextPress=new long[4];
    private final ServerPlayer[] entering=new ServerPlayer[4];
    private int cameraRider=-1;
    private float cameraHeading;
    private long nextStation,nextLamp;
    private int boarding=-1;
    private double snow;
    private AABB panelBounds;
    private double panelFraction;
    private float panelYaw;
    private Vec3 panelOrigin;

    Gelik(EntityType<? extends Gelik> type,Level level){
        super(type,level);
        setNoGravity(true);
        setInvulnerable(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(ACTOR,-1).define(PART,-1).define(STATE,LAMPS).define(RADIO,0).define(BEEP,-100L).define(LOCK,-800L);
        for(var slot:SEATS)b.define(slot,-1);
    }
    @Override protected void readAdditionalSaveData(CompoundTag data){}
    @Override protected void addAdditionalSaveData(CompoundTag data){}
    @Override public boolean hurt(DamageSource source,float amount){
        if(!level().isClientSide&&amount>0&&owner!=null&&source.getEntity() instanceof ServerPlayer p&&Market.active(p)){
            owner.voice.impact(owner,p);
            owner.life.record(p,"push");
        }
        return false;
    }
    @Override public boolean isPickable(){
        int part=part();
        if(part<PANEL)return part>=0;
        var car=cabin(owner);
        return car!=null&&car.motion[part-PANEL]>0;
    }
    boolean obstacle(){return part()>=0&&(part()<=GATE||isPickable());}
    @Override public boolean canBeCollidedWith(){return part()>=0&&part()<=BOOT;}
    private int part(){return entityData.get(PART);}
    public Foma foma(){return owner;}
    public static Gelik cabin(Foma f){
        if(f==null||f.frames.isEmpty())return null;
        Gelik car=f.frames.getFirst();
        return car.isRemoved()||car.part()!=CABIN?null:car;
    }
    static boolean spawn(Foma f,ServerLevel world){
        double rise=world.getBlockState(BlockPos.containing(f.local(0,0,0))).is(Blocks.SNOW)?.122:0;
        for(int i=0;i<PARTS;i++){
            Gelik box=new Gelik(Foma.CAR.get(),world);
            box.owner=f;
            box.snow=rise;
            box.entityData.set(ACTOR,f.getId());
            box.entityData.set(PART,i);
            double z=i==NOSE?-1.61:i==BOOT?1.66:i==GATE?2.27:i>=PANEL?pivotZ(i-PANEL):0;
            double x=i>=PANEL?side(i-PANEL)*.896:i==GATE?-.86:0;
            box.setPos(f.local(x,rise,z));
            if(i>BOOT)box.align(cabin(f));
            if(!world.addFreshEntity(box))return false;
            f.frames.add(box);
        }
        return true;
    }
    static boolean intact(Foma f){
        if(f.frames.size()!=PARTS)return false;
        for(int i=0;i<PARTS;i++)if(f.frames.get(i).isRemoved())return false;
        return true;
    }
    static void stop(Foma f){
        evacuate(f);
        f.frames.forEach(Entity::discard);
        f.frames.clear();
    }
    static void evacuate(Foma f){
        var car=cabin(f);
        if(car!=null)car.ejectPassengers();
    }
    static void eject(Foma f,ServerPlayer player){
        var car=cabin(f);
        if(car!=null)car.disembark(player);
    }
    // The safe landing is chosen by vanilla *after* removePassenger.
    // A look packet can follow the cab button in the very same tick. Validate
    // it against the actual landing, never against the former seat inside the car.
    void disembark(Entity rider){
        if(rider.getVehicle()!=this)return;
        rider.stopRiding();
        if(!rider.isPassenger()&&rider instanceof ServerPlayer p&&p.connection!=null)
            p.connection.resetPosition();
    }
    static boolean occupied(Foma f){
        var car=cabin(f);
        return car!=null&&car.isVehicle();
    }
    static boolean sealed(Foma f){
        var car=cabin(f);
        if(car==null||f.ridePass.unready(car)||f.door()>0)return false;
        for(int i=0;i<4;i++)if(car.doorOpen(i)||car.motion[i]>0)return false;
        return true;
    }
    static boolean reserveDriver(Foma f,boolean reserve){
        var car=cabin(f);
        if(car==null||reserve&&car.taken(0))return false;
        car.flag(RESERVED,reserve);
        return true;
    }
    static boolean offerClear(Foma f){
        Gelik car=cabin(f);
        if(car==null||!car.freeSeat(1)||car.entering[1]!=null||car.motion[1]!=0||car.doorOpen(1)||f.travelling())return false;
        var hinge=car.worldSpace(hinge(1));
        for(int frame=0;frame<=10;frame++){
            var bounds=rotate(leaf(1),hinge,f.angle()+angle(1,frame/10.)).inflate(.02);
            if(f.level().getBlockCollisions(car,bounds).iterator().hasNext()||
                !f.level().getEntities(car,bounds,e->e instanceof net.minecraft.world.entity.LivingEntity&&!e.isSpectator()).isEmpty())return false;
        }
        return true;
    }
    static void offer(Foma f,boolean open){
        Gelik car=cabin(f);
        if(car!=null&&car.freeSeat(1)&&car.entering[1]==null&&car.doorOpen(1)!=open)car.swing(1,open,110);
    }
    static void driverDoor(Foma f,boolean open){
        var car=cabin(f);
        if(car!=null)car.swing(0,open,140);
    }
    static void closeDoors(Foma f){
        var car=cabin(f);
        if(car!=null)for(int i=0;i<4;i++)car.swing(i,false,0);
    }
    static void offerExit(Foma f){
        var car=cabin(f);
        if(car!=null)for(int i=0;i<4;i++)if(car.taken(i)&&!f.ridingAlong(i))car.swing(i,true,52);
    }
    static void vacateDriver(Foma f){
        var car=cabin(f);
        if(car!=null)for(var rider:List.copyOf(car.getPassengers()))if(car.seat(rider)==0)car.disembark(rider);
    }
    static void invitePassenger(Foma f){invitePassenger(f,true);}
    static boolean invitePassenger(Foma f,boolean urgent){
        var car=cabin(f);
        if(car==null||!Journey.accepting()||f.travelling())return false;
        ServerPlayer guest=null;
        int seat=-1;
        double best=Double.POSITIVE_INFINITY;
        for(var e:f.level().players()){
            if(!(e instanceof ServerPlayer p)||p.isInvisible()||p.isShiftKeyDown()||!car.allowed(p)||
                f.dispute.banned(p)||!f.canBoard(p)||!p.hasLineOfSight(f))continue;
            var at=car.carSpace(p.position());
            int aimed=car.handle(p);
            for(int i=1;i<=3;i++){
                if(!car.freeSeat(i)||car.entering[i]!=null||at.x*side(i)<-.15)continue;
                var door=car.worldSpace(new Vec3(1.05*side(i),1.18,seatZ(i)));
                double d=door.distanceToSqr(p.getEyePosition());
                if(d>(urgent?36:20)||!car.unobstructed(p,door))continue;
                if(!urgent&&(car.doorOpen(i)||p.getLookAngle().dot(door.subtract(p.getEyePosition()).normalize())<.06))continue;
                // At the B-pillar both handles can be in reach. Respect the
                // door being looked at before using distance as a tie breaker.
                if(aimed!=i)d+=36;
                if(d>=best)continue;
                best=d;guest=p;seat=i;
            }
        }
        if(guest!=null){
            car.swing(seat,true,106);
            if(urgent)f.voice.urgentSeat(f,guest);
            else{f.routine.notice(guest);f.voice.opened(f,guest,seat);}
        }
        return guest!=null;
    }
    boolean enteringPassenger(){return entering[1]!=null||entering[2]!=null||entering[3]!=null;}
    boolean enclosed(ServerPlayer p){
        int i=seat(p);
        if(i<1||!hasPassenger(p))return false;
        for(int j=0;j<4;j++)if(doorOpen(j)||motion[j]>0)return false;
        return true;
    }
    private boolean flag(int bit){return (entityData.get(STATE)&bit)!=0;}
    private void flag(int bit,boolean on){
        int value=entityData.get(STATE);
        entityData.set(STATE,on?value|bit:value&~bit);
    }
    public boolean lamps(){return flag(LAMPS);}
    void headlights(boolean on){flag(LAMPS,on);}
    void toot(){
        if(level().getGameTime()-entityData.get(BEEP)<35)return;
        entityData.set(BEEP,level().getGameTime());
        owner.voice.cue(owner,"beep_twice");
    }
    public boolean dome(){return flag(DOME)||(entityData.get(STATE)&15)!=0;}
    public int radio(){return entityData.get(RADIO);}
    // The amber heater lamp and the server-side thaw use the same physical
    // conditions. A passenger opening any door interrupts the heat.
    public boolean heated(){
        if(owner==null||!owner.isAlive()||!owner.engine()||owner.opening()||owner.door()>.04)return false;
        for(int i=0;i<4;i++)if(doorOpen(i)||opening(i,1)>.05)return false;
        return true;
    }
    public boolean doorOpen(int slot){return flag(1<<slot);}
    public double opening(int slot,float partial){
        double t=(lastMotion[slot]+(motion[slot]-lastMotion[slot])*partial)*.1;
        return t*t*(3-2*t);
    }
    public double press(float partial){
        return Math.max(0,1-(level().getGameTime()+partial-entityData.get(BEEP))/7.);
    }
    private static int side(int slot){return (slot&1)==0?-1:1;}
    private static double pivotZ(int slot){return slot<2?-.873:.095;}
    private static double seatZ(int slot){return slot<2?-.269:.688;}
    private static Vec3 seatLocal(int slot){
        return new Vec3(side(slot)*.405,slot<2?.031:.06,seatZ(slot));
    }
    private static Vec3 hinge(int slot){return new Vec3(.896*side(slot),0,pivotZ(slot));}
    private static double angle(int slot,double fraction){return side(slot)*(slot<2?68:62)*fraction;}
    private static Vec3 turn(Vec3 v,double angle){return v.yRot((float)(angle*Mth.DEG_TO_RAD));}
    private Vec3 carSpace(Vec3 world){return turn(world.subtract(owner.local(0,snow,0)),-owner.angle());}
    private Vec3 worldSpace(Vec3 local){return owner.local(local.x,local.y+snow,local.z);}
    private static AABB leaf(int slot){
        return side(slot)>0?LEAF:LEFT;
    }
    private static AABB rotate(AABB box,Vec3 pivot,double yaw){
        var c=pivot.add(turn(box.getCenter(),yaw));
        double r=yaw*Mth.DEG_TO_RAD,s=Math.abs(Math.sin(r)),a=Math.abs(Math.cos(r));
        return AABB.ofSize(c,box.getXsize()*a+box.getZsize()*s,box.getYsize(),box.getZsize()*a+box.getXsize()*s);
    }
    // An angled section has square world-space corners outside the oriented
    // body. Vanilla cannot resolve an overlap if we move such a corner into a
    // player between two movement packets. Stop before contact, including when
    // reversing. Round the pose exactly as in Foma.ride's synchronized fields.
    static boolean aboveRoof(Level w,Course.Point pose,AABB box){
        double snow=w.getBlockState(BlockPos.containing(pose.pos())).is(Blocks.SNOW)?.122:0;
        return box.minY+.00001>=(float)pose.y()+snow+BODY[CABIN].maxY;
    }
    static boolean blocks(Course.Point pose,AABB player){
        Vec3 centre=new Vec3((float)pose.x(),(float)pose.y(),(float)pose.z());
        AABB margin=player.inflate(.05).expandTowards(0,-.122,0);
        for(var section:BODY)
            if(rotate(section,centre,(float)pose.yaw()).intersects(margin))return true;
        return false;
    }
    // setPos (including the vanilla network lerp) recreates the bounding box.
    // Never let that restore a generic 1.94 m cube between chassis updates.
    @Override protected AABB makeBoundingBox(){
        if(panelBounds!=null)return panelBounds;
        if(owner!=null&&canBeCollidedWith())
            return rotate(BODY[part()],owner.local(0,snow,0),owner.angle());
        return super.makeBoundingBox();
    }
    // The driver's pose and the individual section positions travel in separate
    // packets at different rates. Apply the whole pose before local player input.
    static void syncBody(Foma actor){
        if(!actor.level().isClientSide||actor.frames.isEmpty())return;
        var at=BlockPos.containing(actor.local(0,0,0));
        double rise=actor.level().getBlockState(at).is(Blocks.SNOW)?.122:0;
        for(var part:actor.frames)if(!part.isRemoved()&&part.canBeCollidedWith()){
            part.snow=rise;
            part.setBoundingBox(part.makeBoundingBox());
        }
    }
    // Entity metadata can arrive in either order. Bind a section as soon as
    // both entities are present, including when a client starts tracking mid-leg.
    private boolean bindBody(){
        int i=part();
        if(i<0||!(level().getEntity(entityData.get(ACTOR)) instanceof Foma f))return false;
        owner=f;
        snow=level().getBlockState(BlockPos.containing(f.local(0,0,0))).is(Blocks.SNOW)?.122:0;
        if(i<=BOOT){
            f.frames.removeIf(e->e.isRemoved()||e.part()==i);
            if(i==CABIN)f.frames.addFirst(this);
            else f.frames.add(this);
            setBoundingBox(makeBoundingBox());
        }
        return true;
    }
    @Override public void onSyncedDataUpdated(List<SynchedEntityData.DataValue<?>> values){
        super.onSyncedDataUpdated(values);
        if(level().isClientSide&&(owner==null||owner.isRemoved()))bindBody();
    }
    private void align(Gelik car){
        int i=part();
        double fraction=i==GATE?owner.door():car.opening(i-PANEL,1);
        float heading=owner.angle();
        if(panelBounds!=null&&panelFraction==fraction&&panelYaw==heading&&panelOrigin==position())return;
        panelFraction=fraction;panelYaw=heading;panelOrigin=position();
        // Compose both rotations before taking world bounds. Rotating the enclosing
        // box a second time used to leave a large invisible pick target on bends.
        if(i==GATE){
            var hinge=owner.local(-.86,snow,2.27);
            double yaw=heading-100*fraction;
            panelBounds=rotate(TAIL,hinge,yaw).minmax(rotate(SPARE,hinge,yaw));
        }else{
            int slot=i-PANEL;
            panelBounds=rotate(leaf(slot),worldSpace(hinge(slot)),heading+angle(slot,fraction));
        }
        setBoundingBox(panelBounds);
    }
    static void follow(Foma f){
        if(f.frames.isEmpty())return;
        double rise=f.level().getBlockState(BlockPos.containing(f.local(0,0,0))).is(Blocks.SNOW)?.122:0;
        for(var part:f.frames)part.follow(rise);
    }
    private void follow(double rise){
        int i=part();
        snow=rise;
        double z=i==NOSE?-1.61:i==BOOT?1.66:i==GATE?2.27:i>=PANEL?pivotZ(i-PANEL):0;
        double x=i>=PANEL?side(i-PANEL)*.896:i==GATE?-.86:0;
        setPos(owner.local(x,snow,z));
        if(i>BOOT){
            panelOrigin=null;
            align(cabin(owner));
        }
        if(i==CABIN&&isVehicle())for(var rider:getPassengers()){
            positionRider(rider);
            // The server steers this car after the ordinary movement tick.
            // A passenger need not send a new look packet to keep their view
            // centred. Move the existing player tracker once at a chunk edge.
            // This adds no tickets for the road or for an unoccupied car.
            if(rider instanceof ServerPlayer p&&owner.travelling()&&p.level()==level()&&!p.hasDisconnected()){
                var last=p.getLastSectionPos();
                var actual=p.chunkPosition();
                if(last.x()!=actual.x||last.z()!=actual.z)p.serverLevel().getChunkSource().move(p);
            }
        }
    }
    @Override public void tick(){
        int i=part();
        if(!level().isClientSide){
            if(owner==null||owner!=Foma.live||owner.isRemoved()){
                if(isVehicle())ejectPassengers();
                discard();
                return;
            }
        }else if((owner==null||owner.isRemoved())&&!bindBody())return;
        Gelik car=cabin(owner);
        if(car==null||i<0)return;
        if(i==CABIN){
            if(level().isClientSide&&owner.travelling())
                snow=level().getBlockState(BlockPos.containing(owner.local(0,0,0))).is(Blocks.SNOW)?.122:0;
            for(int j=0;j<4;j++){
                if(!level().isClientSide&&doorOpen(j)&&level().getGameTime()>=closeAt[j])
                    swing(j,false,0);
                lastMotion[j]=motion[j];
                motion[j]=Mth.clamp(motion[j]+(doorOpen(j)?1:-1),0,10);
                if(!level().isClientSide&&entering[j]!=null&&motion[j]>=6){
                    var guest=entering[j];entering[j]=null;
                    if(allowed(guest)&&!owner.inTransit()&&doorOpen(j)&&owner.canBoard(guest,j)
                        &&(aim(guest,guest.getLookAngle(),guest.isShiftKeyDown())==j||
                        j>0&&stillAtDoor(guest,j)))board(guest,j);
                }
            }
            if(!level().isClientSide)entityData.set(RADIO,owner.voice.channel());
        }
        if(i>BOOT){
            if(level().isClientSide&&snow!=car.snow){snow=car.snow;panelOrigin=null;}
            align(car);
        }
    }
    private void sound(Vec3 local,SoundEvent effect,float volume,float pitch){
        Vec3 pos=worldSpace(local);
        level().playSound(null,pos.x,pos.y,pos.z,effect,SoundSource.NEUTRAL,volume,pitch);
    }
    // The latch gives physical feedback on a refused click. No chat or HUD.
    private void locked(int slot){
        long now=level().getGameTime();
        if(now-(entityData.get(LOCK)>>4)<12)return;
        boolean occupied=slot<4&&(occupiedSeat(slot)||entering[slot]!=null);
        entityData.set(LOCK,(now<<4)|(occupied?8:0)|slot);
        owner.voice.cue(owner,"lock",slot);
    }
    public int lockedHandle(){
        long state=entityData.get(LOCK),elapsed=level().getGameTime()-(state>>4);
        return elapsed>=0&&elapsed<21?(int)(state&15):-1;
    }
    private void swing(int slot,boolean open,int delay){
        if(!open)entering[slot]=null;
        if(open!=doorOpen(slot)&&owner!=null){
            if(open)owner.voice.cue(owner,"door_open",slot);
            else if(motion[slot]>0)owner.voice.cue(owner,isVehicle()?"door_close":"slam",slot);
        }
        flag(1<<slot,open);
        closeAt[slot]=level().getGameTime()+delay;
    }

    private record Pick(int area,double distance){}
    private static Pick clip(Pick prev,int area,AABB box,Vec3 start,Vec3 end){
        var at=box.clip(start,end);
        if(at.isEmpty())return prev;
        double d=start.distanceToSqr(at.get());
        return d<prev.distance?new Pick(area,d):prev;
    }
    private static Pick panel(Pick best,int area,AABB box,Vec3 eye,Vec3 end,Vec3 pivot,double yaw){
        return clip(best,area,box,turn(eye.subtract(pivot),-yaw),turn(end.subtract(pivot),-yaw));
    }
    // A render pick can hit a neighbouring shell, the moving panel, or the inside
    // of a bounding box. Treat an opened door and its aperture as the same seat.
    private int aim(Player player,Vec3 direction,boolean sneak){
        Vec3 origin=player.getEyePosition();
        Vec3 ray=origin.add(direction.scale(Math.min(5,player.entityInteractionRange()+.08)));
        var wall=level().clip(new ClipContext(origin,ray,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
        Vec3 a=carSpace(origin),b=carSpace(wall.getType()==HitResult.Type.MISS?ray:wall.getLocation());
        Pick best=new Pick(NONE,Double.MAX_VALUE);
        for(int i=0;i<BODY.length;i++)best=clip(best,i,BODY[i],a,b);
        var pivot=new Vec3(-.86,0,2.27);
        double rear=owner.door();
        best=panel(best,GATE,TAIL,a,b,pivot,-100*rear);
        best=panel(best,GATE,SPARE,a,b,pivot,-100*rear);
        for(int i=0;i<4;i++)
            best=panel(best,PANEL+i,leaf(i),a,b,hinge(i),angle(i,opening(i,1)));
        if(best.area==NONE)return NONE;
        Vec3 point=a.add(b.subtract(a).normalize().scale(Math.sqrt(best.distance)));
        Vec3 hit=worldSpace(point);
        // Respect whoever is actually in front of the metal, especially Foma.
        for(var e:level().getEntities(player,new AABB(origin,hit).inflate(.18),
            e->!(e instanceof Gelik)&&!e.isSpectator()&&e.isPickable()&&e.getVehicle()!=this)){
            var box=e.getBoundingBox().inflate(Math.min(.15,e.getPickRadius()));
            if(box.contains(origin)||box.clip(origin,hit).isPresent())return NONE;
        }
        // Keep the driver's window and rear hatch as the counter. While
        // parked on the shoulder the other three handles work as at a dock.
        boolean stop=owner.roadside();
        if(stop&&(best.area==NOSE||best.area==GATE||best.area==BOOT))return ROADSIDE;
        if(owner.inTransit()||best.area==NOSE)return NONE;
        if(best.area==GATE||best.area==BOOT){
            if(a.z<2.10||best.area==BOOT&&(point.z<2.218||point.y<.53))return NONE;
            return rear>=.76?SHOP:REQUEST;
        }
        int slot;
        if(best.area>=PANEL){
            slot=best.area-PANEL;
            if(a.x*side(slot)<.81)return NONE;
        }else{
            if(Math.abs(point.x)<.80||point.y<.435||point.y>1.955||a.x*Math.signum(point.x)<.84)return NONE;
            slot=(point.x<0?0:1)+(point.z>=.095?2:0);
        }
        if(stop&&slot==0)return ROADSIDE;
        return doorOpen(slot)&&sneak?CLOSE+slot:slot;
    }
    /** Shared client pick for the physical handle highlight and use binding. */
    public int handle(Player player){
        if(player==null||owner==null||player.isPassenger()||player.isSpectator()||part()!=CABIN||
            player.level()!=level()||player.distanceToSqr(this)>64||owner.travelling()&&!owner.roadside())return NONE;
        int zone=aim(player,player.getLookAngle(),player.isShiftKeyDown());
        if(zone==SHOP||zone==REQUEST)return 4;
        if(zone==ROADSIDE)return 5;
        return zone>=CLOSE?zone-CLOSE:zone;
    }
    public static Gelik focus(Player player){
        if(player.isPassenger()||player.isSpectator())return null;
        for(var car:player.level().getEntitiesOfClass(Gelik.class,player.getBoundingBox().inflate(8),e->e.part()==CABIN))
            if(car.handle(player)!=NONE)return car;
        return null;
    }
    private boolean allowed(ServerPlayer p){
        return owner!=null&&owner==Foma.live&&owner.intact()&&owner.level()==p.level()&&!p.isPassenger()&&
            !p.isSleeping()&&Market.ready(p)&&!Page.busy(p)&&p.distanceToSqr(this)<=64&&
            (owner.roadside()||!owner.travelling()&&!owner.parking.busy());
    }
    private boolean unobstructed(ServerPlayer p,Vec3 at){
        return level().clip(new ClipContext(p.getEyePosition(),at,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    // The moving leaf can cross the reticle during its six-tick stroke. The original
    // server pick still applies if the passenger remains on this side within reach.
    private boolean stillAtDoor(ServerPlayer p,int slot){
        var at=carSpace(p.position());
        var door=worldSpace(new Vec3(.93*side(slot),1.17,seatZ(slot)));
        return at.x*side(slot)>.8&&Math.abs(at.z-seatZ(slot))<1.6&&
            p.getEyePosition().distanceToSqr(door)<=Math.pow(p.entityInteractionRange(),2)&&unobstructed(p,door);
    }
    // Called for both the bound use input and a native interact packet. The server
    // always uses its own eye position, block collision, moving leaves and seat map.
    void touch(ServerPlayer p,float pitch,float yaw,boolean sneak){
        if(!Float.isFinite(pitch)||!Float.isFinite(yaw)||Math.abs(pitch)>90||!allowed(p))return;
        Vec3 direction=Vec3.directionFromRotation(pitch,Mth.wrapDegrees(yaw));
        if(direction.dot(p.getLookAngle())<.70)return;
        int zone=aim(p,direction,sneak||p.isShiftKeyDown());
        if(zone==NONE)return;
        if(zone==ROADSIDE){owner.openRoadside(p);return;}
        if(zone==SHOP||zone==REQUEST){
            if(Journey.leaving()||owner.guard.unsafe()||Dispute.closed()||owner.dispute.down||owner.dispute.banned(p))locked(4);
            else if(zone==SHOP)owner.open(p,true);
            else owner.requestTrunk(p);
            return;
        }
        int slot=zone>=CLOSE?zone-CLOSE:zone;
        if(!owner.canBoard(p,slot)||taken(slot)||entering[slot]!=null&&entering[slot]!=p){locked(slot);return;}
        if(zone>=CLOSE){swing(zone-CLOSE,false,0);return;}
        if(zone>0&&!Journey.newEntry()){locked(slot);return;}
        if(!doorOpen(zone)){
            swing(zone,true,155);
            // Use boards a passenger in one continuous stroke. Sneak-use just
            // operates the leaf. The driver still has a separate warning step.
            if(zone!=0&&!sneak&&!p.isShiftKeyDown())entering[zone]=p;
            if(!owner.emergency()&&!owner.guard.unsafe()&&(!Journey.leaving()||owner.roadside())){
                owner.routine.notice(p);owner.voice.opened(owner,p,zone);
            }
        }else if(motion[zone]>=6)board(p,zone);
        else if(entering[zone]==null)entering[zone]=p;
    }
    static void interact(Foma f,ServerPlayer p,Entity target,Vec3 ignoredHit){
        Gelik car=cabin(f);
        if(car!=null&&f.frames.contains(target))car.touch(p,p.getXRot(),p.getYRot(),p.isShiftKeyDown());
    }

    private boolean taken(int slot){return entityData.get(SEATS.get(slot))>=0;}
    public boolean occupiedSeat(int slot){return taken(slot)||slot==0&&flag(RESERVED);}
    boolean freeSeat(int slot){return slot>0&&slot<4&&!taken(slot)&&entering[slot]==null;}
    boolean clearExit(ServerPlayer p){
        int i=seat(p);
        return i>0&&owner!=null&&!owner.travelling()&&landing(p,2.05*side(i),seatZ(i))!=null;
    }
    public int seat(Entity rider){
        for(int i=0;i<4;i++)if(entityData.get(SEATS.get(i))==rider.getId())return i;
        return -1;
    }
    private void board(ServerPlayer p,int slot){
        if(taken(slot)||slot==0&&flag(RESERVED)){
            locked(slot);
            if(slot==0)owner.mischief(p,"driver");
            return;
        }
        // ServerPlayer.startRiding positions the camera immediately. Resolve the
        // seat first, and explicitly enforce the normal rider/vehicle conditions.
        if(p.isPassenger()||p.isSleeping()||p.isShiftKeyDown()||!doorOpen(slot))return;
        float oldYaw=p.getYRot(),oldPitch=p.getXRot();
        boarding=p.getId();
        entityData.set(SEATS.get(slot),boarding);
        try{
            // The rear doors face the backs of the front seats. When boarding,
            // look through the gap between them once, then leave free look alone.
            float glance=slot==3?-26f:slot==2?22f:0f;
            p.setYRot(Mth.wrapDegrees(180f-owner.angle()+glance));
            p.setXRot(slot==0?19f:slot==1?7f:1f);
            // NeoForge still posts canMountEntity. Explicit seat checks let the player
            // move to another door without the generic 60-tick remount lock.
            if(!canAddPassenger(p)||!p.startRiding(this,true)){
                p.setYRot(oldYaw);p.setXRot(oldPitch);
                entityData.set(SEATS.get(slot),-1);
                return;
            }
        }finally{boarding=-1;}
        closeAt[slot]=level().getGameTime()+(owner.emergency()?5:19);
        nextPress[slot]=0;
        if(slot>0)owner.ridePass.seated();
        owner.mischief(p,slot==0?"driver":"seat");
    }
    @Override protected boolean canAddPassenger(Entity rider){
        return part()==CABIN&&rider.getId()==boarding&&seat(rider)>=0&&getPassengers().size()<4;
    }
    @Override protected void positionRider(Entity passenger,Entity.MoveFunction move){
        int i=seat(passenger);
        if(owner==null||i<0||!hasPassenger(passenger))return;
        var local=seatLocal(i);
        float heading=owner.angle();
        Vec3 feet=worldSpace(local);
        boolean moving=level().isClientSide&&owner.travelling();
        if(moving){
            heading=owner.heading(1);
            feet=owner.rendered(1).add(turn(local,heading));
        }
        move.accept(passenger,feet.x,feet.y,feet.z);
        if(passenger instanceof LivingEntity living)living.yBodyRot=Mth.wrapDegrees(180f-heading);
        if(level().isClientSide&&passenger instanceof Player p&&p.isLocalPlayer()){
            // Preserve the player's free look relative to their seat. The camera and
            // model interpolate between the same two seat transforms on every bend.
            if(moving&&cameraRider==p.getId()){
                Vec3 previous=owner.rendered(0).add(turn(local,owner.heading(0)));
                p.xOld=p.xo=previous.x;p.yOld=p.yo=previous.y;p.zOld=p.zo=previous.z;
                float delta=Mth.wrapDegrees(cameraHeading-heading);
                p.setYRot(p.getYRot()+delta);
                p.setYHeadRot(p.getYRot());
            }
            cameraRider=p.getId();cameraHeading=heading;
        }
    }
    @Override protected void removePassenger(Entity rider){
        super.removePassenger(rider);
        if(cameraRider==rider.getId())cameraRider=-1;
        if(!level().isClientSide){
            if(owner!=null)owner.ridePass.forget(rider);
            int i=seat(rider);
            if(i>=0){
                entityData.set(SEATS.get(i),-1);
                if(owner!=null&&!owner.isRemoved()&&!owner.inTransit()&&Journey.doorsAvailable())swing(i,true,38);
            }
        }
    }
    private Vec3 landing(LivingEntity rider,double x,double z){
        var world=level();
        Vec3 raw=owner.local(x,0,z);
        var base=BlockPos.containing(raw);
        if(!world.isLoaded(base))return null;
        for(int rise:new int[]{0,1,-1}){
            BlockPos tile=base.above(rise);
            if(world.getBlockState(tile).is(Blocks.POWDER_SNOW)||
               world.getBlockState(tile.below()).is(Blocks.POWDER_SNOW))continue;
            var floor=DismountHelper.findSafeDismountLocation(rider.getType(),world,tile,true);
            if(floor==null||Math.abs(floor.y-raw.y)>1.14)continue;
            Vec3 v=new Vec3(raw.x,floor.y+.005,raw.z);
            AABB body=rider.getDimensions(Pose.STANDING).makeBoundingBox(v);
            if(!world.getWorldBorder().isWithinBounds(body)||world.containsAnyLiquid(body)||
                !world.noCollision(rider,body)||!world.getBlockCollisions(rider,body.move(0,-.12,0)).iterator().hasNext())continue;
            if(!world.getEntities(rider,body,e->e instanceof LivingEntity&&e.isAlive()||
                e instanceof Gelik g&&g.canBeCollidedWith()).isEmpty())continue;
            if(world.clip(new ClipContext(rider.getEyePosition(),v.add(0,1.42,0),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,rider)).getType()!=HitResult.Type.MISS)continue;
            return v;
        }
        return null;
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider){
        if(owner==null)return super.getDismountLocationForPassenger(rider);
        Vec3 at=carSpace(rider.position());
        int s=at.x<0?-1:1;
        double z=at.z<.1?-.10:.877;
        // Prefer the rider's side and a spot clear of the entire upcoming turn.
        // On the road, check banks one block above/below the track as well.
        Vec3 nearby=null;
        for(int dir:new int[]{s,-s})for(double dz:new double[]{0,.39,-.33,1,-1,1.8,-1.8})
            for(double x:new double[]{2.05,2.38,1.61,2.68}){
                Vec3 dest=landing(rider,x*dir,z+dz);
                if(dest==null)continue;
                AABB body=rider.getDimensions(Pose.STANDING).makeBoundingBox(dest);
                if(Journey.course==null||x>=2.05&&Journey.course.passesClear(owner.spot(),body))return dest;
                if(nearby==null)nearby=dest;
            }
        if(owner.travelling()){
            // A narrow cutting may have no pavement. Use the already swept strip
            // behind the car, never a point in front of a reversing bumper.
            for(double offset:new double[]{0,.67*s,-.67*s}){
                var behind=landing(rider,offset,owner.backing()?-3.12:3.37);
                if(behind!=null)return behind;
            }
        }
        if(nearby!=null)return nearby;
        Vec3 roof=owner.local(s*.39,snow+2.03,z);
        if(level().noCollision(rider,rider.getDimensions(Pose.STANDING).makeBoundingBox(roof)))return roof;
        return super.getDismountLocationForPassenger(rider);
    }

    public int instrument(Player p){
        int i=seat(p);
        if(i<0||owner==null)return 0;
        // Use the same seat and heading as the eye. Mixing a smoothed passenger
        // with the last server transform could turn a click on the windscreen
        // into one on the driver's shoulder when braking or rounding a bend.
        Vec3 a=seatLocal(i).add(0,p.getEyeHeight(),0);
        float heading=level().isClientSide&&owner.travelling()?owner.heading(1):owner.angle();
        Vec3 b=a.add(turn(p.getLookAngle(),-heading).scale(1.7));
        if(i>0&&owner.travelling()&&new AABB(-.72,1.04,-.45,-.20,1.87,-.06).clip(a,b).isPresent())
            return CarInput.TALK;
        if(i==0){
            if(new AABB(-.59,1.10,-.75,-.26,1.42,-.526).clip(a,b).isPresent())return CarInput.HORN;
            if(new AABB(-.80,1.08,-.83,-.59,1.33,-.642).clip(a,b).isPresent())return CarInput.HEAD;
        }
        if(i<2&&new AABB(-.182,.98,-.84,.182,1.31,-.58).clip(a,b).isPresent())return CarInput.RADIO;
        if(new AABB(-.234,1.8,-.25,.234,1.94,.28).clip(a,b).isPresent())return CarInput.CEILING;
        return 0;
    }

    void control(ServerPlayer p,int action){
        if(p.getVehicle()!=this)return;
        if(action==CarInput.LEAVE){disembark(p);return;}
        if(owner==null||owner!=Foma.live||!Market.ready(p)||Page.busy(p))return;
        int slot=seat(p);
        if(slot<0)return;
        long now=level().getGameTime();
        int choice=action-CarInput.BOOK;
        if(choice>=0&&choice<Foma.stopCount()*Foma.stopCount()){
            owner.ridePass.request(p,this,slot,choice/Foma.stopCount(),choice%Foma.stopCount());return;
        }
        if(action==CarInput.RIDE){owner.ridePass.request(p,this,slot);return;}
        if(now<nextPress[slot])return;
        nextPress[slot]=now+4;
        if(action==CarInput.TALK){
            if(instrument(p)==CarInput.TALK)owner.voice.distract(owner,p);
            return;
        }
        if(owner.inTransit()){
            if(!owner.ridingAlong(slot)||action!=CarInput.CEILING&&!(slot==1&&action==CarInput.RADIO))return;
        }else if(!owner.controls(p,slot)||owner.emergency()&&action!=CarInput.CEILING&&action!=CarInput.DOOR)return;
        switch(action){
            case CarInput.DOOR->swing(slot,!doorOpen(slot),140);
            case CarInput.RADIO->{
                if(now<nextStation)return;
                nextStation=now+14;
                int station=(owner.voice.channel()+1)%3;
                owner.voice.stereo(owner,station);
                owner.voice.react(owner,p,"radio");
            }
            case CarInput.HORN->{
                if(slot!=0||now-entityData.get(BEEP)<35)return;
                toot();
                if(owner.voice.channel()==2)owner.voice.stereo(owner,0);
                owner.mischief(p,"honk");
            }
            case CarInput.HEAD,CarInput.CEILING->{
                if(action==CarInput.HEAD&&slot!=0||now<nextLamp)return;
                nextLamp=now+7;
                int bit=action==CarInput.HEAD?LAMPS:DOME;
                if(bit==LAMPS)owner.life.manualLights();
                flag(bit,!flag(bit));
                sound(new Vec3(0,1.28,-.63),SoundEvents.LEVER_CLICK,.23f,1.45f);
            }
        }
    }
}
