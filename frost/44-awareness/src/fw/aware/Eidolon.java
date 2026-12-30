package fw.aware;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static fw.aware.Codex.rank;

import net.minecraft.network.syncher.*;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Temporary creatures without persistence, drops, normal loot, goals or autonomous target acquisition. */
@EventBusSubscriber(modid="frosteye")
public final class Eidolon extends PathfinderMob {
 static final DeferredHolder<EntityType<?>,EntityType<Eidolon>> TYPE=Knife.TYPES.register("eidolon",()->
  EntityType.Builder.<Eidolon>of(Eidolon::new,MobCategory.MISC).sized(.60f,1.8f).clientTrackingRange(6).updateInterval(1).noSave().noSummon().build("frosteye:eidolon"));
 static final EntityDataAccessor<Integer> KIND=SynchedEntityData.defineId(Eidolon.class,EntityDataSerializers.INT),
    FOE=SynchedEntityData.defineId(Eidolon.class,EntityDataSerializers.INT),
    OWNER=SynchedEntityData.defineId(Eidolon.class,EntityDataSerializers.INT),GIFT=SynchedEntityData.defineId(Eidolon.class,EntityDataSerializers.INT);
 static final EntityDataAccessor<Long> BEAT=SynchedEntityData.defineId(Eidolon.class,EntityDataSerializers.LONG), UNTIL=SynchedEntityData.defineId(Eidolon.class,EntityDataSerializers.LONG);
 static final int CROW=159,GUIDE=160;
 static void init(net.neoforged.bus.api.IEventBus bus){
  IceSpan.TYPE.getId();
  bus.addListener(Eidolon::attributes);
 }
 static void attributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e){
  e.put(TYPE.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,8).add(Attributes.MOVEMENT_SPEED,.39).add(Attributes.FOLLOW_RANGE,24)
   .add(Attributes.ATTACK_DAMAGE,0).add(Attributes.KNOCKBACK_RESISTANCE,.75).build());
 }
 Vec3 course;
 Magic m;LivingEntity chosen,patient;Fields.Trap trap;
 long began,next,order,guarding,swing,biteNext;
 int count,energy=60,orders;float cover;
 boolean exploded;
 Mob distracted;
 public Eidolon(EntityType<? extends Eidolon> type,Level world){
  super(type,world);setSilent(true);setPersistenceRequired();xpReward=0;
 }
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
  super.defineSynchedData(b);b.define(KIND,53).define(FOE,-1).define(OWNER,-1).define(GIFT,0).define(BEAT,0L).define(UNTIL,0L);
 }
 int kind(){return entityData.get(KIND);}
 Entity opponent(){int id=entityData.get(FOE);return id<0?null:level().getEntity(id);}
 int gift(){return entityData.get(GIFT);}
 int remaining(){return (int)(entityData.get(UNTIL)-level().getGameTime());}
 long beat(){return entityData.get(BEAT);}
 Entity owner(){return m!=null?m.p:level().getEntity(entityData.get(OWNER));}
 void imbue(int type){entityData.set(GIFT,type);}
 void motion(int frames){entityData.set(BEAT,level().getGameTime()+frames);}
 @Override protected EntityDimensions getDefaultDimensions(Pose pose){
  return switch(kind()){
   case 56->EntityDimensions.scalable(.65f,.92f);
   case 155->EntityDimensions.scalable(1.25f,1.48f);
   case CROW->EntityDimensions.scalable(.58f,.52f);
   case 157->EntityDimensions.scalable(.64f,1.85f);
   default->EntityDimensions.scalable(.60f,1.80f);
  };
 }
 @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){super.onSyncedDataUpdated(key);if(key==KIND)refreshDimensions();}
 @Override public boolean isPushable(){return false;}
 @Override protected void pushEntities(){}
 @Override public boolean shouldDropExperience(){return false;}
 @Override protected boolean shouldDropLoot(){return false;}
 @Override public void checkDespawn(){}
 @Override public boolean fireImmune(){return true;}
 @Override public boolean isPickable(){return kind()!=56&&super.isPickable();}
 boolean guideFor(ServerPlayer user){return kind()==GUIDE&&owner()==user;}
 boolean canBeAttackedBy(ServerPlayer user){return kind()!=GUIDE&&kind()!=56&&owner() instanceof ServerPlayer p&&user!=p&&!Aim.allied(user,p)&&user.canHarmPlayer(p)&&p.getServer().isPvpAllowed();}
 @Override public boolean hurt(DamageSource s,float amount){
  if(!level().isClientSide()&&m!=null&&!isRemoved()&&amount>0&&s.getEntity() instanceof ServerPlayer p&&
     s.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)&&Trials11.instructor(p,this)){
   Trials11.strike(p,this);return true;
  }
  if(level().isClientSide()||m==null||isRemoved()||kind()==56||amount<=0||s.getEntity()==null||s.getEntity()==owner())return false;
  if(s.getEntity() instanceof ServerPlayer p&&!canBeAttackedBy(p))return false;
  if(!(s.getEntity() instanceof LivingEntity e)||!Aim.enemy(m.p,e))return false;
  if(kind()==Chapters.COPY){ChapterFX.at(m.p,Chapters.COPY,ChapterFX.BREAK,position(),14,0);discard();return true;}
  return super.hurt(s,amount);
 }
 @Override public void die(DamageSource cause){
  if(level().isClientSide()||exploded||m==null)return;
  exploded=true;
  if(kind()==53&&gift()==11&&cause.getEntity() instanceof LivingEntity e&&Aim.enemy(m.p,e)){
   Omen.pulse(m.p,53,11,position());
   for(var x:Aim.around(m.p,position(),2,12,this))Runes.damage(m,x,53,4);
  }else Omen.pulse(m.p,kind(),0,position());
  discard();
 }
 static Vec3 spawnPoint(ServerPlayer p){
  Vec3 face=Steel.face(p),side=new Vec3(face.z,0,-face.x);
  for(double[] pair:new double[][]{{.75,-1.05},{.75,1.05},{1.35,0},{-.9,-.85},{-.9,.85},{-1.3,0}}){
   var v=p.position().add(face.scale(pair[0])).add(side.scale(pair[1]));
   var g=Aim.floor(p,v,1.1,2.4);
   if(Aim.dry(p,g,1.26,1.91)&&Aim.permitted(p,BlockPos.containing(g))&&Melee.clear(p,p.getEyePosition(),g.add(0,1.05,0)))return g;
  }
  return null;
 }
 static Eidolon make(Magic m,int kind,Vec3 at,int ticks,LivingEntity target){
  if(at==null)return null;
  var e=new Eidolon(TYPE.get(),m.level);e.m=m;e.began=m.now();e.biteNext=e.began+40;e.chosen=target;
  e.entityData.set(KIND,kind);if(kind==157&&target!=null)e.entityData.set(FOE,target.getId());e.entityData.set(OWNER,m.p.getId());e.entityData.set(UNTIL,m.now()+ticks);
  e.setHealth(kind==53?1:kind==157?4:8);
  e.moveTo(at.x,at.y+(kind==CROW?1.18:0),at.z,m.p.getYRot(),0);e.yBodyRot=m.p.getYRot();
  e.setNoGravity(kind==CROW);
  if(!m.level.addFreshEntity(e))return null;
  if(kind!=Chapters.COPY)Omen.emit(m.p,e,kind,Omen.IMPRINT,0,15,at,Omen.middle(m.p));
  return e;
 }
 // Scripts returning ServerPlayer cannot accept an Eidolon as a Java
 // return value. They pause acquisition ONLY for the one distracted mob.
 // Existing projectiles and damage zones remain live.
 boolean lure(Mob mob){
  if(kind()!=53&&kind()!=Chapters.COPY||m==null||!Aim.live(m.p,this)||remaining()<=0||mob==null||mob instanceof Eidolon)return false;
  if(distracted!=null&&distracted!=mob)return false;
  if(mob.getTarget()!=null&&mob.getTarget()!=m.p&&mob.getTarget()!=this)return false;
  if(distanceToSqr(mob)>81||!Aim.enemy(m.p,mob)||Crush.fixed(mob))return false;
  var key=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
  if(!Awareness.ordinary(mob)&&!switch(key.getNamespace()){
   case "fwnocturne","frostlynxlab","frosttheatre"->true;
   case "rimewild"->!java.util.Set.of("snowhare","whitehart","pupil").contains(key.getPath());
   default->false;
  })return false;
  if(!mob.hasLineOfSight(this)||Smoke.blocked(mob,this))return false;
  distracted=mob;
  mob.getLookControl().setLookAt(this,40,36);
  return true;
 }
 void divert(){
  if(distracted!=null){
   if(lure(distracted)){
    if(distracted.getTarget()!=this)distracted.setTarget(this);
   }else if(distracted.getTarget()==this)distracted.setTarget(null);
   return;
  }
  var list=level().getEntitiesOfClass(Mob.class,getBoundingBox().inflate(9),v->!(v instanceof Eidolon)&&v.isAlive());
  list.sort(Comparator.comparingDouble(v->v.distanceToSqr(this)));
  for(var mob:list)if(lure(mob)){mob.setTarget(this);break;}
 }
 @Override public void remove(Entity.RemovalReason reason){
  if(distracted!=null&&distracted.getTarget()==this)distracted.setTarget(null);
  distracted=null;super.remove(reason);
 }
 @SubscribeEvent(priority=EventPriority.HIGH) public static void distract(LivingChangeTargetEvent e){
  if(!(e.getEntity() instanceof Mob mob)||!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p))return;
  if(Shade.lure(mob,p)){e.setNewAboutToBeSetTarget(Shade.state(p).copy);return;}
  var m=Magic.active.get(p);if(m!=null&&m.image!=null&&m.image.lure(mob))e.setNewAboutToBeSetTarget(m.image);
 }
 boolean reach(LivingEntity x,double range){
  return Aim.enemy(m.p,x)&&x.getBoundingBox().distanceToSqr(getEyePosition())<=range*range&&hasLineOfSight(x);
 }
 void bite(LivingEntity x,boolean extra){
  if(!reach(x,1.75)||extra&&x!=chosen)return;
  boolean fang=gift()==2&&m.crack(x)>m.now();
  double dmg=(m.r(56)==1?1.5:2)+(!extra&&gift()==10?1:0)+(fang?3:0);
  if(Runes.damage(m,x,56,dmg)<=0)return;
  Summons.wolf(this,x);motion(8);Omen.impact(m.p,x,56,gift());
  if(fang){Weave.shatter(m,x);imbue(0);}
  if(trap!=null){Fields.explode(m,x.position(),trap);trap=null;imbue(0);}
  if(!extra&&gift()==12&&Aim.friend(m.p,patient)){
   Weave.heal(m,patient,1);Omen.emit(m.p,patient,71,Omen.LINK,12,12,Omen.middle(this),Omen.middle(patient));
  }
 }
 boolean protects(Entity attacker){return attacker!=null&&chosen==attacker&&swing==0&&!isRemoved()&&isAlive()&&remaining()>0;}
 float covered(float hp){
  if(kind()!=155||!Summons.forMe(this)||!Aim.live(m.p,this)||m.now()>=guarding||cover<=0||distanceTo(m.p)>6||!hasLineOfSight(m.p))return 0;
  return Math.min(hp*.20f,Math.min(getHealth(),cover));
 }
 float intercept(float hp){
  float part=covered(hp);if(part<=0)return hp;
  cover-=part;setHealth(getHealth()-part);Omen.impact(m.p,this,155,2);
  if(getHealth()<=0)discard();return hp-part;
 }
 void face(Vec3 v){
  Vec3 dir=v.subtract(position());
  if(dir.horizontalDistanceSqr()<.001)return;
  float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
  setYRot(net.minecraft.util.Mth.rotLerp(.37f,getYRot(),yaw));
  setYHeadRot(getYRot());setYBodyRot(getYRot());
 }
 void pursue(LivingEntity x,double within){
  if(x==null||!x.isAlive()||isRemoved())return;
  getLookControl().setLookAt(x,35,25);
  if(distanceToSqr(x)>within*within||!hasLineOfSight(x)){
   if(m.now()>=next){
    getNavigation().moveTo(x,kind()==56?1.28:1.04);next=m.now()+6;
   }
  }else getNavigation().stop();
 }

 @Override public void tick(){
  super.tick();
  if(level().isClientSide()||isRemoved())return;
  if(m==null||!Aim.live(m.p,this)||!m.p.isAlive()||m.p.isRemoved()||distanceToSqr(m.p)>1024||remaining()<0){discard();return;}
  long t=m.now();
  switch(kind()){
   case 53 -> {if(tickCount%8==0)divert();}
   case 56 -> {
    if(!Aim.enemy(m.p,chosen)){discard();return;}
    pursue(chosen,1.28);
    if(t==biteNext-5&&reach(chosen,2.1))motion(13);
    if(t>=biteNext&&count<3){bite(chosen,false);biteNext+=40;count++;}
   }
   case 157 -> {
    if(!Aim.enemy(m.p,chosen)){discard();return;}
    if(swing>0&&entityData.get(FOE)!=-1)entityData.set(FOE,-1);
    if(swing==0){Summons.step(this);if(!Summons.waiting(this))pursue(m.p,1.7);if(distanceToSqr(m.p)<3.2)face(chosen.position());}
    else if(t>=swing){
     if(!Summons.throwNow(this)&&reach(chosen,3)){Runes.damage(m,chosen,157,4);Omen.impact(m.p,chosen,157,1);}
     discard();return;
    }else{getLookControl().setLookAt(chosen,50,45);getNavigation().stop();face(chosen.position());}
   }
   case 155 -> {
    // Stay beside the owner instead of walking through their camera.
    pursue(m.p,guarding>t?1.43:2.2);
    if(distanceToSqr(m.p)<=4.9)face(m.p.position().add(Steel.face(m.p).scale(6)));
   }
   case CROW -> {
    Vec3 pos=m.p.position().add(0,2.15+Math.sin(t*.16)*.16,0).add(Steel.face(m.p).scale(-.8));
    var offset=pos.subtract(position());
    if(Melee.clear(m.p,position(),pos))setDeltaMovement(offset.normalize().scale(Math.min(.36,offset.length()*.18)));
    else setDeltaMovement(Vec3.ZERO);
    setYRot(m.p.getYRot());
   }
   case Chapters.COPY -> Shade.run(this);
   case GUIDE -> Pilgrimage.guide(this);
  }
  if(remaining()<=0)discard();
 }
}
