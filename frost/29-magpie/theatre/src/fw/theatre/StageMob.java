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

public final class StageMob extends RoomActor {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frosttheatre");
 static final DeferredHolder<EntityType<?>,EntityType<StageMob>> PROMPTER=reg("prompter_trial",1.005f,1.35f);
 static final DeferredHolder<EntityType<?>,EntityType<StageMob>> CURTAIN=reg("curtain_trial",1.09f,3.32f);
 private static final EntityDataAccessor<String> CLIP=SynchedEntityData.defineId(StageMob.class,EntityDataSerializers.STRING);
 private static final EntityDataAccessor<Integer> START=SynchedEntityData.defineId(StageMob.class,EntityDataSerializers.INT);
 private UUID owner;
 int wait,absent;
 private boolean didHit;
 private Vec3 direction=Vec3.ZERO, origin=Vec3.ZERO;
 private GroundCue marked=GroundCue.EMPTY;
 private static DeferredHolder<EntityType<?>,EntityType<StageMob>> reg(String id,float w,float h){
  return TYPES.register(id,()->EntityType.Builder.<StageMob>of(StageMob::new,MobCategory.MISC).sized(w,h).noSave().clientTrackingRange(5).updateInterval(1).build("frosttheatre:"+id));
 }
 private static net.minecraft.world.entity.ai.attributes.AttributeSupplier attrs(double hp,double speed,float damage){
  return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,hp).add(Attributes.MOVEMENT_SPEED,speed).add(Attributes.KNOCKBACK_RESISTANCE,.22).add(Attributes.FOLLOW_RANGE,10).add(Attributes.ATTACK_DAMAGE,damage).build();
 }
 static void register(IEventBus mod){
  TYPES.register(mod);
  mod.addListener((EntityAttributeCreationEvent e)->{e.put(PROMPTER.get(),attrs(16,.20,StageMobRules.HORN_DAMAGE));e.put(CURTAIN.get(),attrs(20,.29,StageMobRules.SWEEP_DAMAGE));});
 }
 public StageMob(EntityType<? extends StageMob> type,Level l){super(type,l);setPersistenceRequired();xpReward=0;}
 private boolean horn(){return getType()==PROMPTER.get();}
 private String chosen(){return horn()?"sound_cone":"curtain_snap";}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(CLIP,"idle");b.define(START,0);}
 String activeClip(){return entityData.get(CLIP);}
 int clipAge(){return Math.max(0,(int)level().getGameTime()-entityData.get(START));}
 void state(String name){if(name.equals(activeClip()))return;entityData.set(START,(int)level().getGameTime());entityData.set(CLIP,name);}
 boolean trialOwner(UUID id){return id.equals(owner);}
 private static String label(boolean h){return h?"Суфлёр":"Занавесник";}
 private static String tag(boolean h){return h?"PROMPTER":"CURTAIN";}
 private static StageMob spawn(ServerLevel level,UUID owner,boolean horn){
  if(!level.hasChunkAt(BlockPos.containing(Ragling.SPOT)))return null;
  var mob=(horn?PROMPTER:CURTAIN).get().create(level);if(mob==null)return null;
  mob.owner=owner;mob.moveTo(Ragling.SPOT.x,Ragling.SPOT.y,Ragling.SPOT.z,-90,0);
  mob.setCustomName(Component.literal(label(horn)));mob.state("ready");
  if(!level.noCollision(mob))return null;
  return level.addFreshEntity(mob)?mob:null;
 }
 private static void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(command("prompter_trial",true));
  e.getDispatcher().register(command("curtain_trial",false));
 }
 private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> command(String name,boolean horn){
  return Commands.literal(name).requires(c->Theatre.world!=null&&c.getLevel()==Theatre.world)
   .executes(c->{
    if(!(c.getSource().getEntity() instanceof ServerPlayer p)||!TrialKit.valid(p)||!TrialKit.available(p))return 0;
    if(!TrialKit.prepare(p))return 0;
    var mob=spawn(Theatre.world,p.getUUID(),horn);
    if(mob==null){p.sendSystemMessage(Component.literal("Точка появления занята."));return 0;}
    TrialKit.grant(p);
    Theatre.LOG.info("{}_TRIAL_BEGIN entity={}",tag(horn),mob.getId());
    p.sendSystemMessage(Component.literal(horn?"Суфлёр в комнате. Уходи в сторону, пока заряжается рупор.":"Занавесник в комнате. Отступи на замахе, бей, когда открываются стежки."));
    return Command.SINGLE_SUCCESS;
   }).then(Commands.literal("probe").requires(q->q.getEntity()==null&&q.hasPermission(4)).executes(c->{
    var mob=spawn(Theatre.world,null,horn);if(mob==null)return 0;
    boolean ok=(horn?AttackStride.probe(mob,AttackStrideRules.Move.HORN,StageMobRules.HORN_LOCK,StageMobRules.HORN_START,StageMobRules.HORN_DONE):AttackStride.probe(mob,AttackStrideRules.Move.CURTAIN,StageMobRules.SWEEP_LOCK,StageMobRules.SWEEP_HIT,StageMobRules.SWEEP_DONE))&&mob.getMaxHealth()==(horn?16:20)&&mob.activeClip().equals("ready");
    mob.discard();if(ok&&AttackFx.ready())Theatre.LOG.info("{}_TRIAL_PROBE_OK registry+spawn+health+discard+six-custom-vfx",tag(horn));return ok?1:0;
   }));
 }
 private void halt(){getNavigation().stop();var v=getDeltaMovement();setDeltaMovement(0,v.y,0);}
 private void aim(Vec3 d){
  if(d.horizontalDistanceSqr()<.001)return;
  float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));float v=Mth.approachDegrees(getYRot(),yaw,24);
  setYRot(v);setYBodyRot(v);setYHeadRot(v);
 }
 private Vec3 forward(){return Vec3.directionFromRotation(0,getYRot());}
 private boolean clear(ServerLevel l,Vec3 from,Vec3 to){return l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;}
 private Vec3 hornOrigin(){return position().add(0,.9825,0).add(direction.scale(.46));}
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
  var d=target.position().subtract(position());boolean h=horn();
  if(chosen().equals(activeClip())){
   int age=clipAge(),lock=h?(slot==null?StageMobRules.HORN_LOCK:StageMobRules.HORN_CUE):StageMobRules.SWEEP_LOCK;
   halt();
   if(age<=lock){aim(d);direction=forward();}
   if(age>(h?StageMobRules.HORN_START+8:StageMobRules.SWEEP_HIT+2))aim(d);
   AttackStride.move(this,h?AttackStrideRules.Move.HORN:AttackStrideRules.Move.CURTAIN,age,lock,
    h?StageMobRules.HORN_START:StageMobRules.SWEEP_HIT,h?StageMobRules.HORN_DONE:StageMobRules.SWEEP_DONE,d,direction);
   if(slot!=null&&age==lock){
    Vec3 root=position().add(0,.084,0).add(direction.scale(h?.46:0));
    double reach=h?StageMobRules.HORN_REACH:StageMobRules.SWEEP_REACH;
    var source=h?hornOrigin():position();
    var eye=h?source:root.add(0,.54,0);
    var edge=l.clip(new ClipContext(eye,eye.add(direction.scale(reach)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
    if(edge.getType()!=HitResult.Type.MISS)reach=Math.min(reach,eye.distanceTo(edge.getLocation()));
    marked=new GroundCue(source.x,source.y,source.z,direction.x,direction.z,reach);
    if(reach>.35)AttackFx.emit(l,h?AttackFx.Kind.ECHO_AIM:AttackFx.Kind.FAN_AIM,root,direction,reach);
   }
   if(h){
    if(age==StageMobRules.HORN_START){
     origin=hornOrigin();
     AttackFx.emit(l,AttackFx.Kind.HORN_WAVE,origin,direction,StageMobRules.HORN_REACH);
     l.playSound(null,blockPosition(),SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(),SoundSource.HOSTILE,1f,.84f);
    }
    if(age>=StageMobRules.HORN_START&&age<=StageMobRules.HORN_START+12){
     var aimPoint=target.position().add(0,.72,0);var v=aimPoint.subtract(origin);
     double f=v.x*direction.x+v.z*direction.z,side=v.x*direction.z-v.z*direction.x;
     if(!didHit&&(slot==null||marked.echo(aimPoint.x,aimPoint.y,aimPoint.z))
          &&StageMobRules.wave(f,side,v.y,age,clear(l,origin,aimPoint))){
      didHit=true;
      boolean landed=target.hurt(damageSources().mobAttack(this),StageMobRules.HORN_DAMAGE);
      if(landed){target.push(direction.x*.43,.08,direction.z*.43);target.hurtMarked=true;}
      Theatre.LOG.info("PROMPTER_TRIAL_CONTACT tick={} damage={}",age,landed);
     }
    }
   }else if(age==StageMobRules.SWEEP_HIT){
    AttackFx.emit(l,AttackFx.Kind.CURTAIN,position(),direction,StageMobRules.SWEEP_REACH);
    var cut=target.position().subtract(position());
    boolean permitted=slot==null||marked.fan(target.getX(),target.getY(),target.getZ());
    boolean hit=permitted&&StageMobRules.sweep(cut.x,cut.y,cut.z,direction.x,direction.z,hasLineOfSight(target));
    boolean landed=hit&&target.hurt(damageSources().mobAttack(this),StageMobRules.SWEEP_DAMAGE);
    didHit=hit;
    l.playSound(null,blockPosition(),SoundEvents.WOOL_BREAK,SoundSource.HOSTILE,1f,.61f);
    Theatre.LOG.info("CURTAIN_TRIAL_CONTACT tick={} geometric={} damage={}",age,hit,landed);
   }
   if(age>=(h?StageMobRules.HORN_DONE:StageMobRules.SWEEP_DONE)){wait=(h?19:12)+(slot!=null&&!didHit?5:0);follow(target,d,h);}
   return;
  }
  if("hurt".equals(activeClip())&&clipAge()<8){halt();aim(d);return;}
  double r=d.horizontalDistanceSqr(),range=h?StageMobRules.HORN_REACH:StageMobRules.SWEEP_REACH;
  if(wait==0&&onGround()&&r<=range*range&&Math.abs(d.y)<.8&&hasLineOfSight(target)&&
     windup(target,h?StageMobRules.HORN_START+(int)Math.ceil(Math.sqrt(r)/StageMobRules.STEP)-1:StageMobRules.SWEEP_HIT,true)){
   halt();aim(d);direction=forward();didHit=false;marked=GroundCue.EMPTY;state(chosen());
   (h?Foley.BREATH:Foley.VELVET).at(l,blockPosition(),h?.65f:.72f,h?1.06f:.92f);return;
  }
  follow(target,d,h);
 }
 private void follow(ServerPlayer target,Vec3 d,boolean h){
  if(d.horizontalDistanceSqr()>(h?2.45*2.45:1.04*1.04)||!hasLineOfSight(target)){
   if(!"walk".equals(activeClip())||tickCount%5==0)getNavigation().moveTo(target,h?.92:1.1);
   aim(d);state("walk");
  }else{halt();aim(d);state("idle");}
 }
 @Override public boolean hurt(DamageSource source,float amount){
  if(!(source.getEntity() instanceof ServerPlayer p)||!accepts(p,owner))return false;
  boolean attacking=chosen().equals(activeClip());
  if(!horn()&&attacking&&StageMobRules.open(clipAge()))amount*=1.35f;
  boolean ok=super.hurt(source,amount);
  if(ok&&isAlive()&&!attacking){state("hurt");wait=Math.max(wait,8);}
  return ok;
 }
 @Override public void die(DamageSource source){state("collapse");super.die(source);Theatre.LOG.info("{}_TRIAL_DEFEATED",tag(horn()));}
}