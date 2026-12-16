package groundwork;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.*;

public final class SableTailor extends SeatedCharacter {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
 public static final DeferredHolder<EntityType<?>,EntityType<SableTailor>> TYPE=TYPES.register("sable_tailor",
   ()->EntityType.Builder.<SableTailor>of(SableTailor::new,MobCategory.MISC).sized(1.05f,1.9f)
      .clientTrackingRange(10).updateInterval(2).build("luckygroundwork:sable_tailor"));
 private static final EntityDataAccessor<Integer> SCENE=SynchedEntityData.defineId(SableTailor.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Float> SEATED_LOOK=SynchedEntityData.defineId(SableTailor.class,EntityDataSerializers.FLOAT);
 private static final int SEATED=0,WALK=1,SHELF=2,BUY=3,ALTER=4,STITCH=5,TALK=6,
   SEATED_TALK=7,SEATED_BUY=8,SEATED_ALTER=9,SEATED_STITCH=10;
 static final double BENCH_X=1702.5,SHELF_X=1706.0,AISLE_Z=-1547.5;
 private static final double STEP=.060, RAMP=7;
 private double routeX=Double.NaN,routeZ=Double.NaN,routeLength,routeProgress;
 private int routeTick,routeDuration;
 private int netSteps;
 private double netX,netY,netZ;
 private float netYaw,netPitch,lookPrev,lookNow,lookBlendPrev,lookBlendNow;
 private long nextPatrol,stayAtShelfUntil,holdUntil,showUntil;
 private boolean atShelf,patrol;
 private ServerPlayer audience;
 public static void register(IEventBus bus){TYPES.register(bus);}
 public SableTailor(EntityType<? extends SableTailor> type,Level world){super(type,world);}
 @Override protected String animationId(){return "sable_tailor";}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(SCENE,SEATED);b.define(SEATED_LOOK,0f);}
 public int scene(){return entityData.get(SCENE);}
 public boolean presenting(){int s=scene();return s==BUY||s==ALTER||s==SEATED_BUY||s==SEATED_ALTER;}
 public float seatedLook(){return entityData.get(SEATED_LOOK);}
 public float renderSeatedLook(float partial){return Mth.lerp(partial,lookPrev,lookNow);}
 public float renderLookBlend(float partial){return Mth.lerp(partial,lookBlendPrev,lookBlendNow);}
 private boolean atSeat(){return Math.abs(getX()-BENCH_X)<.065&&Math.abs(getZ()-AISLE_Z)<.025;}
 private void seatedLook(float target){
  float current=seatedLook(),next=Mth.approach(current,target,8f);
  if(current!=next)entityData.set(SEATED_LOOK,next);
 }
 private int sittingScene(int standing){
  if(!atSeat())return standing;
  return switch(standing){
   case TALK -> SEATED_TALK;
   case BUY -> SEATED_BUY;
   case ALTER -> SEATED_ALTER;
   case STITCH -> SEATED_STITCH;
   default -> standing;
  };
 }
 private void scene(int s){if(scene()!=s)entityData.set(SCENE,s);}
 private boolean close(ServerPlayer p){return p!=null&&p.isAlive()&&p.level()==level()&&distanceToSqr(p)<=36&&p.hasLineOfSight(this);}
 private void face(float target){float delta=Mth.wrapDegrees(target-getYRot());float y=getYRot()+(Math.abs(delta)<.25f?delta:Mth.clamp(delta*.30f,-14f,14f));setYRot(y);setYHeadRot(y);}
 private void face(ServerPlayer p){
  double dx=p.getX()-getX(),dz=p.getZ()-getZ();
  if(Math.abs(dx)+Math.abs(dz)<.01)return;
  float target=(float)(Mth.atan2(dz,dx)*180.0/Math.PI)-90;
  if(atSeat()){
   // Keep the entire seated base aligned with the stool and desk: only the head looks toward the guest.
   face(180);
   float limit=scene()==SEATED_TALK?95f:55f;
   float relative=Mth.wrapDegrees(target-180);
   // A listener directly behind should not flick the head between shoulders every tick.
   if(Math.abs(relative)>150f&&Math.abs(seatedLook())>20f)relative=Math.copySign(Math.abs(relative),seatedLook());
   seatedLook(Mth.clamp(relative,-limit,limit));
  }else{
   seatedLook(0);
   face(target);
  }
 }
 public void converse(ServerPlayer p){
  if(level().isClientSide()||!close(p))return;
  audience=p;holdUntil=level().getGameTime()+300;
  if(level().getGameTime()>=showUntil)scene(sittingScene(TALK));
  face(p);
 }
 public void present(ServerPlayer p, boolean upgrade){show(p,upgrade?ALTER:BUY,48);}
 public void stitch(ServerPlayer p){show(p,STITCH,44);}
 private void show(ServerPlayer p,int phase,int duration){
  if(level().isClientSide()||!close(p))return;
  audience=p;showUntil=level().getGameTime()+duration;holdUntil=showUntil;
  scene(sittingScene(phase));face(p);
 }
 @Override public void tick(){
  super.tick();
  if(level().isClientSide()){
   interpolateClient();
   return;
  }
  if(!SableWorkshop.ID.equals(getUUID())||Integrated.freezes(level()))return;
  long now=level().getGameTime();
  if(nextPatrol==0)nextPatrol=now+120;
  if(now<holdUntil&&close(audience)){
   routeX=Double.NaN;
   face(audience);
   if(now>=showUntil)scene(sittingScene(TALK));
   return;
  }
  audience=null;seatedLook(0);
  if(patrol){
   if(walk(SHELF_X,AISLE_Z)){atShelf=true;patrol=false;stayAtShelfUntil=now+52;}
   return;
  }
  if(atShelf&&now<stayAtShelfUntil){scene(SHELF);face(180);return;}
  if(atShelf){atShelf=false;nextPatrol=now+240;}
  if(!walk(BENCH_X,AISLE_Z))return;
  scene(SEATED);face(180);
  if(now>=nextPatrol)patrol=true;
 }
 // Entity has no living-mob position interpolator; unwrap tracker angles and ease each network update.
 @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
  if(!level().isClientSide()||distanceToSqr(x,y,z)>16){
   netSteps=0;super.lerpTo(x,y,z,yaw,pitch,steps);return;
  }
  netX=x;netY=y;netZ=z;netYaw=yaw;netPitch=pitch;netSteps=2;
 }
 private void interpolateClient(){
  lookPrev=lookNow;lookNow=Mth.lerp(.55f,lookNow,seatedLook());
  lookBlendPrev=lookBlendNow;
  lookBlendNow=Mth.approach(lookBlendNow,scene()>=SEATED_TALK?1f:0f,.20f);
  if(netSteps<=0)return;
  float fraction=1f/netSteps--;
  setPos(Mth.lerp(fraction,getX(),netX),Mth.lerp(fraction,getY(),netY),Mth.lerp(fraction,getZ(),netZ));
  setYRot(Mth.rotLerp(fraction,getYRot(),netYaw));setXRot(Mth.lerp(fraction,getXRot(),netPitch));
 }
 // Integral of a trapezoidal speed curve: same travel time as the old fixed rate, soft start and stop.
 private static double distanceWeight(double tick,double duration,double ramp){
  if(tick<ramp)return tick*tick/(2*ramp);
  if(tick<=duration-ramp)return tick-ramp*.5;
  double remain=duration-tick;
  return duration-ramp-remain*remain/(2*ramp);
 }
 private boolean walk(double x,double z){
  double dx=x-getX(),dz=z-getZ(),len=Math.sqrt(dx*dx+dz*dz);
  if(len<.0005){routeX=Double.NaN;return true;}
  if(x!=routeX||z!=routeZ||routeTick>=routeDuration){
   routeX=x;routeZ=z;routeLength=len;routeProgress=0;routeTick=0;
   routeDuration=Math.max(2,(int)Math.ceil(len/STEP));
  }
  scene(WALK);
  face((float)(Mth.atan2(dz,dx)*180.0/Math.PI)-90);
  double ramp=Math.min(RAMP,routeDuration*.5);
  double target=routeLength*distanceWeight(++routeTick,routeDuration,ramp)/(routeDuration-ramp);
  double speed=Math.min(len,target-routeProgress);routeProgress=target;
  move(MoverType.SELF,new net.minecraft.world.phys.Vec3(dx*speed/len,0,dz*speed/len));
  boolean arrived=Math.abs(x-getX())+Math.abs(z-getZ())<.0005;
  if(arrived)routeX=Double.NaN;
  return arrived;
 }
 @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){
  String key="animation.sable_tailor.";
  var seated=RawAnimation.begin().thenLoop(key+"seated");
  var walk=RawAnimation.begin().thenLoop(key+"walk");
  var shelf=RawAnimation.begin().thenLoop(key+"shelf");
  var handover=RawAnimation.begin().thenPlayAndHold(key+"handover");
  var stitch=RawAnimation.begin().thenLoop(key+"stitch");
  var talk=RawAnimation.begin().thenLoop(key+"talk");
  var seatedTalk=RawAnimation.begin().thenLoop(key+"seated_talk");
  var seatedHandover=RawAnimation.begin().thenPlayAndHold(key+"seated_handover");
  var seatedStitch=RawAnimation.begin().thenLoop(key+"seated_stitch");
  // GeckoLib multiplies elapsed phase by the current speed. Keep a fixed clock;
  // the route eases in/out and the clip begins in a neutral stance.
  registrar.add(new AnimationController<>(this,"scene",5,state->{
   return state.setAndContinue(switch(scene()){
   case WALK -> walk;
   case SHELF -> shelf;
   case BUY,ALTER -> handover;
   case STITCH -> stitch;
   case TALK -> talk;
   case SEATED_TALK -> seatedTalk;
   case SEATED_BUY,SEATED_ALTER -> seatedHandover;
   case SEATED_STITCH -> seatedStitch;
   default -> seated;
   });
  }));
 }
}