package fw.theatre;

import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;
import java.util.UUID;

public final class Ragling extends RoomActor {
 static final AABB ROOM=new AABB(1641,65.95,-1602,1654,69.75,-1593);
 static final Vec3 ENTRY=new Vec3(1647.5,66,-1598.5), SPOT=new Vec3(1644.5,66,-1599.5);
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frosttheatre");
 static final DeferredHolder<EntityType<?>,EntityType<Ragling>> TYPE=TYPES.register("ragling_trial",()->EntityType.Builder.<Ragling>of(Ragling::new,MobCategory.MISC)
       .sized(1.17f,1.095f).noSave().clientTrackingRange(5).updateInterval(1).build("frosttheatre:ragling_trial"));
 private static final EntityDataAccessor<String> CLIP=SynchedEntityData.defineId(Ragling.class,EntityDataSerializers.STRING);
 private static final EntityDataAccessor<Integer> START=SynchedEntityData.defineId(Ragling.class,EntityDataSerializers.INT);
 private UUID ownerTrial;
 int wait, absent;
 private Vec3 heading=Vec3.ZERO;
 private boolean wallBlocked;
 private double travelRemaining;
 static void register(IEventBus mod){
  TYPES.register(mod);
  mod.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes()
    .add(Attributes.MAX_HEALTH,10).add(Attributes.MOVEMENT_SPEED,.30).add(Attributes.KNOCKBACK_RESISTANCE,.22).add(Attributes.FOLLOW_RANGE,10)
    .add(Attributes.ATTACK_DAMAGE,RagRules.POUNCE_DAMAGE).build()));
 }
 public Ragling(EntityType<? extends Ragling> type, Level l){
  super(type,l);
  setPersistenceRequired();
  xpReward=0;
 }
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
  super.defineSynchedData(b);b.define(CLIP,"idle");b.define(START,0);
 }
 String activeClip(){return entityData.get(CLIP);}
 int clipAge(){return Math.max(0,(int)level().getGameTime()-entityData.get(START));}
 void state(String name){
  if(name.equals(activeClip()))return;
  entityData.set(START,(int)level().getGameTime());entityData.set(CLIP,name);
 }
 boolean trialOwner(UUID id){return id.equals(ownerTrial);}
 private static Ragling spawn(ServerLevel level,UUID owner){return spawn(level,owner,SPOT,0);}
 private static Ragling spawn(ServerLevel level,UUID owner,Vec3 at,int delay){
  if(!level.hasChunkAt(BlockPos.containing(at)))return null;
  var mob=TYPE.get().create(level);
  if(mob==null)return null;
  mob.ownerTrial=owner;mob.wait=delay;mob.moveTo(at.x,at.y,at.z,-90,0);
  mob.setCustomName(Component.literal("Лоскутник"));mob.state("ready");
  if(!level.noCollision(mob))return null;
  return level.addFreshEntity(mob)?mob:null;
 }
 private static void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("ragling_trial")
   .requires(c->Theatre.world!=null&&c.getLevel()==Theatre.world)
   .executes(c->{
     return begin(c.getSource().getEntity(),false);
   })
   .then(Commands.literal("pack").executes(c->begin(c.getSource().getEntity(),true)))
   .then(Commands.literal("probe").requires(s->s.getLevel()==Theatre.world&&s.hasPermission(4)&&s.getEntity()==null).executes(c->probe())));
 }
 private static int begin(Entity entity,boolean pack){
     if(!(entity instanceof ServerPlayer p))return 0;
     if(!TrialKit.valid(p)||!TrialKit.available(p))return 0;
     if(!TrialKit.prepare(p))return 0;
     java.util.List<Ragling> mobs=pack?spawnPack(Theatre.world,p.getUUID()):java.util.List.of();
     var mob=pack?(mobs.isEmpty()?null:mobs.getFirst()):spawn(Theatre.world,p.getUUID());
     if(mob==null){p.sendSystemMessage(Component.literal("Точка появления занята, освободи середину комнаты."));return 0;}
     TrialKit.grant(p);
     Theatre.LOG.info("RAGLING_TRIAL_BEGIN entity={} group={}",mob.getId(),pack?mobs.size():1);
     p.sendSystemMessage(Component.literal("Лоскутник в комнате. Жди, пока он пригнётся, затем уходи вбок."));
     return Command.SINGLE_SUCCESS;
 }
 private static java.util.List<Ragling> spawnPack(ServerLevel level,UUID owner){
  var result=new java.util.ArrayList<Ragling>(3);
  Vec3[] spots={SPOT,SPOT.add(0,0,3),SPOT.add(5,0,-.8)};
  for(int i=0;i<spots.length;i++){
   var m=spawn(level,owner,spots[i],i*9);
   if(m==null){result.forEach(Entity::discard);return java.util.List.of();}
   result.add(m);
  }
  return result;
 }
 private static int probe(){
      var mob=spawn(Theatre.world,null);
      if(mob==null)return 0;
      var stride=AttackStride.probe(mob,AttackStrideRules.Move.CLAW,RagRules.CLAW_LOCK,RagRules.CLAW_CONTACT,RagRules.CLAW_DONE)&&AttackStride.probe(mob,AttackStrideRules.Move.POUNCE,RagRules.LOCK,RagRules.CONTACT,RagRules.DONE);
      Vec3 before=mob.position();
      mob.move(MoverType.SELF,new Vec3(RagRules.STEP,0,0));
      boolean moved=mob.position().distanceToSqr(before)>.02;
      boolean valid=stride&&mob.getMaxHealth()==10&&mob.activeClip().equals("ready")&&ROOM.contains(mob.position())&&moved;
      mob.discard();
      if(valid)Theatre.LOG.info("RAGLING_TRIAL_PROBE_OK registry+spawn+health+discard");
      var group=spawnPack(Theatre.world,new UUID(0,1));
      valid=valid&&group.size()==3&&group.get(2).wait==18;
      group.forEach(Entity::discard);
      if(valid)Theatre.LOG.info("RAGLING_TRIAL_PACK_PROBE_OK count=3 stagger=9");
      return valid?1:0;
 }
 private void aim(Vec3 d){
  if(d.horizontalDistanceSqr()<.001)return;
  float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
  float v=Mth.approachDegrees(getYRot(),yaw,24);
  setYRot(v);setYBodyRot(v);setYHeadRot(v);
 }
 private void halt(){
  getNavigation().stop();
  Vec3 v=getDeltaMovement();setDeltaMovement(0,v.y,0);
 }
 @Override public void tick(){
  if(dormant())return;
  super.tick();
  if(!(level() instanceof ServerLevel level)||!isAlive())return;
  if(slot==null&&!bounds().inflate(.2).contains(position())){discard();return;}
  if(groundwork.Integrated.freezes(level)){halt();if(RagRules.attacking(activeClip())){state("idle");wait=Math.max(wait,7);};return;}
  if(returningStep(level))return;
  var target=pickTarget(level,ownerTrial);
  if(target==null||!eligible(target)){
   state("idle");halt();if(slot==null&&++absent>=60)discard();return;
  }
  absent=0;
  if(wait>0)wait--;
  var d=target.position().subtract(position());
  if("claw".equals(activeClip())){
   int age=clipAge();halt();
   if(age<=RagRules.CLAW_LOCK){
    aim(d);
    if(d.horizontalDistanceSqr()>.01)heading=new Vec3(d.x,0,d.z).normalize();
   }
   AttackStride.move(this,AttackStrideRules.Move.CLAW,age,RagRules.CLAW_LOCK,RagRules.CLAW_CONTACT,RagRules.CLAW_DONE,d,heading);
   if(RagRules.clawContact(age)){
    var v=target.position().subtract(position());
    boolean contact=RagRules.clawHit(v.x,v.y,v.z,heading.x,heading.z,hasLineOfSight(target));
    boolean applied=contact&&target.hurt(damageSources().mobAttack(this),RagRules.CLAW_DAMAGE);
    AttackFx.emit(level,AttackFx.Kind.CLAW,position(),heading,RagRules.REACH);
    level.playSound(null,blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.HOSTILE,.56f,1.31f);
    Theatre.LOG.info("RAGLING_TRIAL_CLAW_CONTACT tick={} geometric={} damage={}",age,contact,applied);
   }
   if(age>RagRules.CLAW_CONTACT+2)aim(d);
   if(age>=RagRules.CLAW_DONE){wait=12+(getId()%3)*2;follow(target,d);}
   return;
  }
  if("pounce".equals(activeClip())){
   int tick=clipAge(),age=RagRules.frame(tick);halt();
   if(age<=RagRules.LOCK){
    aim(d);
    if(d.horizontalDistanceSqr()>.01)heading=new Vec3(d.x,0,d.z).normalize();
   }
   AttackStride.move(this,AttackStrideRules.Move.POUNCE,age,RagRules.LOCK,RagRules.CONTACT,RagRules.DONE,d,heading);
   if(age==RagRules.LOCK){
    travelRemaining=RagRules.travelBudget(target.position().subtract(position()).horizontalDistance());
    if(slot!=null)AttackFx.emit(level,AttackFx.Kind.LUNGE_AIM,position().add(0,.075,0),heading,travelRemaining+.92);
   }
   if(RagRules.moves(age)&&!wallBlocked&&travelRemaining>.001&&heading.lengthSqr()>.01){
    Vec3 before=position();
    double step=Math.min(RagRules.STEP,travelRemaining);
    var motion=heading.scale(step);
    var next=before.add(motion);
    boolean floor=level.getBlockCollisions(this,getBoundingBox().move(motion).move(0,-.64,0)).iterator().hasNext();
    if(floor&&(slot!=null||bounds().inflate(-.585,0,-.585).contains(next.add(0,.15,0))))move(MoverType.SELF,motion);
    if(position().distanceToSqr(before)<step*step*.58)wallBlocked=true;
    travelRemaining-=step;
   }
   if(RagRules.contact(age)){
    var v=target.position().subtract(position());
    boolean contact=RagRules.canHit(v.x,v.y,v.z,heading.x,heading.z,hasLineOfSight(target),wallBlocked);
    boolean applied=contact&&target.hurt(damageSources().mobAttack(this),RagRules.POUNCE_DAMAGE);
    AttackFx.emit(level,AttackFx.Kind.POUNCE,position(),heading,wallBlocked?.55:1.04);
    Theatre.LOG.info("RAGLING_TRIAL_CONTACT tick={} geometric={} damage={} wall={} pose={}",tick,contact,applied,wallBlocked,age);
   }
   if(age>RagRules.CONTACT+2)aim(d);
   if(age>=RagRules.DONE){wait=13+(getId()%3)*2+(wallBlocked&&slot!=null?6:0);follow(target,d);}
   return;
  }
  if("hurt".equals(activeClip())&&clipAge()<7){halt();aim(d);return;}
  var attack=RagRules.choose(d.horizontalDistanceSqr(),d.y,wait==0&&onGround(),wait==0&&hasLineOfSight(target));
  if(attack==RagRules.Attack.CLAW&&windup(target,RagRules.CLAW_CONTACT,false)){
   var flat=new Vec3(d.x,0,d.z);
   heading=flat.lengthSqr()>.01?flat.normalize():Vec3.directionFromRotation(0,getYRot());
   halt();aim(d);state("claw");
   if(slot!=null)Foley.RAG.at(level,blockPosition(),.38f,1.26f);
   return;
  }
  if(attack==RagRules.Attack.POUNCE&&windup(target,RagRules.IMPACT,false)){
   heading=new Vec3(d.x,0,d.z).normalize();wallBlocked=false;travelRemaining=0;halt();aim(d);state("pounce");
   Foley.RAG.at(level,blockPosition(),.56f,.87f+.04f*(getId()&3));
   Theatre.LOG.info("RAGLING_TRIAL_WINDUP");
   return;
  }
  follow(target,d);
 }
 private void follow(ServerPlayer target,Vec3 d){
  if(d.horizontalDistanceSqr()>1.05*1.05){
   if(!"walk".equals(activeClip())||tickCount%5==0)getNavigation().moveTo(target,1.08);
   aim(d);state("walk");
  }else{halt();aim(d);state("idle");}
 }
 @Override public boolean hurt(DamageSource source,float amount){
  if(!(source.getEntity() instanceof ServerPlayer p)||!accepts(p,ownerTrial))return false;
  boolean ok=super.hurt(source,amount);
  if(ok&&isAlive()&&(!RagRules.attacking(activeClip())||("claw".equals(activeClip())&&clipAge()<RagRules.CLAW_LOCK))){state("hurt");wait=Math.max(wait,7);}
  return ok;
 }
 @Override public void die(DamageSource source){
  state("collapse");
  super.die(source);
  Theatre.LOG.info("RAGLING_TRIAL_DEFEATED");
 }
}
