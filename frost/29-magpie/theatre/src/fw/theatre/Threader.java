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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;
import java.util.UUID;

public final class Threader extends RoomActor {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frosttheatre");
 static final DeferredHolder<EntityType<?>,EntityType<Threader>> TYPE=TYPES.register("threader_trial",
   ()->EntityType.Builder.<Threader>of(Threader::new,MobCategory.MISC).sized(1.095f,1.125f).noSave().clientTrackingRange(5).updateInterval(1).build("frosttheatre:threader_trial"));
 private static final EntityDataAccessor<String> CLIP=SynchedEntityData.defineId(Threader.class,EntityDataSerializers.STRING);
 private static final EntityDataAccessor<Integer> START=SynchedEntityData.defineId(Threader.class,EntityDataSerializers.INT);
 private UUID owner;
 int wait,absent;
 private Vec3 direction=Vec3.ZERO;
 private GroundCue marked=GroundCue.EMPTY;
 static void register(IEventBus mod){
  TYPES.register(mod);
  mod.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,14).add(Attributes.MOVEMENT_SPEED,.19).add(Attributes.KNOCKBACK_RESISTANCE,.22).add(Attributes.FOLLOW_RANGE,10).add(Attributes.ATTACK_DAMAGE,ThreaderRules.DAMAGE).build()));
 }
 public Threader(EntityType<? extends Threader> type,Level l){super(type,l);setPersistenceRequired();xpReward=0;}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(CLIP,"idle");b.define(START,0);}
 String activeClip(){return entityData.get(CLIP);}
 int clipAge(){return Math.max(0,(int)level().getGameTime()-entityData.get(START));}
 void state(String name){if(name.equals(activeClip()))return;entityData.set(START,(int)level().getGameTime());entityData.set(CLIP,name);}
 boolean trialOwner(UUID id){return id.equals(owner);}
 private static Threader spawn(ServerLevel level,UUID owner){
  if(!level.hasChunkAt(BlockPos.containing(Ragling.SPOT)))return null;
  var mob=TYPE.get().create(level);if(mob==null)return null;
  mob.owner=owner;mob.moveTo(Ragling.SPOT.x,Ragling.SPOT.y,Ragling.SPOT.z,-90,0);
  mob.setCustomName(Component.literal("Катушечник"));mob.state("ready");
  if(!level.noCollision(mob))return null;
  return level.addFreshEntity(mob)?mob:null;
 }
 private static void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("threader_trial")
   .requires(c->Theatre.world!=null&&c.getLevel()==Theatre.world)
   .executes(c->{
    if(!(c.getSource().getEntity() instanceof ServerPlayer p)||!TrialKit.valid(p)||!TrialKit.available(p))return 0;
    if(!TrialKit.prepare(p))return 0;
    var mob=spawn(Theatre.world,p.getUUID());
    if(mob==null){p.sendSystemMessage(Component.literal("Точка появления занята."));return 0;}
    TrialKit.grant(p);
    Theatre.LOG.info("THREADER_TRIAL_BEGIN entity={}",mob.getId());
    p.sendSystemMessage(Component.literal("Катушечник в комнате. Уходи вбок, когда он натягивает нить."));
    return Command.SINGLE_SUCCESS;
   }).then(Commands.literal("probe").requires(q->q.getEntity()==null&&q.hasPermission(4)).executes(c->{
    var mob=spawn(Theatre.world,null);if(mob==null)return 0;
    boolean ok=AttackStride.probe(mob,AttackStrideRules.Move.THREAD,ThreaderRules.LOCK,ThreaderRules.CONTACT,ThreaderRules.DONE)&&mob.getMaxHealth()==14&&mob.activeClip().equals("ready");
    mob.discard();if(ok)Theatre.LOG.info("THREADER_TRIAL_PROBE_OK registry+spawn+health+discard");return ok?1:0;
   })));
 }
 private void halt(){getNavigation().stop();var v=getDeltaMovement();setDeltaMovement(0,v.y,0);}
 private void aim(Vec3 d){
  if(d.horizontalDistanceSqr()<.001)return;
  float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));float v=Mth.approachDegrees(getYRot(),yaw,24);
  setYRot(v);setYBodyRot(v);setYHeadRot(v);
 }
 private double lineClear(ServerLevel level,Vec3 start){
  var hit=level.clip(new ClipContext(start,start.add(direction.scale(ThreaderRules.REACH)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
  return hit.getType()==HitResult.Type.MISS?ThreaderRules.REACH:Math.max(0,start.distanceTo(hit.getLocation())-.13);
 }
 @Override public void tick(){
  if(dormant())return;
  super.tick();
  if(!(level() instanceof ServerLevel l)||!isAlive())return;
  if(slot==null&&!bounds().inflate(.2).contains(position())){discard();return;}
  if(groundwork.Integrated.freezes(l)){halt();state("idle");return;}
  if(returningStep(l))return;
  var target=pickTarget(l,owner);
  if(target==null||!eligible(target)){state("idle");halt();if(slot==null&&++absent>=60)discard();return;}
  absent=0;if(wait>0)wait--;
  var d=target.position().subtract(position());
  if("string_line".equals(activeClip())){
   int age=clipAge();halt();
   if(age<=ThreaderRules.LOCK){aim(d);direction=Vec3.directionFromRotation(0,getYRot());}
   AttackStride.move(this,AttackStrideRules.Move.THREAD,age,ThreaderRules.LOCK,ThreaderRules.CONTACT,ThreaderRules.DONE,d,direction);
   if(age==ThreaderRules.LOCK||ThreaderRules.contact(age)){
    var origin=position().add(0,.555,0);
    double clear=lineClear(l,origin);boolean warning=age==ThreaderRules.LOCK;
    if(warning)marked=new GroundCue(origin.x,origin.y,origin.z,direction.x,direction.z,clear);
    AttackFx.emit(l,warning?AttackFx.Kind.THREAD_CUE:AttackFx.Kind.THREAD_FLASH,origin,direction,clear);
    if(!warning){
     var v=target.position().add(0,.37,0).subtract(origin);
     boolean hit=marked.wire(target.getX(),target.getY()+.37,target.getZ())
         &&ThreaderRules.hit(v.x,v.y,v.z,direction.x,direction.z,clear);
     boolean damage=hit&&target.hurt(damageSources().mobAttack(this),ThreaderRules.DAMAGE);
     l.playSound(null,blockPosition(),SoundEvents.TRIPWIRE_CLICK_ON,SoundSource.HOSTILE,.85f,.72f);
     Theatre.LOG.info("THREADER_TRIAL_CONTACT tick={} geometric={} damage={} clear={}",age,hit,damage,clear);
    }
   }
   if(age>ThreaderRules.CONTACT+2)aim(d);
   if(age>=ThreaderRules.DONE){wait=18;follow(target,d,d.horizontalDistanceSqr());}
   return;
  }
  if("hurt".equals(activeClip())&&clipAge()<7){halt();aim(d);return;}
  double r=d.horizontalDistanceSqr();
  if(wait==0&&onGround()&&r<=ThreaderRules.REACH*ThreaderRules.REACH&&r>.08&&Math.abs(d.y)<.8&&hasLineOfSight(target)&&windup(target,ThreaderRules.CONTACT,true)){
   direction=new Vec3(d.x,0,d.z).normalize();halt();aim(d);marked=GroundCue.EMPTY;state("string_line");
   Foley.REEL.at(l,blockPosition(),.7f,.98f);return;
  }
  follow(target,d,r);
 }
 private void follow(ServerPlayer target,Vec3 d,double r){
  if(r>2.65*2.65||!hasLineOfSight(target)){
   if(!"walk".equals(activeClip())||tickCount%5==0)getNavigation().moveTo(target,.94);
   aim(d);state("walk");
  }else{halt();aim(d);state("idle");}
 }
 @Override public boolean hurt(DamageSource source,float amount){
  if(!(source.getEntity() instanceof ServerPlayer p)||!accepts(p,owner))return false;
  boolean ok=super.hurt(source,amount);
  if(ok&&isAlive()&&!"string_line".equals(activeClip())){state("hurt");wait=Math.max(wait,7);}
  return ok;
 }
 @Override public void die(DamageSource source){state("collapse");super.die(source);Theatre.LOG.info("THREADER_TRIAL_DEFEATED");}
}