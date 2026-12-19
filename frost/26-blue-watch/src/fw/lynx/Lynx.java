package fw.lynx;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class Lynx extends PathfinderMob implements GeoEntity {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frostlynx");
 public static final DeferredHolder<EntityType<?>,EntityType<Lynx>> TYPE=TYPES.register("lamplighter",
  ()->EntityType.Builder.<Lynx>of(Lynx::new,MobCategory.MISC).sized(.94f,2.76f).noSave()
       .clientTrackingRange(10).updateInterval(1).build("frostlynx:lamplighter"));
 static void register(IEventBus mod){
  TYPES.register(mod);
  mod.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes()
    .add(Attributes.MAX_HEALTH,108).add(Attributes.MOVEMENT_SPEED,.245).add(Attributes.KNOCKBACK_RESISTANCE,1)
    .add(Attributes.ATTACK_DAMAGE,9).add(Attributes.FOLLOW_RANGE,24).build()));
 }
 private static <T> EntityDataAccessor<T> field(EntityDataSerializer<T> d){return SynchedEntityData.defineId(Lynx.class,d);}
 private static final EntityDataAccessor<String> ACTION=field(EntityDataSerializers.STRING);
 private static final EntityDataAccessor<Integer> TICKS=field(EntityDataSerializers.INT);
 private static final EntityDataAccessor<Float> X=field(EntityDataSerializers.FLOAT),Y=field(EntityDataSerializers.FLOAT),Z=field(EntityDataSerializers.FLOAT),FACING=field(EntityDataSerializers.FLOAT);
 private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
 private final ServerBossEvent bar=new ServerBossEvent(Component.literal(Watch.TITLE),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
 private final Set<UUID> struck=new HashSet<>();
 private int clock,absent,combo,snagWait,jumpWait,grace,flinch;
 private boolean engaged,staggered;
 private String intent="";
 private UUID winner;
 public Lynx(EntityType<? extends Lynx> type,Level level){
  super(type,level);setNoAi(true);setNoGravity(true);setPersistenceRequired();xpReward=0;
 }
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
  super.defineSynchedData(b);b.define(ACTION,"idle");b.define(TICKS,0);b.define(X,0f);b.define(Y,0f);b.define(Z,0f);b.define(FACING,0f);
 }
 public String clip(){return entityData.get(ACTION);}
 public int clipTicks(){return entityData.get(TICKS);}
 public Vec3 attackOrigin(){return new Vec3(entityData.get(X),entityData.get(Y),entityData.get(Z));}
 public static Vec3 vaultOffset(double sec){return Flight.offset(sec);}
 @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
 @Override public void registerControllers(AnimatableManager.ControllerRegistrar reg){
  Map<String,RawAnimation> poses=new HashMap<>();
  reg.add(new AnimationController<Lynx>(this,"lynx",0,state->state.setAndContinue(poses.computeIfAbsent(clip(),id->{
   String a="animation.lynx_lamplighter."+id;
   return switch(id){case "idle","walk","run","stun" -> RawAnimation.begin().thenLoop(a);default -> RawAnimation.begin().thenPlayAndHold(a);};
  }))));
 }
 @Override public boolean isPushable(){return false;}
 @Override protected void doPush(Entity other){}
 @Override public void push(double x,double y,double z){}
 @Override public boolean removeWhenFarAway(double dist){return false;}
 @Override public void remove(RemovalReason r){bar.removeAllPlayers();super.remove(r);}
 @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
 private void look(float yaw){
  setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);entityData.set(FACING,yaw);
 }
 private void aim(Vec3 target){look((float)Math.toDegrees(Math.atan2(getX()-target.x,target.z-getZ())));}
 private void begin(String action){
  clock=0;struck.clear();entityData.set(TICKS,0);
  entityData.set(X,(float)getX());entityData.set(Y,(float)getY());entityData.set(Z,(float)getZ());
  entityData.set(ACTION,action);
  if(Watch.debug&&!action.equals("idle"))Watch.LOG.info("LYNX action={} at={} yaw={}",action,position(),getYRot());
 }
 private void sound(SoundEvent se,float pitch){level().playSound(null,getX(),getY()+1,getZ(),se,SoundSource.HOSTILE,.82f,pitch);}
 private void tell(String text){for(ServerPlayer p:bar.getPlayers())p.displayClientMessage(Component.literal(text),true);}
 private boolean mobile(){return switch(clip()){case "idle","walk","run","start_run","stop_run","start_walk","stop_walk"->true;default->false;};}
 private boolean eligible(ServerPlayer p){return p.level()==level()&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&groundwork.Integrated.questAvailable(p)&&Watch.inHall(p.position());}
 @Override public boolean hurt(DamageSource source,float dmg){
  if(level().isClientSide||Watch.journal==null||Watch.journal.finished()||winner!=null||!(source.getEntity() instanceof ServerPlayer p)||!eligible(p))return false;
  boolean exposed=clip().equals("snag")&&clock>=11&&clock<42;
  if(!super.hurt(source,dmg*(exposed?1.5f:1f)))return false;
  if(winner!=null)return true;
  if(Watch.debug)Watch.LOG.info("LYNX health={} exposed={}",getHealth(),exposed);
  // Contact range always gets a response. Only a distant hit may stagger the approach.
  if(mobile()&&engaged&&flinch<=0&&distanceToSqr(p)>4*4){flinch=65;begin("hit");}
  return true;
 }
 @Override public void die(DamageSource src){
  // The terminal state is persisted before handing out a single prize.
  if(winner!=null)return;
  if(src.getEntity() instanceof ServerPlayer p&&eligible(p)){
   boolean practice=Watch.journal.rematch();winner=p.getUUID();setHealth(1);Watch.win(winner);begin("defeat");
   bar.setProgress(0);tell(practice?"§bРеванш выигран · заначка уже получена":"§bСиний дозор · Рысь отступает");sound(SoundEvents.AMETHYST_BLOCK_CHIME,.64f);
  }else super.die(src);
 }
 private Vec3 world(Vec3 local){return attackOrigin().add(local.yRot(-entityData.get(FACING)*Mth.DEG_TO_RAD));}
 private void attack(List<ServerPlayer> players,String kind){
  for(ServerPlayer p:players){
   Vec3 v=p.position().subtract(attackOrigin()).yRot(entityData.get(FACING)*Mth.DEG_TO_RAD);
   if(!Combat.inside(kind,v.x,v.y,v.z)||!struck.add(p.getUUID()))continue;
   float before=p.getHealth();
   boolean dealt=p.hurt(damageSources().mobAttack(this),Combat.damage(kind));
   if(Watch.debug)Watch.LOG.info("LYNX hit={} applied={} distinct={} tick={} hp={} -> {} armor={} local={}",kind,dealt,struck.size(),clock,before,p.getHealth(),p.getArmorValue(),v);
  }
 }
 private void spark(ServerLevel l,Vec3 v){
  l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,v.x,v.y+.085,v.z,1,.005,.01,.005,.002);
 }
 private void act(ServerLevel l,List<ServerPlayer> players){
  int t=clock;String a=clip();
  if(Watch.debug&&t==Combat.off(a))Watch.LOG.info("LYNX end={} struck={} targets={}",a,struck.size(),players.size());
  switch(a){
   case "draw" -> {if(t==9)sound(SoundEvents.CHAIN_PLACE,.84f);if(t>=25)begin("idle");}
   case "hit" -> {if(t>=9)begin("idle");}
   case "stun_in" -> {if(t>=7)begin("stun");}
   case "stun" -> {if(t>=16)begin("recover");}
   case "recover" -> {if(t>=13)begin("idle");}
   case "arc","pendulum" -> {
    boolean arc=a.equals("arc");int warn=Combat.warn(a),active=Combat.active(a),off=Combat.off(a);
    if(t==warn){
     sound(SoundEvents.CHAIN_PLACE,arc?.87f:1.55f);
     tell(arc?"§bДуга · за спину, выйди из круга":"§bМаятник · шаг в сторону");
     for(int i=0;i<=16;i++){
      double u=i/16d,k=Combat.ARC_A+(Combat.ARC_B-Combat.ARC_A)*u;
      if(arc){
       spark(l,world(new Vec3(Combat.ARC_R*Math.sin(k),0,Combat.ARC_R*Math.cos(k))));
       double b=Combat.ARC_B+(Math.TAU+Combat.ARC_A-Combat.ARC_B)*u;
       if(i%2==0)spark(l,world(new Vec3(Combat.ARC_CORE*Math.sin(b),0,Combat.ARC_CORE*Math.cos(b))));
      }else{
       double z=u*Combat.LANE_END;
       for(int side:new int[]{-1,1})spark(l,world(new Vec3(z*Combat.LANE_SLOPE+side*Combat.LANE_HALF,0,z)));
      }
     }
    }
    if(t==active)sound(SoundEvents.PLAYER_ATTACK_SWEEP,.84f);
    if(t>=active&&t<off)attack(players,a);
    if(t>=Combat.end(a)){grace=3;begin("idle");}
   }
   case "vault" -> {
    setPos(world(vaultOffset(Combat.pose(a,t)/20d)));
    Vec3 goal=world(new Vec3(0,0,Combat.LAND_Z));
    if(t==2)sound(SoundEvents.CHAIN_PLACE,1.3f);
    if(t==Combat.warn(a)){
     tell("§bПерелёт · выйди из круга");sound(SoundEvents.AMETHYST_BLOCK_CHIME,1.85f);
     for(int i=0;i<32;i++)spark(l,goal.add(Math.sin(i*Math.PI/16)*Combat.LAND_R,0,Math.cos(i*Math.PI/16)*Combat.LAND_R));
    }
    if(t==Combat.active(a)){sound(SoundEvents.IRON_GOLEM_ATTACK,.84f);l.sendParticles(ParticleTypes.SNOWFLAKE,goal.x,goal.y+.1,goal.z,27,.84,.13,.84,.08);}
    if(t>=Combat.active(a)&&t<Combat.off(a))attack(players,a);
    if(t>=Combat.end(a)){grace=3;begin("idle");}
   }
   case "snag" -> {
    if(t==11){tell("§eЦепь застряла! §fКонтратака · ×1,5");sound(SoundEvents.CHAIN_BREAK,.7f);bar.setColor(BossEvent.BossBarColor.YELLOW);}
    if(t>=11&&t<42&&t%5==1)l.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX()+.62,getY()+2.58,getZ()+.49,5,.08,.08,.08,.05);
    if(t==42){sound(SoundEvents.CHAIN_PLACE,1.62f);bar.setColor(BossEvent.BossBarColor.BLUE);}
    if(t>=57){grace=4;begin("idle");}
   }
  }
 }
 private boolean travel(Vec3 goal,double speed){
  Vec3 gap=goal.subtract(position()).multiply(1,0,1);
  if(gap.length()<=speed){setPos(goal.x,Watch.base.getY(),goal.z);return true;}
  aim(goal);Vec3 q=position().add(gap.normalize().scale(speed));
  setPos(Mth.clamp(q.x,Watch.base.getX()+.68,Watch.base.getX()+16.32),Watch.base.getY(),Mth.clamp(q.z,Watch.base.getZ()+.68,Watch.base.getZ()+14.32));
  boolean fast=speed>.13;
  if(!clip().endsWith("run")&&!clip().endsWith("walk"))begin(fast?"start_run":"start_walk");
  else if(clip().startsWith("start")&&clock>=5)begin(fast?"run":"walk");
  return false;
 }
 private void approach(ServerPlayer target){
  if(clip().startsWith("stop_")&&clock<2)return;
  if(getHealth()<=getMaxHealth()*.5&&!staggered){staggered=true;begin("stun_in");return;}
  if(grace>0){aim(target.position());return;}
  Vec3 foe=target.position();double x=foe.x-Watch.base.getX(),z=foe.z-Watch.base.getZ();
  Vec3 gap=foe.subtract(position()).multiply(1,0,1);double dist=gap.length();
  String wants=Combat.special(x,z,snagWait,dist<=Combat.ARC_CORE?1:jumpWait);
  if(!intent.isEmpty()&&!intent.equals(wants))intent="";
  if(intent.isEmpty())intent=wants;
  if(!intent.isEmpty()){
   boolean trap=intent.equals("snag"),north=intent.equals("A");
   Vec3 hook=trap?Watch.point(1.5,7):north?Watch.point(8,7.25):Watch.point(12,7.75);
   if(travel(hook,.255)){
    look(north?180:0);
    if(trap){snagWait=290;begin("snag");}
    else{jumpWait=170;begin("vault");}
    intent="";
   }
   return;
  }
  if(dist>3.1){
   Vec3 g=position().add(gap.normalize().scale(dist-2.65));travel(g,dist>4?.245:.185);return;
  }
  if(clip().equals("run")||clip().equals("walk")||clip().startsWith("start_")){
   begin(clip().endsWith("run")?"stop_run":"stop_walk");return;
  }
  // Never backpedal in a loop when both centres overlap. Lock facing once.
  if(dist>.01)aim(foe);
  boolean arc=dist<=1.55 || (combo++%2==0);
  begin(arc?"arc":"pendulum");
 }
 @Override public void tick(){
  setDeltaMovement(Vec3.ZERO);super.tick();
  if(level().isClientSide){setYRot(entityData.get(FACING));setYBodyRot(getYRot());setYHeadRot(getYRot());return;}
  if(!(level() instanceof ServerLevel l)||Watch.base==null){discard();return;}
  if(groundwork.Integrated.freezes(l)){bar.removeAllPlayers();return;}
  look(entityData.get(FACING));entityData.set(TICKS,++clock);snagWait--;jumpWait--;grace--;flinch--;
  if(winner!=null){if(clock>=33)discard();return;}
  if(Watch.journal.finished()){discard();return;}
  List<ServerPlayer> players=l.players().stream().filter(this::eligible).sorted(Comparator.comparingDouble(p->p.distanceToSqr(this))).toList();
  for(ServerPlayer p:List.copyOf(bar.getPlayers()))if(!players.contains(p))bar.removePlayer(p);
  for(ServerPlayer p:players)if(!bar.getPlayers().contains(p))bar.addPlayer(p);
  bar.setProgress(Mth.clamp(getHealth()/getMaxHealth(),0,1));
  if(!mobile()){act(l,players);return;}
  if(players.isEmpty()){
   if(!engaged)return;
   if(++absent<45)return;
   if(travel(Watch.point(10,7.5),.135)){
    engaged=false;staggered=false;setHealth(getMaxHealth());begin("idle");look(0);jumpWait=snagWait=0;intent="";
   }
   return;
  }
  absent=0;
  if(!engaged){engaged=true;aim(players.getFirst().position());begin("draw");if(Watch.journal.rematch())tell("§bРеванш · без второй заначки");return;}
  approach(players.getFirst());
 }
}
