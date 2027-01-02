package fw.market;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import org.joml.Vector3f;

/** A single market role. One visible driver and chassis share the market's itinerary. */
public final class Foma extends PathfinderMob {
    static final UUID ID=UUID.fromString("31296141-57e7-48d0-b02d-311bc7e52889");
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frostmarket");
    public static final DeferredHolder<EntityType<?>,EntityType<Foma>> ACTOR=TYPES.register("foma",()->
        EntityType.Builder.<Foma>of(Foma::new,MobCategory.MISC).sized(.65f,1.94f).eyeHeight(1.71f).clientTrackingRange(7)
        .updateInterval(1).fireImmune().noSave().noSummon().build("frostmarket:foma"));
    public static final DeferredHolder<EntityType<?>,EntityType<Gelik>> CAR=TYPES.register("gelik",()->
        EntityType.Builder.<Gelik>of(Gelik::new,MobCategory.MISC).sized(1.94f,2.01f).clientTrackingRange(7)
        .updateInterval(2).fireImmune().noSave().noSummon().build("frostmarket:gelik"));
    public static final DeferredHolder<EntityType<?>,EntityType<WinchRig>> ORE_CART=TYPES.register("ore_cart",()->
        EntityType.Builder.<WinchRig>of(WinchRig::new,MobCategory.MISC).sized(1.02f,1.08f).clientTrackingRange(5)
        .updateInterval(1).fireImmune().noSave().noSummon().build("frostmarket:ore_cart"));
    public static final DeferredHolder<EntityType<?>,EntityType<WinchRig>> HANDLE=TYPES.register("lift_handle",()->
        EntityType.Builder.<WinchRig>of(WinchRig::new,MobCategory.MISC).sized(.57f,.76f).clientTrackingRange(5)
        .updateInterval(4).fireImmune().noSave().noSummon().build("frostmarket:lift_handle"));
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,"frostmarket");
    static final DeferredHolder<SoundEvent,SoundEvent> HORN=SOUNDS.register("drive.horn",id->SoundEvent.createVariableRangeEvent(id));
    static void register(IEventBus bus){
        SOUNDS.register(bus);
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e)->e.put(ACTOR.get(),Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH,40).add(Attributes.ARMOR,5).add(Attributes.KNOCKBACK_RESISTANCE,.85)
            .add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.ATTACK_DAMAGE,4).build()));
        Shops.attach("foma",ResourceLocation.fromNamespaceAndPath("frostmarket","foma"),ID,
            "Фома","Багажник","Ну, чего хотел?","Забирай, пока есть.","Договорились.");
    }

    private static <T> EntityDataAccessor<T> key(EntityDataSerializer<T> codec){return SynchedEntityData.defineId(Foma.class,codec);}
    private static final EntityDataAccessor<BlockPos> ANCHOR=key(EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> TURN=key(EntityDataSerializers.INT),
        SPOT=key(EntityDataSerializers.INT),ACTION=key(EntityDataSerializers.INT),DURATION=key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BEGAN=key(EntityDataSerializers.LONG),START=key(EntityDataSerializers.LONG),SPEAK=key(EntityDataSerializers.LONG);
    private static final EntityDataAccessor<String> CUE=key(EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> OPENING=key(EntityDataSerializers.BOOLEAN),REVEAL=key(EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> CENTRE=key(EntityDataSerializers.VECTOR3),MOTION=key(EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> HEADING=key(EntityDataSerializers.FLOAT),PITCH=key(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GRADE=key(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DRIVE=key(EntityDataSerializers.INT),LEAVES=key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ITINERARY=key(EntityDataSerializers.INT),TICKETS=key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRIP=key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LISTENER=key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DESTINATION=key(EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> REMAINING=key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SOLD=key(EntityDataSerializers.LONG);
    private static final List<EntityDataAccessor<ItemStack>> GOODS=List.of(key(EntityDataSerializers.ITEM_STACK),
        key(EntityDataSerializers.ITEM_STACK),key(EntityDataSerializers.ITEM_STACK),key(EntityDataSerializers.ITEM_STACK),
        key(EntityDataSerializers.ITEM_STACK),key(EntityDataSerializers.ITEM_STACK),key(EntityDataSerializers.ITEM_STACK));
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);
        b.define(ROLL,0f);
        b.define(CENTRE,new Vector3f()).define(MOTION,new Vector3f()).define(HEADING,0f).define(PITCH,0f)
            .define(GRADE,Float.NaN).define(DRIVE,0).define(LEAVES,0).define(SOLD,-100L).define(TRIP,0).define(ITINERARY,0).define(TICKETS,0)
            .define(DESTINATION,"").define(REMAINING,0).define(LISTENER,-1);
        b.define(BEGAN,0L).define(LOOK,0f).define(ANCHOR,BlockPos.ZERO).define(TURN,0).define(SPOT,0).define(ACTION,0).define(DURATION,0)
            .define(START,-200L).define(SPEAK,-200L).define(CUE,"").define(OPENING,false).define(REVEAL,false);
        for(var g:GOODS)b.define(g,ItemStack.EMPTY);
    }
    private static final EntityDataAccessor<Float> LOOK=key(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ROLL=key(EntityDataSerializers.FLOAT);
    static Foma live;
    final Trunk trunk=new Trunk(this);
    final Voice voice=new Voice();
    final List<Gelik> frames=new ArrayList<>(2);
    Parking.Site site;
    final Routine routine=new Routine(this);
    final RidePass ridePass=new RidePass(this);
    final Dispute dispute=new Dispute(this);
    final Footwork feet=new Footwork(this);
    final Guard guard=new Guard(this);
    final Life life=new Life(this);
    final Manoeuvre parking=new Manoeuvre(this);
    private long stockShift;
    boolean pendingMove;
    private double aim,lastAim,handset,prevHandset,draw,prevDraw;
    private int curbTicks;
    private Vec3 previousCentre,drawCentre;
    private final RideMotion motion=new RideMotion();
    private float oldHeading,drawHeading,oldSteer,steer,oldSpeed,driveSpeed;
    private double oldRise,rise,oldPitch,bodyPitch,oldBank,bank;
    private final double[] ground=new double[4],oldGround=new double[4],travel=new double[4],oldTravel=new double[4];
    private double elevation,oldElevation;
    private Foma(EntityType<? extends Foma> type,Level level){
        super(type,level);setPersistenceRequired();setCanPickUpLoot(false);
    }
    static Foma spawn(ServerLevel w,Parking.Site site,long shift){
        return spawn(w,site,shift,null);
    }
    static Foma spawn(ServerLevel w,Parking.Site site,long shift,Course.Point road){
        if(live!=null||w.getEntity(ID)!=null)return null;
        Foma f=new Foma(ACTOR.get(),w);
        f.setUUID(ID);f.site=site;f.stockShift=shift;
        f.entityData.set(ANCHOR,site.pos());f.entityData.set(TURN,site.turn());
        f.entityData.set(SPOT,Parking.sites.indexOf(site));
        f.entityData.set(OPENING,f.spot()%3==2);
        f.routine.place(f.opening());
        if(road!=null){f.shutTrunk();f.ride(road,0,0,0,0);}
        live=f;
        if(!w.addFreshEntity(f)){live=null;return null;}
        // A replacement renderer must still be the one registered merchant.
        // Refuse a remapped UUID rather than opening a phantom, empty counter.
        if(!ID.equals(f.getUUID())||ShopRole.identify(f)==null){live=null;f.discard();return null;}
        f.trunk.display();
        if(!Gelik.spawn(f,w)){stop();return null;}
        if(road!=null){Gelik.reserveDriver(f,true);Gelik.cabin(f).headlights(true);}
        f.dispute.arrival();
        return f;
    }
    static void stop(){
        if(live==null)return;
        var old=live;live=null;
        old.trunk.close();Gelik.stop(old);old.discard();
    }
    @Override public boolean shouldDropExperience(){return false;}
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean isPushable(){return false;}
    // Parked standing merchant body only; the Gelik's own collision shapes
    // govern the cabin, doors and travel. Synced pose/drive state on both sides.
    @Override public boolean canBeCollidedWith(){
        return isAlive()&&!isRemoved()&&!isPassenger()&&!travelling()&&
            getPose()==Pose.STANDING&&action()!=Act.SIT;
    }
    @Override protected boolean canRide(Entity e){return false;}
    @Override public boolean canBeLeashed(){return false;}
    @Override public boolean removeWhenFarAway(double dist){return false;}
    @Override public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||live!=this||dispute.down||amount<=0||!Float.isFinite(amount))return false;
        if(travelling()||Dispute.closed()||action()==Act.SIT&&Journey.leaving())return false;
        if(!(source.getEntity() instanceof LivingEntity attacker)||attacker==this||
           attacker instanceof ServerPlayer p&&!Market.active(p))return false;
        if(!super.hurt(source,amount))return false;
        dispute.hit(attacker);
        // A hit can arrive between two threat scans, before Guard marks the fight active.
        if(attacker instanceof Mob&&trunk.busy())trunk.close();
        return true;
    }
    // Never enter vanilla death / loot / advancement handling, even for an oversized hit.
    @Override public void die(DamageSource source){
        setHealth(1);
        if(live==this)dispute.defeat();
    }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose){
        if(pose==Pose.SITTING)return EntityDimensions.scalable(.61f,1.21f).withEyeHeight(.99f);
        if(pose==Pose.DYING)return EntityDimensions.scalable(.88f,1.22f).withEyeHeight(1f);
        return super.getDefaultDimensions(pose);
    }
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<112*112;}
    boolean intact(){return !isRemoved()&&Gelik.intact(this);}
    public long shift(){return stockShift;}
    public int spot(){return entityData.get(SPOT);}
    public float angle(){return travelling()?entityData.get(HEADING):entityData.get(TURN)*90f;}
    public boolean reveal(){return entityData.get(REVEAL);}
    // Optional directed takes are client-local. Their ID and articulation are
    // never written into entity data visible to other players.
    private String aside="";
    private int asideDuration;
    private long asideAt;
    boolean privateCueActive(){return !aside.isEmpty()&&level().getGameTime()-asideAt<asideDuration;}
    void privateCue(String key,int duration){
        if(level().isClientSide){aside=key;asideAt=level().getGameTime();asideDuration=duration;}
    }
    public String cue(){return privateCueActive()?aside:entityData.get(CUE);}
    public String line(){return VoiceClip.base(cue());}
    public int addressee(){return entityData.get(LISTENER);}
    void address(ServerPlayer p){entityData.set(LISTENER,p==null?-1:p.getId());}
    public int duration(){return privateCueActive()?asideDuration:entityData.get(DURATION);}
    public double speech(float partial){return level().getGameTime()-(privateCueActive()?asideAt:entityData.get(SPEAK))+partial;}
    public Vec3 local(double x,double y,double z){
        if(travelling()){
            var p=entityData.get(CENTRE);
            return new Vec3(x,y,z).yRot(angle()*Mth.DEG_TO_RAD).add(p.x,p.y,p.z);
        }
        var a=entityData.get(ANCHOR);
        return new Vec3(x,y,z+roll()).yRot(angle()*Mth.DEG_TO_RAD).add(a.getX()+.5,a.getY(),a.getZ()+.5);
    }
    public float roll(){return entityData.get(ROLL);}
    public boolean travelling(){return (entityData.get(DRIVE)&1)!=0;}
    void lookAside(ServerPlayer p){
        var d=relative(p.position());
        entityData.set(LOOK,(float)Math.clamp(Mth.wrapDegrees(Math.toDegrees(Math.atan2(d.x,d.z))-180),-58,58));
    }
    public boolean roadside(){return travelling()&&(entityData.get(TRIP)&32)!=0;}
    public double curbAge(float partial){return curbTicks==0?0:curbTicks-1+partial;}
    public boolean inTransit(){return travelling()&&!roadside();}
    public boolean rideOffered(){return (entityData.get(TRIP)&16)!=0;}
    public boolean emergency(){return (entityData.get(TRIP)&64)!=0;}
    public boolean departing(){return (entityData.get(TRIP)&128)!=0;}
    public boolean waitingForTrade(){return (entityData.get(TRIP)&512)!=0;}
    public boolean waitingOnRoad(){return travelling()&&(entityData.get(TRIP)&1024)!=0;}
    public boolean waitingForTerrain(){return waitingOnRoad()&&(entityData.get(TRIP)&8192)!=0;}
    public boolean returnedToStop(){return (entityData.get(TRIP)&4096)!=0;}
    public boolean changingSeats(){return (entityData.get(TRIP)&2048)!=0;}
    public boolean whiteout(){return (entityData.get(TRIP)&256)!=0;}
    // Only public stop indices reach the cabin. No world positions, player IDs
    // or contents of the dispatch queue are sent to riders.
    void itinerary(int from,int next,boolean fixed,boolean queue){
        entityData.set(ITINERARY,(from+1)|((next+1)<<3)|(fixed?64:0)|(queue?128:0));
    }
    public int fromStop(){return (entityData.get(ITINERARY)&7)-1;}
    public int nextStop(){return (entityData.get(ITINERARY)>>3&7)-1;}
    public boolean fixedDirection(){return (entityData.get(ITINERARY)&64)!=0;}
    public boolean answeringCall(){return (entityData.get(ITINERARY)&128)!=0;}
    public static String stopName(int stop){
        return stop<0||stop>RoadLine.LAST?"":RoadLine.NAMES.get(stop);
    }
    public static int stopCount(){return RoadLine.NAMES.size();}
    void ticket(int slot,int stop){
        int shift=(slot-1)*3;
        entityData.set(TICKETS,(entityData.get(TICKETS)&~(7<<shift))|((stop+1)<<shift));
    }
    public int rideTo(int slot){
        return slot<1||slot>3?-1:(entityData.get(TICKETS)>>((slot-1)*3)&7)-1;
    }
    public boolean canChoose(int stop){
        int from=fromStop();
        return from>=0&&stop>=0&&stop<=RoadLine.LAST&&stop!=from&&
            (!fixedDirection()||Integer.signum(stop-from)==nextStop()-from);
    }
    void destination(String name,int metres){
        entityData.set(DESTINATION,name);entityData.set(REMAINING,metres);
    }
    public String destination(){return entityData.get(DESTINATION);}
    public int metres(){return entityData.get(REMAINING);}
    public boolean ridingAlong(int slot){return slot>=1&&slot<=3&&(entityData.get(TRIP)&(1<<slot))!=0;}
    void rideState(int slot,boolean on){
        int state=entityData.get(TRIP);
        entityData.set(TRIP,on?state|1<<slot:state&~(1<<slot));
    }
    void openRoadside(ServerPlayer p){
        if(roadside()&&!p.isPassenger()&&distanceToSqr(p)<=25&&p.hasLineOfSight(this))open(p,false);
    }
    void announce(int seconds){entityData.set(LEAVES,seconds);}
    public int leavesIn(){return entityData.get(LEAVES);}
    public boolean brakes(){return (entityData.get(DRIVE)&2)!=0;}
    public boolean backing(){return (entityData.get(DRIVE)&4)!=0;}
    public boolean hazards(){return (entityData.get(DRIVE)&8)!=0||emergency()&&departing();}
    public boolean engine(){return travelling()||action()==Act.SIT||action()==Act.EXIT||roll()!=0;}
    public float speed(){return travelling()?entityData.get(MOTION).y:0;}
    public float driveSpeed(float partial){return Mth.lerp(partial,oldSpeed,driveSpeed);}
    public double wheel(int i,float partial){return Mth.lerp(partial,oldTravel[i],travel[i]);}
    public double wheel(float partial){return .5*(wheel(2,partial)+wheel(3,partial));}
    public double contact(int i,float partial){return Mth.lerp(partial,oldGround[i]-oldRise,ground[i]-rise);}
    public double bodyPitch(float partial){return Mth.lerp(partial,oldPitch,bodyPitch);}
    public double bank(float partial){return Mth.lerp(partial,oldBank,bank);}
    public double steering(float partial){return Mth.lerp(partial,oldSteer,steer);}
    public float heading(float partial){return drawCentre==null?angle():Mth.rotLerp(partial,oldHeading,drawHeading);}
    public Vec3 rendered(float partial){
        if(previousCentre==null)return local(0,0,0);
        return previousCentre.lerp(drawCentre,partial).add(0,Mth.lerp(partial,oldRise,rise),0);
    }
    public double lid(float partial){
        if(!product(2).isEmpty())return 0;
        return ease(7,22,level().getGameTime()+partial-entityData.get(SOLD));
    }
    void sight(double degrees){entityData.set(PITCH,(float)Math.clamp(degrees,-38,38));}
    public double elevation(float partial){return Mth.lerp(partial,oldElevation,elevation);}
    void ride(Course.Point at,double distance,double speed,double angle,int flags){
        entityData.set(CENTRE,new Vector3f((float)at.x(),(float)at.y(),(float)at.z()));
        entityData.set(HEADING,(float)at.yaw());
        entityData.set(GRADE,(float)at.grade());
        entityData.set(DRIVE,flags|1);
        entityData.set(MOTION,new Vector3f((float)distance,(float)speed,(float)angle));
        act(Act.SIT);noPhysics=true;setNoGravity(true);setPose(Pose.SITTING);
        setPos(local(-.401,.63,-.25));setDeltaMovement(Vec3.ZERO);
        float yaw=180-angle();setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
        double gaze=Math.clamp(angle*.5,-25,25);
        if(backing()){
            // Alternate between the shoulder and the nearest mirror when backing out.
            gaze=level().getGameTime()%82<53?-53:25;
        }else if(ridingAlong(1)&&speed>.12&&Math.abs(angle)<4){
            long t=Math.floorMod(level().getGameTime()+getId(),317);
            if(t<18)gaze-=24*ease(0,5,t)*ease(0,6,18-t);
        }
        entityData.set(LOOK,(float)gaze);
        Gelik.follow(this);
    }
    void dock(Parking.Site target){
        site=target;
        entityData.set(ANCHOR,target.pos());entityData.set(TURN,target.turn());
        entityData.set(SPOT,Parking.sites.indexOf(target));entityData.set(DRIVE,0);
        entityData.set(ROLL,0f);entityData.set(LOOK,0f);
        routine.finishTrip();
        Gelik.follow(this);
    }
    void shutTrunk(){
        entityData.set(OPENING,false);entityData.set(START,-200L);
    }
    void roll(float distance){
        entityData.set(ROLL,distance);
        setPos(local(-.401,.63,-.25));setDeltaMovement(Vec3.ZERO);
        Gelik.follow(this);
    }
    public Vec3 relative(Vec3 world){return world.subtract(local(0,0,0)).yRot(-angle()*Mth.DEG_TO_RAD);}
    public ItemStack product(int slot){return entityData.get(GOODS.get(slot));}
    void cargo(ItemStack[] goods){
        if(!product(2).isEmpty()&&goods[2].isEmpty())entityData.set(SOLD,level().getGameTime());
        for(int i=0;i<GOODS.size();i++)if(!ItemStack.matches(product(i),goods[i]))entityData.set(GOODS.get(i),goods[i]);
    }
    void restock(long shift){
        stockShift=shift;pendingMove=true;
        trunk.display();
        trunk.close();
    }
    static void interact(ServerPlayer p,Entity target,Vec3 hit){
        Foma f=live;
        if(f==null||Page.busy(p)||!Market.near(p,target))return;
        if(f.roadside()){f.openRoadside(p);return;}
        if(f.travelling()||f.parking.busy())return;
        if(target==f){if(!Journey.leaving())f.open(p,false);}
        else if(f.intact())Gelik.interact(f,p,target,hit);
    }
    public int attitude(ServerPlayer p){return Math.max(-3,dispute.attitude(p)+life.patience(p));}
    public boolean canBoard(ServerPlayer p){
        return Journey.doorsAvailable()&&cabinAccess(p);
    }
    private boolean cabinAccess(ServerPlayer p){
        return !inTransit()&&!parking.busy()&&!dispute.down&&(!Dispute.closed()||Journey.leaving())&&
            dispute.allow(p)&&!Life.restricted(p);
    }
    boolean controls(ServerPlayer p,int slot){
        if(slot==0)return canBoard(p,slot);
        // Existing occupants keep their controls while picking a destination,
        // even after the last new door request. Sealing still ends that window.
        return (!Journey.enabled()||Journey.accepting())&&cabinAccess(p);
    }
    boolean canBoard(ServerPlayer p,int slot){
        return (slot!=0||!travelling()&&!guard.unsafe()&&!Journey.leaving())&&canBoard(p);
    }
    public void mischief(ServerPlayer p,String event){
        routine.notice(p);voice.react(this,p,event);
        life.record(p,event);
        if(event.equals("driver")||event.equals("honk"))routine.scold();
    }
    public void requestTrunk(ServerPlayer p){
        if(available(p)){
            routine.guest(p);
        }else dispute.allow(p);
    }
    boolean available(ServerPlayer p){
        return live==this&&ID.equals(getUUID())&&Shops.handles(this,true)&&intact()
            &&Journey.trading()&&(!travelling()||roadside())&&!parking.busy()
            &&!dispute.down&&!Dispute.closed()&&!dispute.banned(p)&&!guard.unsafe()
            &&Market.ready(p)&&!p.isPassenger()&&!p.isSleeping()&&nearby(p)
            &&level().dimension()==Level.OVERWORLD&&Shops.active()==stockShift;
    }
    boolean nearby(ServerPlayer p){
        return Market.near(p,this)||frames.stream().anyMatch(frame->Market.near(p,frame));
    }
    void open(ServerPlayer p,boolean rear){
        if(!dispute.allow(p)||!available(p)||Page.busy(p))return;
        routine.guest(p);trunk.open(p,rear);
    }
    public void emote(String id,int ticks){
        entityData.set(CUE,id);entityData.set(SPEAK,level().getGameTime());entityData.set(DURATION,ticks);
    }
    public boolean phone(){return speech(0)<duration()&&VoiceClip.phone(cue());}
    public boolean atDriver(){var p=relative(position());return p.z<.7&&p.x<0;}
    public boolean idlePhone(){return action()==Act.CALL;}
    public boolean opening(){return entityData.get(OPENING);}
    void latch(boolean open){
        if(open==opening())return;
        entityData.set(OPENING,open);entityData.set(START,level().getGameTime());
        if(open)voice.cue(this,"latch",4);
    }
    public static double ease(double a,double b,double t){
        double k=Math.clamp((t-a)/(b-a),0,1);return k*k*(3-2*k);
    }
    public double door(){return door(0);}
    public double door(float partial){
        double k=ease(0,29,level().getGameTime()-entityData.get(START)+partial);
        return opening()?k:1-k;
    }
    public enum Act { WAIT, STEP, CALL, CUFF, SHADES, LATCH, CHECK, ENTER, SIT, EXIT, WARN, STRIKE, AIM, FIRE, RELOAD, DOWN, DRAW, HOLSTER, LOW, SHOVE, LEAN, SCAN, BRACE, JAB, EAT, DRINK, CLEAN, WAVE }
    private static final Act[] ACTS=Act.values();
    public Act action(){return ACTS[entityData.get(ACTION)];}
    void act(Act a){
        if(action()==a)return;
        entityData.set(ACTION,a.ordinal());entityData.set(BEGAN,level().getGameTime());
    }
    public double age(float partial){return level().getGameTime()-entityData.get(BEGAN)+partial;}
    public double aim(float partial){return lastAim+Mth.wrapDegrees(aim-lastAim)*partial;}
    public double handset(float partial){return ease(0,1,Mth.lerp(partial,prevHandset,handset));}
    public double weapon(float partial){return ease(0,1,Mth.lerp(partial,prevDraw,draw));}
    void face(double yaw,double look){
        float turn=Mth.approachDegrees(getYRot(),(float)(-yaw-angle()),14);
        setYRot(turn);setYBodyRot(turn);setYHeadRot(turn);
        float gaze=(float)Mth.wrapDegrees(look+turn+angle());
        entityData.set(LOOK,Math.round(Math.clamp(gaze,-64,64)*2)*.5f);
    }
    void direct(ServerLevel world,int delay){
        if(dispute.down){dispute.recover();return;}
        if(Dispute.closed()){dispute.rest();return;}
        if(parking.tick())return;
        var here=world.players().stream().filter(p->Market.active(p)&&p.distanceToSqr(local(0,0,0))<400).toList();
        life.tick(world,here);
        if(guard.tick(world,here))return;
        voice.tick(this,here);
        routine.tick(here,delay);
        if(getHealth()<getMaxHealth()&&Ledger.now()%40==0&&Ledger.now()>dispute.lastHit+140)heal(1);
    }
    private void sampleRide(){
        if(!travelling()){motion.clear();return;}
        var p=entityData.get(CENTRE);
        var drive=entityData.get(MOTION);
        motion.sample(new RideMotion.Pose(p.x,p.y,p.z,angle(),drive.y,drive.z,entityData.get(GRADE)));
    }
    @Override public void onSyncedDataUpdated(List<SynchedEntityData.DataValue<?>> values){
        super.onSyncedDataUpdated(values);
        if(level().isClientSide)sampleRide();
        Gelik.syncBody(this);
    }

    // Render the driver, suspension, seat camera and all four wheels on the
    // same clock. Authoritative ray tests and collisions use local()/angle().
    private void ridePose(){
        sampleRide();
        Gelik car=Gelik.cabin(this);
        boolean seated=false;
        if(car!=null&&travelling())for(var e:car.getPassengers())
            if(e instanceof net.minecraft.world.entity.player.Player p&&p.isLocalPlayer()){seated=true;break;}
        var pose=motion.step(seated);
        Vec3 centre=pose==null?local(0,0,0):new Vec3(pose.x(),pose.y(),pose.z());
        float heading=pose==null?angle():pose.heading(),lock=pose==null?0:pose.wheel();
        float speed=pose==null?0:pose.speed();
        boolean reset=drawCentre==null||centre.distanceToSqr(drawCentre)>3||
            Math.abs(Mth.wrapDegrees(heading-drawHeading))>32;
        if(reset){
            previousCentre=drawCentre=centre;drawHeading=oldHeading=heading;
            oldSteer=steer=lock;oldSpeed=driveSpeed=speed;
        }else{
            previousCentre=drawCentre;oldHeading=drawHeading;oldSpeed=driveSpeed;
            oldSteer=steer;steer+=(lock-steer)*.39f;
            driveSpeed+=(speed-driveSpeed)*.38f;
            drawCentre=centre;drawHeading=heading;
        }
        double rear=drawCentre.subtract(previousCentre)
            .yRot(-Mth.rotLerp(.5f,oldHeading,drawHeading)*Mth.DEG_TO_RAD).z;
        double turn=Math.toRadians(Mth.wrapDegrees(drawHeading-oldHeading));
        boolean rolling=travelling()||roll()!=0;
        double floor=snowAt(drawCentre);
        boolean trail=onTrail();
        double grade=trail&&pose!=null?pose.grade():0;
        for(int i=0;i<4;i++){
            double x=(i%2==0?-.817:.817),z=i<2?-1.416:1.416;
            oldTravel[i]=travel[i];
            // Inside and outside wheels cover different distances on a bend.
            double along=rear-x*turn;
            travel[i]+=Math.copySign(Math.hypot(along,z*turn),along);
            var wheel=drawCentre.add(new Vec3(x,0,z).yRot(drawHeading*Mth.DEG_TO_RAD));
            double road=trail?tyre(wheel,-z*grade):rolling?snowAt(wheel):floor;
            oldGround[i]=ground[i];
            ground[i]+=(road-ground[i])*.53;
            if(reset)oldGround[i]=ground[i]=road;
        }
        oldRise=rise;oldPitch=bodyPitch;oldBank=bank;
        double mean=(ground[0]+ground[1]+ground[2]+ground[3])*.25;
        double slope=(ground[0]+ground[1]-ground[2]-ground[3])*.5/2.832;
        double cross=(ground[1]+ground[3]-ground[0]-ground[2])*.5/1.634;
        // Spring response to ground height, weight transfer under braking and
        // outward lean in corners. No repeating bounce while stationary.
        double transfer=(driveSpeed-oldSpeed)*(backing()?-57:57);
        double pitch=trail?Math.clamp(Math.toDegrees(Math.atan(.61*grade+.39*slope))+transfer,-11.8,11.8):
            Math.clamp(Math.toDegrees(slope)*.58+transfer,-1.6,1.6);
        double lean=Math.clamp(Math.toDegrees(cross)*.4-120*turn*driveSpeed,-1.7,1.7);
        rise+=(mean-rise)*(trail?.45:.36);
        bodyPitch+=(pitch-bodyPitch)*(trail?.38:.25);
        bank+=(lean-bank)*.24;
        if(reset){oldRise=rise=mean;oldBank=bank=lean;oldPitch=bodyPitch=pitch;}
    }
    public boolean onTrail(){return travelling()&&Float.isFinite(entityData.get(GRADE));}
    private double tyre(Vec3 wheel,double relative){
        // Bilinear contact on the four closest cells. Suspension follows the
        // surveyed grade even while the next client chunk is arriving.
        double guess=wheel.y+relative;
        int x=Mth.floor(wheel.x-.5),z=Mth.floor(wheel.z-.5),y=Mth.floor(guess+.47);
        double fx=wheel.x-x-.5,fz=wheel.z-z-.5,total=0;
        var pos=new BlockPos.MutableBlockPos();
        for(int i=0;i<2;i++)for(int k=0;k<2;k++){
            double weight=(i==0?1-fx:fx)*(k==0?1-fz:fz);
            double hit=guess;
            pos.set(x+i,y,z+k);
            if(level().hasChunkAt(pos)){
                double snow=0;
                for(int j=0;j<2;j++){
                    pos.set(x+i,y-j,z+k);
                    var block=level().getBlockState(pos);
                    if(block.is(net.minecraft.world.level.block.Blocks.SNOW))snow=.105;
                    var solid=block.getCollisionShape(level(),pos);
                    if(solid.isEmpty())continue;
                    double surface=y-j+solid.max(net.minecraft.core.Direction.Axis.Y);
                    if(Math.abs(surface-guess)<=.54)hit=surface+snow;
                    break;
                }
            }
            total+=weight*(hit-wheel.y);
        }
        return total;
    }
    void align(Parking.Site target){
        if(!site.equals(target))throw new IllegalStateException("Mismatched shared stop");
        entityData.set(SPOT,Parking.sites.indexOf(target));
    }
    private double snowAt(Vec3 p){
        return level().getBlockState(BlockPos.containing(p)).is(net.minecraft.world.level.block.Blocks.SNOW)?.122:0;
    }
    @Override public void tick(){
        if(!level().isClientSide&&live!=this){discard();return;}
        super.tick();
        if(!level().isClientSide)return;
        ridePose();
        curbTicks=roadside()?Math.min(50,curbTicks+1):0;
        oldElevation=elevation;
        elevation+=Math.clamp((action()==Act.AIM||action()==Act.FIRE?entityData.get(PITCH):0)-elevation,-7,7);
        lastAim=aim;aim+=Math.clamp(entityData.get(LOOK)-aim,-10,10);
        prevHandset=handset;prevDraw=draw;
        draw=switch(action()){
            case DRAW->Math.clamp(age(0)/12,0,1);
            case HOLSTER->1-Math.clamp(age(0)/12,0,1);
            case LOW,SHOVE,AIM,FIRE,RELOAD->1;
            default->0;
        };
        boolean armed=draw>0||action()==Act.DRAW;
        handset=Math.clamp(handset+(!armed&&(idlePhone()||phone())?.16:-.16),0,1);
        if(engine()&&tickCount%(travelling()?5:10)==0){
            Vec3 p=rendered(1).add(new Vec3(.59,.29,2.34).yRot(heading(1)*Mth.DEG_TO_RAD));
            level().addParticle(ParticleTypes.POOF,p.x,p.y,p.z,0,.012,0);
        }
    }
}
