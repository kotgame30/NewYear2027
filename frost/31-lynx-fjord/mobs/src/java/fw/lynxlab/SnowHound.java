package fw.lynxlab;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;
import java.util.UUID;

public final class SnowHound extends PathfinderMob {
 static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,LynxLab.ID);
 static final DeferredHolder<EntityType<?>,EntityType<SnowHound>> TYPE=TYPES.register("snow_hound",
   ()->EntityType.Builder.<SnowHound>of(SnowHound::new,MobCategory.MISC)
       .sized(1.02f,1.35f).clientTrackingRange(6).updateInterval(1).build("frostlynxlab:snow_hound"));
 private static final EntityDataAccessor<String> CLIP=SynchedEntityData.defineId(SnowHound.class,EntityDataSerializers.STRING);
 private static final EntityDataAccessor<Integer> START=SynchedEntityData.defineId(SnowHound.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Integer> HIT=SynchedEntityData.defineId(SnowHound.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<org.joml.Vector3f> IMPACT=SynchedEntityData.defineId(SnowHound.class,EntityDataSerializers.VECTOR3);
 UUID focus;
 private int lost;
 private boolean spent;
 @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
  super.readAdditionalSaveData(tag);
  PostVitals.restore(this,tag,"snow_hound");
 }
 @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
  super.addAdditionalSaveData(tag);
  PostVitals.save(this,tag);
 }
 private double cycle,prevCycle;
 private final Vec3[] path=new Vec3[6];
 private int pathCount;
 private void sampleMotion(){
   prevCycle=cycle;
   if(pathCount>0){
     double dist=position().subtract(path[0]).horizontalDistance();
     if(dist>1.5)pathCount=0;
     else if("walk".equals(clip())||"run".equals(clip()))cycle+=dist/("walk".equals(clip())?1.35:2.32);
   }
   for(int i=path.length-1;i>0;i--)path[i]=path[i-1];
   path[0]=position();pathCount=Math.min(pathCount+1,path.length);
 }
 float phase(float f){double v=prevCycle+(cycle-prevCycle)*f;return (float)(v-Math.floor(v));}
 Vec3 past(float framesAgo,float partial){
   if(pathCount<2)return getPosition(partial);
   float t=Mth.clamp(1-partial+framesAgo/3,0,pathCount-1);
   return path[(int)t].lerp(path[Math.min((int)t+1,pathCount-1)],t-(int)t);
 }
 Vec3 impact(){var v=entityData.get(IMPACT);return new Vec3(v.x,v.y,v.z);}

 private int ready, nextPath, approachSide=1;
 private Vec3 heading=Vec3.ZERO;
 private boolean wall;
 private double previousRise;
 static void register(IEventBus mod){
   TYPES.register(mod);
   mod.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes()
       .add(Attributes.MAX_HEALTH,11.9).add(Attributes.MOVEMENT_SPEED,.312)
       .add(Attributes.ATTACK_DAMAGE,HoundCombat.DASH.damage).add(Attributes.KNOCKBACK_RESISTANCE,.12)
       .add(Attributes.FOLLOW_RANGE,48).build()));

 }
 SnowHound(EntityType<? extends SnowHound> type,Level world){super(type,world);setPersistenceRequired();xpReward=0;}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
   super.defineSynchedData(b);b.define(CLIP,"idle");b.define(START,0);b.define(HIT,-1);b.define(IMPACT,new org.joml.Vector3f());
 }
 String clip(){return entityData.get(CLIP);}
 int clipAge(){return Math.max(0,worldTick()-entityData.get(START));}
 int hitAge(){int at=entityData.get(HIT);return at>=entityData.get(START)?Math.max(0,worldTick()-at):-1;}
 private int worldTick(){return (int)level().getGameTime();}
 private void state(String name){if(!name.equals(clip())){entityData.set(START,worldTick());entityData.set(CLIP,name);}}
 private boolean alive(ServerPlayer p){return LynxLab.player(p,this,30);}
 private ServerPlayer select(ServerLevel w){
   if(focus!=null){
     var old=w.getServer().getPlayerList().getPlayer(focus);
     if(alive(old)&&WatchOrder.atPost(this,old,16)){
       if(hasLineOfSight(old))lost=0;
       else lost++;
       if(lost<=45)return old;
     }
     lost=0;arrest();
     focus=null;
   }
   ServerPlayer nearest=null;double d=9.5*9.5;
   for(var p:w.players())if(alive(p)&&distanceToSqr(p)<d&&WatchOrder.atPost(this,p,14)&&hasLineOfSight(p)){
     double score=WatchOrder.distance(this,p);
     if(score<d){nearest=p;d=score;}
   }
   if(nearest!=null){
     focus=nearest.getUUID();
     approachSide=(getId()&1)==0?1:-1;
     ready=Math.max(ready,tickCount+6);
   }
   return nearest;
 }
 private void aim(Vec3 v){
   if(v.horizontalDistanceSqr()<.001)return;
   float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
   float r=Mth.approachDegrees(getYRot(),yaw,24);
   setYRot(r);setYBodyRot(r);setYHeadRot(r);
 }
 private Vec3 forward(){double a=Math.toRadians(getYRot());return new Vec3(-Math.sin(a),0,Math.cos(a));}
 private void arrest(){getNavigation().stop();var v=getDeltaMovement();setDeltaMovement(0,v.y,0);}
 @Override public boolean removeWhenFarAway(double dist){return false;}
 @Override public void tick(){
   super.tick();
   if(level().isClientSide){sampleMotion();return;}
   if(!(level() instanceof ServerLevel w)||!isAlive())return;
   UUID prior=focus;
   var p=select(w);
   if(p==null||(!java.util.Objects.equals(prior,focus)&&HoundCombat.forClip(clip())!=null)){
     if(prior!=null)arrest();
     LynxLab.wander(this);state(getNavigation().isDone()?"idle":"walk");return;
   }
   int age=clipAge();
   var d=p.position().subtract(position());
   HoundCombat atk=HoundCombat.forClip(clip());
   if(atk!=null && age<=atk.done){
     attack(w,p,d,atk,age);return;
   }
   if("hurt".equals(clip())&&age<11){aim(d);return;}
   double range=d.horizontalDistance();
   if(tickCount>=ready&&onGround()&&Math.abs(d.y)<.9&&hasLineOfSight(p)){
     HoundCombat use=HoundCombat.choose(range);
     // A second hound fans out instead of wasting both bites on the same
     // invulnerability frame. A different target can still be attacked at once.
     if(use!=null&&(crossing(w,use)||!WatchOrder.book(p,use.contact))){
       ready=tickCount+5;
       nextPath=tickCount;
     }else if(use!=null){
       if(use==HoundCombat.DASH)trace.PassAudio.tell(this,"hound",.65f);
       arrest();aim(d);heading=forward();spent=false;wall=false;previousRise=0;
       entityData.set(HIT,-1);state(use.clip);
       ready=tickCount+use.missCooldown;return;
     }
   }
   if(range<1.49&&Math.abs(d.y)<.9&&hasLineOfSight(p)){arrest();aim(d);state("idle");return;}
   if(tickCount>=nextPath){
     nextPath=tickCount+6;
     if(hasLineOfSight(p)&&range>2.5&&range<6.0){
       Vec3 tangent=new Vec3(-d.z,0,d.x).normalize().scale(1.05*approachSide);
       var step=p.position().subtract(d.normalize().scale(1.25)).add(tangent);
       if(!getNavigation().moveTo(step.x,step.y,step.z,1.11))getNavigation().moveTo(p,1.11);
     }else getNavigation().moveTo(p,range>4.5?1.27:1.04);
   }
   if(!getNavigation().isDone()){aim(d);state(range>4.2?"run":"walk");}
   else state("idle");
 }
 private boolean crossing(ServerLevel w,HoundCombat next){
   if(focus==null)return false;
   for(var other:w.getEntitiesOfClass(SnowHound.class,getBoundingBox().inflate(9),m->m!=this&&m.isAlive()&&focus.equals(m.focus))){
     var attack=HoundCombat.forClip(other.clip());
     if(attack==null||other.clipAge()>attack.done)continue;
     int until=attack.contact-other.clipAge();
     if(Math.abs(until-next.contact)<10){approachSide=-other.approachSide;return true;}
   }
   return false;
 }
 private void attack(ServerLevel w,ServerPlayer p,Vec3 d,HoundCombat atk,int age){
   if(age<=atk.lock&&hasLineOfSight(p)){aim(d);heading=forward();}
   if(age>atk.lock){
     float yaw=(float)Math.toDegrees(Math.atan2(-heading.x,heading.z));
     setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
   }
   double horiz=atk.step(age);
   double rise=atk.rise(age), dy=rise-previousRise;previousRise=rise;
   if(wall){horiz=0;dy=0;}
   var before=position();
   if(horiz!=0||dy!=0){
     move(MoverType.SELF,new Vec3(heading.x*horiz,dy,heading.z*horiz));
     if(horiz>0&&position().subtract(before).dot(heading)<horiz-.001)wall=true;
   }
   var velocity=getDeltaMovement();setDeltaMovement(0,atk==HoundCombat.DASH && age>=11&&age<=19&&!wall?0:velocity.y,0);
   if(age==atk.contact&&!spent){
     Vec3 target=p.position().subtract(position()), origin=position();
     Vec3 forward=heading;
     // Sample swept movement once, then award at most one hit; solid blocks still occlude it.
     double height=atk==HoundCombat.BITE?.800:.941;
     Vec3 base=position().add(0,height,0);
     Vec3 jaw=base.add(heading.scale(1.25));
     AABB box=p.getBoundingBox();
     Vec3 impact=new Vec3(Mth.clamp(jaw.x,box.minX,box.maxX),Mth.clamp(jaw.y,box.minY,box.maxY),Mth.clamp(jaw.z,box.minZ,box.maxZ));
     boolean clear=clearLine(w,base,impact)&&clearLine(w,before.add(0,height,0),impact);
     boolean contact=atk.clearAt(age,spent,wall,hasLineOfSight(p),clear)&&(atk==HoundCombat.BITE
       ?atk.contact(target.x,target.y,target.z,forward.x,forward.z)
       :atk.swept(p.getX()-before.x,p.getY()-before.y,p.getZ()-before.z,origin.x-before.x,origin.z-before.z,forward.x,forward.z));
     spent=true;
     float hp=p.getHealth()+p.getAbsorptionAmount();
     if(contact&&HoundCombat.damaged(p.hurt(w.damageSources().mobAttack(this),atk.damage),hp,p.getHealth()+p.getAbsorptionAmount())){
       entityData.set(IMPACT,new org.joml.Vector3f((float)impact.x,(float)impact.y,(float)impact.z));
       entityData.set(HIT,worldTick());
       ready=tickCount+atk.hitCooldown-atk.contact;
     }
     approachSide=-approachSide;
   }
 }
 private boolean clearLine(ServerLevel w,Vec3 a,Vec3 b){
   return w.clip(new net.minecraft.world.level.ClipContext(a,b,net.minecraft.world.level.ClipContext.Block.COLLIDER,
     net.minecraft.world.level.ClipContext.Fluid.NONE,this)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
 }
 @Override public boolean hurt(DamageSource s,float amount){
   boolean ok=super.hurt(s,amount);
   if(!level().isClientSide&&ok&&isAlive()&&HoundCombat.forClip(clip())==null){state("hurt");arrest();}
   return ok;
 }
 @Override public void die(DamageSource s){if(!level().isClientSide)state("death");super.die(s);}
 @Override protected void tickDeath(){if(++deathTime>=37&&!level().isClientSide)remove(RemovalReason.KILLED);}
 @Override public void move(MoverType type,Vec3 v){super.move(type,LynxLab.keepOut(this,v));}
}
