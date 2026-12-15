
package groundwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.*;
public final class BeaverMiner extends SeatedCharacter {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
 private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(BeaverMiner.class,EntityDataSerializers.INT);
 public static final DeferredHolder<EntityType<?>,EntityType<BeaverMiner>> TYPE=TYPES.register("beaver_miner",()->EntityType.Builder.<BeaverMiner>of(BeaverMiner::new,MobCategory.MISC).sized(1.7f,2.4f).clientTrackingRange(10).updateInterval(1).build("luckygroundwork:beaver_miner"));
 public static void register(IEventBus bus){TYPES.register(bus);}
 public BeaverMiner(EntityType<? extends BeaverMiner> type,Level level){super(type,level);}
 @Override protected String animationId(){return "beaver_miner";}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(PHASE,0);}
 private int interpolation;
 private double nextX,nextY,nextZ;
 private float nextYaw,nextPitch;
 @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
  // The generic Entity snaps to every network sample. Buffer a short position/rotation target instead.
  if(!level().isClientSide()||distanceToSqr(x,y,z)>16){
   interpolation=0;super.lerpTo(x,y,z,yaw,pitch,steps);return;
  }
  nextX=x;nextY=y;nextZ=z;nextYaw=yaw;nextPitch=pitch;interpolation=2;
 }
 @Override public double lerpTargetX(){return interpolation>0?nextX:getX();}
 @Override public double lerpTargetY(){return interpolation>0?nextY:getY();}
 @Override public double lerpTargetZ(){return interpolation>0?nextZ:getZ();}
 @Override public float lerpTargetYRot(){return interpolation>0?nextYaw:getYRot();}
 @Override public float lerpTargetXRot(){return interpolation>0?nextPitch:getXRot();}
 @Override public void tick(){
  super.tick();
  if(!level().isClientSide()||interpolation==0)return;
  double k=1.0/interpolation--;
  setPos(Mth.lerp(k,getX(),nextX),Mth.lerp(k,getY(),nextY),Mth.lerp(k,getZ(),nextZ));
  setYRot((float)(getYRot()+Mth.wrapDegrees(nextYaw-getYRot())*k));
  setXRot((float)Mth.lerp(k,getXRot(),nextPitch));
 }
 void stagePose(double x,double y,double z,float yaw){
  float smoothYaw=getYRot()+Mth.clamp(Mth.wrapDegrees(yaw-getYRot()),-17f,17f);
  setYRot(smoothYaw);setYHeadRot(smoothYaw);
  Vec3 step=new Vec3(x-getX(),y-getY(),z-getZ());
  if(step.lengthSqr()<1.e-10)return;
  // This is a fixed stage track through decorative rails and props; preserve its original collision policy.
  boolean previous=noPhysics;
  noPhysics=true;
  try{move(MoverType.SELF,step);}finally{noPhysics=previous;}
 }
 private double pace(){
  double dx=getX()-xo,dz=getZ()-zo;
  double expected=phase()==8?.183:phase()==5?.111:.100;
  return Mth.clamp(Math.sqrt(dx*dx+dz*dz)/expected,.14,1.9);
 }
 int phaseServer(){return entityData.get(PHASE);}
 public int phase(){return entityData.get(PHASE);}
 void phase(int n){entityData.set(PHASE,n);}
 public boolean hasCharge(){return phase()==4||phase()==5||phase()==6;}
 void showMap(){if(!level().isClientSide()&&phaseServer()==0)triggerAnim("gesture","map");}
 private static RawAnimation loop(String n){return RawAnimation.begin().thenLoop("animation.beaver_miner."+n);}
 private static RawAnimation hold(String n){return RawAnimation.begin().thenPlayAndHold("animation.beaver_miner."+n);}
 private static final RawAnimation[] states={loop("idle"),hold("rise"),loop("walk"),hold("grab"),hold("carry"),loop("carry_walk"),hold("place"),hold("spark"),loop("run"),hold("duck"),loop("walk"),hold("sit")};
 @Override public void registerControllers(AnimatableManager.ControllerRegistrar reg){
  var map=RawAnimation.begin().thenPlay("animation.beaver_miner.show_map");
  reg.add(new AnimationController<>(this,"base",4,s->
      s.setAndContinue(states[Math.max(0,Math.min(states.length-1,phase()))]))
      .setAnimationSpeedHandler(b->switch(b.phase()){case 2,5,8,10 -> b.pace();default -> 1.0;}));
  reg.add(new AnimationController<>(this,"gesture",1,s->PlayState.STOP).triggerableAnim("map",map));
 }
}
