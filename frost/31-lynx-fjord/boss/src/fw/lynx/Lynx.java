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

public final class Lynx extends PathfinderMob implements GeoEntity,fw.trials.Guarded {
 private final fw.trials.Participation shares=new fw.trials.Participation();
 private UUID chargeTarget;
 final Footfall stride=new Footfall();
 int locks(){return clip().equals("broken")?3:entityData.get(LOCKS);}
 private int failedLaunch;
 private UUID windup;
 @Override public void blockedBy(ServerPlayer p){
  if(eligible(p)&&engaged)shares.assist(p.getUUID(),level().getGameTime());
 }
 @Override protected void actuallyHurt(DamageSource source,float dmg){
  float before=getHealth();
  super.actuallyHurt(source,dmg);
  if(source.getEntity() instanceof ServerPlayer p&&eligible(p))
   shares.hit(p.getUUID(),before-getHealth(),level().getGameTime());
 }
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frostlynx");
 public static final DeferredHolder<EntityType<?>,EntityType<Lynx>> TYPE=TYPES.register("lamplighter",
  ()->EntityType.Builder.<Lynx>of(Lynx::new,MobCategory.MISC).sized(.94f,2.76f).noSave()
       .clientTrackingRange(10).updateInterval(1).build("frostlynx:lamplighter"));
 static void register(IEventBus mod){
  TYPES.register(mod);
  mod.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes()
    .add(Attributes.MAX_HEALTH,210).add(Attributes.MOVEMENT_SPEED,.245).add(Attributes.KNOCKBACK_RESISTANCE,1)
    .add(Attributes.ATTACK_DAMAGE,9).add(Attributes.FOLLOW_RANGE,24).build()));
 }
 private static <T> EntityDataAccessor<T> field(EntityDataSerializer<T> d){return SynchedEntityData.defineId(Lynx.class,d);}
 private static final EntityDataAccessor<String> ACTION=field(EntityDataSerializers.STRING);
 private static final EntityDataAccessor<Integer> LOCKS=field(EntityDataSerializers.INT);
 private static final EntityDataAccessor<Integer> TICKS=field(EntityDataSerializers.INT);
 private static final EntityDataAccessor<Float> X=field(EntityDataSerializers.FLOAT),Y=field(EntityDataSerializers.FLOAT),Z=field(EntityDataSerializers.FLOAT),FACING=field(EntityDataSerializers.FLOAT);
 private static final EntityDataAccessor<Float> REACH=field(EntityDataSerializers.FLOAT);
 private static final EntityDataAccessor<Float> BRAKE_AT=field(EntityDataSerializers.FLOAT);
 private int leapWait;
 private int rushWait,bellWait,braceWait,pressure,rhythm,chain,poise;
 private boolean punished;
 Night.Charge charge(){return new Night.Charge(entityData.get(REACH),entityData.get(BRAKE_AT));}
 private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
 private final ServerBossEvent bar=new ServerBossEvent(Component.literal(Watch.TITLE),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
 private final Set<UUID> struck=new HashSet<>();
 private int clock,absent,combo,jumpWait,grace,flinch;
 private boolean engaged,staggered;
 private String intent="";
 private static final EntityDataAccessor<Float> TX=field(EntityDataSerializers.FLOAT),TY=field(EntityDataSerializers.FLOAT),TZ=field(EntityDataSerializers.FLOAT);
 private static final EntityDataAccessor<Float> IX=field(EntityDataSerializers.FLOAT),IY=field(EntityDataSerializers.FLOAT),IZ=field(EntityDataSerializers.FLOAT);
 private static final EntityDataAccessor<Long> IT=field(EntityDataSerializers.LONG);
 public Vec3 impact(){return new Vec3(entityData.get(IX),entityData.get(IY),entityData.get(IZ));}
 public long impactTime(){return entityData.get(IT);}
 private int phase,sequence,cool,shots,passes,leg,mode;
 private Vec3 waypoint,takeoff;
 public Vec3 destination(){return new Vec3(entityData.get(TX),entityData.get(TY),entityData.get(TZ));}
 private void moveClip(String a,Vec3 v){
  entityData.set(TX,(float)v.x);entityData.set(TY,(float)v.y);entityData.set(TZ,(float)v.z);
  aim(v);begin(a);
 }
 private boolean room(Vec3 q){
  return !level().getBlockCollisions(this,getBoundingBox().move(q.subtract(position())).deflate(.0001)).iterator().hasNext();
 }
 private boolean pathOK(String a,Vec3 from,Vec3 to){
  for(int j=1;j<=128;j++)if(!room(Hunt.path(a,from,to,j*.25)))return false;
  return true;
 }
 private boolean jumpTo(String a,Vec3 end){
  if(pathOK(a,position(),end)){moveClip(a,end);return true;}
  for(int i=0;i<9;i++){
   Vec3 v=new Vec3(4105.5+(i%3-1)*11,72,-83.5+(i/3-1)*10);
   if(pathOK("relay",position(),v)&&pathOK(a,v,end)){
    waypoint=end;nextJump=a;moveClip("relay",v);return true;
   }
  }
  return false;
 }
 private String nextJump;
 private void resetGround(){
  chain=pressure=0;intent="";grace=3;begin("idle");
  bar.setColor(staggered?BossEvent.BossBarColor.PURPLE:BossEvent.BossBarColor.BLUE);
 }
 private boolean schedule(ServerPlayer target){
  int current=Hunt.phase(getHealth()/getMaxHealth());
  if(current>phase){
   phase=current;sequence=0;cool=0;
   bar.setName(Component.literal(Watch.TITLE+" · "+switch(phase){
    case 1->"Дальний дозор";case 2->"Большая охота";default->"Последний круг";}));
  }
  if(phase==0||--cool>0)return false;
  mode=switch(phase){case 1->sequence%2;case 2->sequence%2==0?2:1;default->sequence%2;};
  chain=0;intent="";shots=phase==3?2:3;passes=phase==3?3:2;leg=0;
  takeoff=position();
  boolean ok=mode==2?ambush(target):jumpTo("ascent",mode==0?Hunt.GALLERY:Hunt.TOWER);
  if(!ok){
   // Walk out from under the gallery before trying another jump.
   travel(new Vec3(4105.5,72,-83.5),.26);
   if(++failedLaunch>=28){
    // If even the detour is obstructed, keep fighting and retry at the
    // next opportunity. Never idle forever under an overhang.
    failedLaunch=0;cool=56;sequence++;intent="";begin("idle");
   }
   return true;
  }
  failedLaunch=0;sequence++;cool=phase==3?31:phase==2?40:48;
  sound(SoundEvents.PLAYER_ATTACK_SWEEP,.64f);return true;
 }
 private static final double[][] EDGES={{4105,-7},{4125,24},{4086,1},{4104,30},{4125,1},{4085,24},{4120,-7},{4091,30}};
 private int lastEdge=-1;
 private boolean ambush(ServerPlayer p){
  for(int j=0;j<EDGES.length;j++){
   int i=(leg*3+sequence+j)%EDGES.length;
   Vec3 v=new Vec3(EDGES[i][0]+.5,72,EDGES[i][1]-95.5);
   if(i==lastEdge||v.distanceToSqr(p.position())<64||v.distanceToSqr(position())<64)continue;
   if(jumpTo("flurry",v)){lastEdge=i;leg++;return true;}
  }
  return false;
 }
 private void lockRun(ServerPlayer p){
  Vec3 v=position(),d=p.position().subtract(v).multiply(1,0,1).normalize();
  double len=0;
  for(int j=1;j<=344;j++){
   Vec3 q=v.add(d.scale(j*.2));
   if(!clearDash(q))break;
   len=j*.2;
  }
  if(passes==1)len=Math.min(len,p.position().subtract(v).horizontalDistance()+3);
  if(len<2){d=new Vec3(4105.5,72,-83.5).subtract(v).normalize();len=0;
   for(int j=1;j<=100&&clearDash(v.add(d.scale(j*.2)));j++)len=j*.2;}
  moveClip("stalk",v.add(d.scale(len)));
  level().playSound(null,getX(),getY()+1,getZ(),SoundEvents.WOLF_GROWL,SoundSource.HOSTILE,4f,.65f);
 }
 private void dropOn(ServerPlayer p){
  Vec3 from=position();
  // Land on the approach side. The leap must threaten the target without
  // parking both centres at the same coordinate during the punish window.
  double approach=Math.atan2(from.z-p.getZ(),from.x-p.getX());
  for(int i=0;i<60;i++){
   double a=approach+i*2.4,r=i<8?1.64:Math.sqrt(i-6)*1.5;
   double x=p.getX()+r*Math.cos(a),z=p.getZ()+r*Math.sin(a);
   Vec3 q=new Vec3(x,support(x,z,.47),z);
   if(Arena.floor(Mth.floor(x),Mth.floor(z))&&room(q)&&pathOK("plunge",from,q)){
    moveClip("plunge",q);return;
   }
  }
  if(!jumpTo("plunge",new Vec3(4105.5,72,-83.5))){
   // Reverse the verified approach, even if the target has slipped under an overhang.
   moveClip("plunge",takeoff);
  }
 }
 private int spentBolts;
 private void fire(ServerPlayer p){
  spentBolts=0;
  moveClip("volley",p.position().add(0,.92,0));
 }
 Vec3 stopAtWall(Vec3 from,Vec3 to){
  return level().clip(new net.minecraft.world.level.ClipContext(from,to,
    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this)).getLocation();
 }
 private void harm(ServerPlayer p,String a,int amount){
  boolean hit=p.hurt(damageSources().mobAttack(this),amount);
  if(Watch.debug)Watch.LOG.info("KEEP hit={} applied={} t={} hp={}",a,hit,clock,p.getHealth());
 }
 private void hunt(ServerLevel l,List<ServerPlayer> players,String a,int t){
  if(players.isEmpty()){clock--;return;}
  ServerPlayer p=players.getFirst();
  Vec3 o=attackOrigin(),v=destination();
  if(Hunt.flying(a)){
   Vec3 q=Hunt.path(a,o,v,t);
   setPos(q);
   if(t==4)sound(SoundEvents.PLAYER_ATTACK_SWEEP,.68f);
   if(t<Hunt.LEAP)return;
   if(a.equals("relay")){moveClip(nextJump,waypoint);return;}
   if(a.equals("ascent")){
    takeoff=o;
    if(mode==0)fire(p);else{rings.forEach(Set::clear);aim(new Vec3(4122.5,92,-63.6));begin("toll");}
   }else if(a.equals("flurry"))lockRun(p);
   else{
    sound(SoundEvents.IRON_GOLEM_ATTACK,.7f);

    for(var u:players)if(u.position().subtract(v).horizontalDistance()<=Hunt.RADIUS&&hasLineOfSight(u)
      &&u.getY()-support(u.getX(),u.getZ(),.29)<1.1)harm(u,a,12);
    begin("exhaust");
   }
   return;
  }
  switch(a){
   case "volley" -> {
    if(t==1)l.playSound(null,getX(),getY()+1,getZ(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.HOSTILE,3.8f,1.25f);
    if(t==Hunt.CAST){sound(SoundEvents.ARROW_SHOOT,1.48f);sound(SoundEvents.GLASS_BREAK,1.82f);}
    if(t>Hunt.CAST&&t<=Hunt.HIT){
     for(int lane=-1;lane<=1;lane++){
     int bit=1<<(lane+1);
     if((spentBolts&bit)!=0)continue;
     Vec3 b=Hunt.bolt(o,v,t-1,lane),end=Hunt.bolt(o,v,t,lane),e=stopAtWall(b,end);
     if(e.distanceToSqr(end)>1e-8)spentBolts|=bit;
     ServerPlayer first=null;double best=Double.MAX_VALUE;
     for(var u:players){
      var box=u.getBoundingBox().inflate(.18);
      var pt=box.contains(b)?Optional.of(b):box.clip(b,e);
      if(pt.isPresent()&&pt.get().distanceToSqr(b)<best&&hasLineOfSight(u)){
       first=u;best=pt.get().distanceToSqr(b);
      }
     }
     if(first!=null){
      spentBolts|=bit;
      if(!struck.add(first.getUUID()))continue;
      if(first.hurt(damageSources().mobAttack(this),10)){
       lusterAt(l,b.add(e.subtract(b).normalize().scale(Math.sqrt(best))));
       l.playSound(null,first.getX(),first.getY()+.8,first.getZ(),SoundEvents.GLASS_BREAK,SoundSource.HOSTILE,.58f,1.35f);
      }
      if(Watch.debug)Watch.LOG.info("KEEP bolt contact hp={}",first.getHealth());
     }
     }
    }
    if(t>=Hunt.HIT+2){if(--shots>0){begin("draw_ice");}else dropOn(p);}
   }
   case "draw_ice" -> {
    // At least the full draw clip between casts. Alternate targets in a
    // party before the tell, never after the projectile locks.
    if(t>=5)fire(players.get(Math.floorMod(shots,players.size())));
   }
   case "toll" -> {
    for(int i=0;i<3;i++){
     double r=Hunt.wave(t,i);
     if(r==0){l.playSound(null,getX(),getY(),getZ(),SoundEvents.BELL_BLOCK,SoundSource.HOSTILE,5f,.66f+i*.17f);
      lusterAt(l,new Vec3(4122.5,92,-65));}
     if(r<0||r>65)continue;
     for(var u:players){
      double gap=u.position().subtract(o).horizontalDistance();
      if(gap>r||!rings.get(i).add(u.getUUID()))continue;
      if(u.getY()-support(u.getX(),u.getZ(),.29)<.56)harm(u,a,9);
      else if(Watch.debug)Watch.LOG.info("KEEP jumped wave {}",i);
     }
    }
    if(t>=135)dropOn(p);
   }
   case "stalk" -> {if(t==Hunt.LOCK){sound(SoundEvents.PLAYER_ATTACK_SWEEP,.61f);moveClip("pounce",v);}}
   case "pounce" -> {
    Vec3 q=Hunt.path(a,o,v,t),prev=position();
    setPos(q);
    Vec3 dir=q.subtract(prev);double len=dir.lengthSqr();
    for(var u:players){
     Vec3 near=prev.add(dir.scale(Math.clamp(u.position().subtract(prev).dot(dir)/Math.max(len,1e-8),0,1)));
     if(u.position().subtract(near).horizontalDistance()<=Hunt.WIDTH&&u.getY()<q.y+1.6&&hasLineOfSight(u)&&struck.add(u.getUUID()))harm(u,a,11);
    }
    if(t>=Hunt.CROSS-Hunt.LOCK){
     if(--passes>0&&ambush(p))return;
     begin("exhaust");
    }
   }
   case "exhaust" -> {
    if(t==1){bar.setColor(BossEvent.BossBarColor.YELLOW);sound(SoundEvents.CHAIN_BREAK,.63f);}
    if(t%6==0)luster(l,4);
    if(t>=29){
     if(phase==3&&mode!=2){
      mode=2;bar.setColor(BossEvent.BossBarColor.PURPLE);
      if(ambush(p))return;
     }
     resetGround();
    }
   }
  }
 }
 private final List<Set<UUID>> rings=List.of(new HashSet<>(),new HashSet<>(),new HashSet<>());
 private void lusterAt(ServerLevel l,Vec3 v){
  entityData.set(IX,(float)v.x);entityData.set(IY,(float)v.y);entityData.set(IZ,(float)v.z);
  entityData.set(IT,l.getGameTime());
 }


 private UUID winner;
 public Lynx(EntityType<? extends Lynx> type,Level level){
  super(type,level);setNoAi(true);setNoGravity(true);setPersistenceRequired();xpReward=0;
 }
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
  super.defineSynchedData(b);b.define(LOCKS,0);b.define(IX,0f);b.define(IY,0f);b.define(IZ,0f);b.define(IT,-100L);b.define(TX,0f);b.define(TY,0f);b.define(TZ,0f);b.define(REACH,0f);b.define(BRAKE_AT,0f);b.define(ACTION,"idle");b.define(TICKS,0);b.define(X,0f);b.define(Y,0f);b.define(Z,0f);b.define(FACING,0f);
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
 // Plant the body on both sides. A skidding player must not end up inside
 // the coat during a counter. Travelling jumps and rushes keep their clear path.
 @Override public boolean canBeCollidedWith(){
  if(!isAlive())return false;
  String a=clip();
  if(Night.rush(a))return clipTicks()<=Night.RUN||clipTicks()>=Night.BRAKE||charge().stopped();
  return !Hunt.flying(a)&&!a.equals("stalk")&&!a.equals("pounce")&&!a.equals("vault")&&!a.equals("bound");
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
  clock=0;struck.clear();punished=false;entityData.set(TICKS,0);
  entityData.set(X,(float)getX());entityData.set(Y,(float)getY());entityData.set(Z,(float)getZ());
  entityData.set(ACTION,action);
  switch(action){
   case "rush","retrace","stalk" -> trace.PassAudio.tell(this,"rush",.86f);
   case "bell","toll" -> trace.PassAudio.tell(this,"gong",1.24f);
   case "broken","snag","exhaust" -> trace.PassAudio.tell(this,"release",.87f);
  }
  if(Watch.debug&&!action.equals("idle"))Watch.LOG.info("LYNX action={} at={} yaw={}",action,position(),getYRot());
 }
 private void sound(SoundEvent se,float pitch){level().playSound(null,getX(),getY()+1,getZ(),se,SoundSource.HOSTILE,.82f,pitch);}
 private boolean mobile(){return switch(clip()){case "idle","walk","run","start_run","stop_run","start_walk","stop_walk"->true;default->false;};}
 private boolean eligible(ServerPlayer p){return this==Watch.active&&p.level()==level()&&Watch.eligible(p);}
 @Override public boolean hurt(DamageSource source,float dmg){
  if(level().isClientSide||Watch.journal==null||Watch.journal.finished()||winner!=null||!(source.getEntity() instanceof ServerPlayer p)||!eligible(p)||!hasLineOfSight(p))return false;
  if(!engaged||dmg<=0)return false;
  if((clip().equals("flurry")&&clock>5&&clock<31)||(clip().equals("stalk")&&clock<18))return false;
  boolean close=distanceToSqr(p)<16&&source.getDirectEntity()==p;
  if(Night.guarding(clip(),clock)&&close){
   sound(SoundEvents.SHIELD_BLOCK,1.45f);begin("riposte");return false;
  }
  boolean exposed=Night.open(clip(),clock);
  boolean punish=Night.punish(clip(),clock);
  float factor=exposed?1.25f:(Night.special(clip())||Combat.active(clip())>=0)&&!punish?.58f:1f;
  if(!super.hurt(source,dmg*factor))return false;
  if(winner!=null)return true;
  if(Watch.debug)Watch.LOG.info("LYNX health={} exposed={}",getHealth(),exposed);
  if(close){
   pressure=Math.min(5,pressure+1);
   // One notch per distinct recovery, regardless of rapid clicks or party size.
   if(punish&&dmg>=4&&!punished&&!clip().startsWith("stun")&&!clip().equals("broken")&&!clip().equals("snag")){
    punished=true;
    if(++poise>=3){
     entityData.set(LOCKS,0);
     poise=pressure=chain=0;begin("broken");sound(SoundEvents.CHAIN_BREAK,.63f);return true;
    }
    entityData.set(LOCKS,poise);
    sound(SoundEvents.AMETHYST_BLOCK_CHIME,poise==1?.86f:1.26f);
    luster((ServerLevel)level(),poise*4);
   }
  }
  // Contact range always gets a response. Only a distant hit may stagger the approach.
  if(mobile()&&engaged&&Hunt.phase(getHealth()/getMaxHealth())==phase&&flinch<=0&&distanceToSqr(p)>4*4){flinch=90;begin("hit");}
  return true;
 }
 @Override public void die(DamageSource src){
  // The terminal state is persisted before handing out a single prize.
  if(winner!=null)return;
  if(src.getEntity() instanceof ServerPlayer p&&eligible(p)){
   winner=p.getUUID();setHealth(1);Watch.win(p,shares);begin("defeat");
   bar.setProgress(0);sound(SoundEvents.AMETHYST_BLOCK_CHIME,.64f);
  }else super.die(src);
 }
 private Vec3 world(Vec3 local){return attackOrigin().add(local.yRot(-entityData.get(FACING)*Mth.DEG_TO_RAD));}
 private void attack(List<ServerPlayer> players,String kind){
  for(ServerPlayer p:players){
   Vec3 v=p.position().subtract(attackOrigin()).yRot(entityData.get(FACING)*Mth.DEG_TO_RAD);
   // Height is relative to each combatant's own floor. E2 has two one-block dais.
   double height=p.getY()-support(p.getX(),p.getZ(),.295);
   if(!Combat.inside(kind,v.x,height,v.z)||!hasLineOfSight(p)||!struck.add(p.getUUID()))continue;
   float before=p.getHealth();
   boolean dealt=p.hurt(damageSources().mobAttack(this),Combat.damage(kind));
   if(Watch.debug)Watch.LOG.info("LYNX hit={} applied={} distinct={} tick={} hp={} -> {} armor={} local={}",kind,dealt,struck.size(),clock,before,p.getHealth(),p.getArmorValue(),v);
  }
 }
 private void luster(ServerLevel l,int n){
  l.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getY()+1.6,getZ(),n,.34,.34,.34,.055);
 }
 private boolean clearDash(Vec3 q){
  if(!Arena.floor(Mth.floor(q.x),Mth.floor(q.z))||Math.abs(support(q.x,q.z,.47)-q.y)>.05)return false;
  var body=getBoundingBox().move(q.subtract(position())).deflate(.0001);
  return !level().getBlockCollisions(this,body).iterator().hasNext();
 }
 private boolean bound(Vec3 foe){
  Vec3 line=foe.subtract(position()).multiply(1,0,1);
  if(line.lengthSqr()<.01)return false;
  Vec3 d=line.normalize();
  for(int j=1;j<=56;j++){
   Vec3 q=position().add(d.scale(-.1*j));
   if(!clearDash(q)||level().getBlockCollisions(this,getBoundingBox().move(q.subtract(position())).expandTowards(0,.81,0).deflate(.0001)).iterator().hasNext())return false;
  }
  aim(foe);chain=0;leapWait=staggered?96:138;begin("bound");return true;
 }
 private boolean launch(ServerPlayer pursuit){
  Vec3 foe=pursuit.position();
  Vec3 line=foe.subtract(position()).multiply(1,0,1);
  Vec3 d=line.normalize();int n=0;
  while(n<72&&clearDash(position().add(d.scale((n+1)*.1))))n++;
  // Leave room for the head and the lantern during the recoil. End the telegraph at
  // the same point as the physical charge even if the light is spent mid-attack.
  float len=n*.1f;
  Vec3 end=position().add(d.scale(len));
  int post=Night.lamp(end.x,end.z,d.x,d.z);
  if(post>=0){
   double gap=Math.hypot(Night.X[post]-end.x,Night.Z[post]-end.z);
   len-=(float)Math.max(0,1.71-gap);
  }
  len=(float)Night.stop(len,line.length(),post>=0);
  if(len<2.6||len+Night.TIP<line.length())return false;
  chargeTarget=pursuit.getUUID();
  aim(foe);entityData.set(REACH,len);entityData.set(BRAKE_AT,len);
  rushWait=staggered?48:64;chain=0;begin(staggered?"retrace":"rush");
  return true;
 }
 private void night(ServerLevel l,List<ServerPlayer> players,String a,int t){
  Night.Charge path=charge();
  boolean stopped=path.stopped();
  if(t==1){
   sound(switch(a){case "brace"->SoundEvents.SHIELD_BLOCK;case "bell"->SoundEvents.BELL_BLOCK;
    case "broken"->SoundEvents.CHAIN_BREAK;default->SoundEvents.CHAIN_PLACE;},
    switch(a){case "brace"->1.5f;case "bell"->.72f;case "rush","retrace"->.56f;default->1.1f;});
  }
  if(a.equals("bound")){
   Vec3 q=world(new Vec3(0,Night.lift(t),Night.back(t)));
   setPos(q);
   if(t==3)sound(SoundEvents.PLAYER_ATTACK_SWEEP,1.3f);
   if(t==14)l.sendParticles(ParticleTypes.SNOWFLAKE,getX(),getY()+.1,getZ(),12,.4,.06,.4,.02);
   if(t>=17){
    if(!players.isEmpty()&&hasLineOfSight(players.getFirst())&&distanceToSqr(players.getFirst())>2.25&&launch(players.getFirst()))return;
    begin("idle");
   }
   return;
  }
  if(Night.rush(a)){
   if(t==Night.RUN)sound(SoundEvents.PLAYER_ATTACK_SWEEP,.6f);
   if(t>Night.RUN&&t<=Night.BRAKE){
    if(!stopped){
     // The aiming line was locked before the windup. A player can sprint
     // several blocks towards us in that time. Brake at the first contact.
     double limit=path.limit();
     for(var p:players){
      Vec3 v=p.position().subtract(attackOrigin()).yRot(entityData.get(FACING)*Mth.DEG_TO_RAD);
      double end=path.contact(t,v.x,p.getY()-support(p.getX(),p.getZ(),.295),v.z);
      if(end<limit&&hasLineOfSight(p))limit=end;
     }
     if(limit<path.limit()){
      entityData.set(BRAKE_AT,(float)limit);path=charge();
      if(Watch.debug)Watch.LOG.info("LYNX contact brake {} -> {} at {}",path.range(),path.limit(),t);
     }
    }
    Vec3 q=world(new Vec3(0,0,path.at(t)));
    if(!clearDash(q)){begin("stop_run");grace=6;return;}
    setPos(q);
    if(!stopped&&t%2==0)l.sendParticles(ParticleTypes.SNOWFLAKE,getX(),getY()+.18,getZ(),4,.32,.11,.32,.025);
    if(t==Night.BRAKE){
     Vec3 d=world(new Vec3(0,0,1)).subtract(attackOrigin());
     int i=Night.lamp(getX(),getZ(),d.x,d.z);
     if(i>=0&&trace.Trace.spendLamp(l,Night.KEYS[i])){
      for(var guest:players)if(guest.getUUID().equals(chargeTarget))shares.assist(chargeTarget,l.getGameTime());
      l.sendParticles(ParticleTypes.ELECTRIC_SPARK,Night.X[i],Arena.Y+2.18,Night.Z[i],19,.23,.27,.23,.083);
      luster(l,26);sound(SoundEvents.GLASS_BREAK,.68f);begin("broken");pressure=0;return;
     }
    }
   }
   if(a.equals("retrace")&&t==Night.BRAKE+1)sound(SoundEvents.AMETHYST_BLOCK_CHIME,.53f);
  }
  if(a.equals("bell")&&t==Night.BELL+1)sound(SoundEvents.BELL_BLOCK,1.42f);
  if(a.equals("brace")&&t==5)luster(l,7);
  if(Night.open(a,t)){
   bar.setColor(BossEvent.BossBarColor.YELLOW);
   if(t%7==0)luster(l,3);
  }
  String part=Night.strike(a,t);
  if(!part.isEmpty()&&!(part.equals("rush")&&stopped)){
   if(!part.equals("rush")){
    struck.clear();
    sound(part.equals("spin")?SoundEvents.PLAYER_ATTACK_SWEEP:SoundEvents.IRON_GOLEM_ATTACK,part.equals("rim")?.7f:1.24f);
    luster(l,12);
   }
   for(var p:players){
    Vec3 v=p.position().subtract(attackOrigin()).yRot(entityData.get(FACING)*Mth.DEG_TO_RAD);
    double y=p.getY()-support(p.getX(),p.getZ(),.295);
    boolean inside=part.equals("rush")?path.touches(t,v.x,y,v.z):Night.inside(part,t,path.limit(),v.x,y,v.z);
    if(!inside||!hasLineOfSight(p)||!struck.add(p.getUUID()))continue;
    float before=p.getHealth();
    boolean hit=p.hurt(damageSources().mobAttack(this),Night.damage(part));
    if(Watch.debug)Watch.LOG.info("LYNX hit={} applied={} tick={} hp={} -> {}",part,hit,t,before,p.getHealth());
   }
  }
  if(t>=Night.end(a)){bar.setColor(staggered?BossEvent.BossBarColor.PURPLE:BossEvent.BossBarColor.BLUE);grace=2;begin("idle");}
 }
 private void act(ServerLevel l,List<ServerPlayer> players){
  int t=clock;String a=clip();
  if(Hunt.active(a)){hunt(l,players,a,t);return;}
  if(Night.special(a)){night(l,players,a,t);return;}
  if(Watch.debug&&t==Combat.off(a))Watch.LOG.info("LYNX end={} struck={} targets={}",a,struck.size(),players.size());
  switch(a){
   case "draw" -> {if(t==9)sound(SoundEvents.CHAIN_PLACE,.84f);if(t>=25)begin("idle");}
   case "hit" -> {if(t>=7)begin("idle");}
   case "stun_in" -> {if(t>=7)begin("stun");}
   case "stun" -> {if(t>=16)begin("recover");}
   case "recover" -> {if(t>=13)begin("idle");}
   case "arc","pendulum" -> {
    boolean arc=a.equals("arc");int warn=Combat.warn(a),active=Combat.active(a),off=Combat.off(a);
    // Reserve the initial target through wind-up. A second player
    // crossing in front cannot redirect a telegraphed strike.
    if(t==1)windup=players.isEmpty()?null:players.getFirst().getUUID();
    if(t<=4)for(var guest:players)if(guest.getUUID().equals(windup)){track(guest,9);break;}
    if(t==warn)sound(SoundEvents.CHAIN_PLACE,arc?.87f:1.55f);
    if(t==active)sound(SoundEvents.PLAYER_ATTACK_SWEEP,.84f);
    if(t>=active&&t<off)attack(players,a);
    if(chain>0&&t==23&&!players.isEmpty()){
     chain--;
     var target=players.getFirst();
     if(hasLineOfSight(target)&&distanceToSqr(target)<15){
      track(target,38);begin(arc?"pendulum":"arc");return;
     }
     if(hasLineOfSight(target)&&rushWait<=0&&launch(target))return;
    }
    if(t>=Combat.end(a)){grace=3;begin("idle");}
   }
   case "vault" -> {
    setPos(world(vaultOffset(Combat.pose(a,t)/20d)));
    Vec3 goal=world(new Vec3(0,0,Combat.LAND_Z));
    if(t==2)sound(SoundEvents.CHAIN_PLACE,1.3f);
    if(t==Combat.warn(a)){
     sound(SoundEvents.AMETHYST_BLOCK_CHIME,1.85f);

    }
    if(t==Combat.active(a)){sound(SoundEvents.IRON_GOLEM_ATTACK,.84f);}
    if(t>=Combat.active(a)&&t<Combat.off(a))attack(players,a);
    if(t>=Combat.end(a)){grace=3;begin("idle");}
   }
   case "snag" -> {
    if(t==11){sound(SoundEvents.CHAIN_BREAK,.7f);bar.setColor(BossEvent.BossBarColor.YELLOW);}
    if(t>=11&&t<42&&t%5==1)l.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX()-.49,getY()+2.58,getZ()+.62,5,.08,.08,.08,.05);
    if(t==42){sound(SoundEvents.CHAIN_PLACE,1.62f);bar.setColor(staggered?BossEvent.BossBarColor.PURPLE:BossEvent.BossBarColor.BLUE);}
    if(t>=57){grace=4;begin("idle");}
   }
  }
 }
 private double support(double x,double z,double r){
  AABB box=new AABB(x-r,Arena.Y,z-r,x+r,Arena.Y+1.001,z+r);
  double y=Arena.Y;
  for(var shape:level().getBlockCollisions(this,box)){
   double top=shape.max(net.minecraft.core.Direction.Axis.Y);
   if(top<=Arena.Y+1.001)y=Math.max(y,top);
  }
  return y;
 }
 private boolean stepToward(Vec3 q){
  if(!Arena.floor(Mth.floor(q.x),Mth.floor(q.z)))return false;
  double y=support(q.x,q.z,getBbWidth()*.5);
  var moved=getBoundingBox().move(q.x-getX(),y-getY(),q.z-getZ());
  if(level().getBlockCollisions(this,moved.deflate(.00001)).iterator().hasNext())return false;
  aim(q);setPos(q.x,y,q.z);return true;
 }
 private boolean travel(Vec3 goal,double speed){
  if(Pursuit.advance(getX(),getZ(),goal.x,goal.z,speed,
      (x,z)->stepToward(new Vec3(x,getY(),z))))return true;
  boolean fast=speed>.19;
  if(!clip().endsWith(fast?"run":"walk")||clip().startsWith("stop_"))begin(fast?"start_run":"start_walk");
  else if(clip().startsWith("start")&&clock>=5)begin(fast?"run":"walk");
  return false;
 }
 private void track(ServerPlayer p,float maxTurn){
  Vec3 gap=p.position().subtract(position());
  if(gap.horizontalDistanceSqr()<.01||!hasLineOfSight(p))return;
  float desired=(float)Math.toDegrees(Math.atan2(-gap.x,gap.z));
  look(Mth.approachDegrees(entityData.get(FACING),desired,maxTurn));
 }
 private void approach(ServerPlayer target){
  if(clip().startsWith("stop_")&&clock<2)return;
  if(schedule(target))return;
  if(getHealth()<=getMaxHealth()*.5&&!staggered){
   staggered=true;leapWait=0;chain=0;bellWait=110;bar.setColor(BossEvent.BossBarColor.PURPLE);
   begin("bell");return;
  }
  if(grace>0){aim(target.position());return;}
  Vec3 foe=target.position();double x=foe.x,z=foe.z;
  Vec3 gap=foe.subtract(position()).multiply(1,0,1);double dist=gap.length();
  if(dist<=3.32&&pressure<2&&leapWait<=0&&hasLineOfSight(target)&&bound(foe))return;
  if(dist>3.32&&dist<=7.85&&rushWait<=0&&hasLineOfSight(target)&&launch(target)){intent="";return;}
  // The old left post snag is now earned by baiting a charge at any lit lamp.
  String wants=Arena.special(x,z,1,dist<=Combat.ARC_CORE?1:jumpWait);
  if(!intent.isEmpty()&&!intent.equals(wants))intent="";
  if(intent.isEmpty())intent=wants;
  if(!intent.isEmpty()){
   boolean left=intent.equals("A");
   Vec3 hook=new Vec3(left?Arena.LEFT:Arena.RIGHT,Arena.Y,Arena.VAULT_START);
   if(travel(hook,.255)){
    look(0);
    if(level().getBlockCollisions(this,getBoundingBox().expandTowards(0,.96,Combat.LAND_Z).deflate(.0001)).iterator().hasNext()){
     jumpWait=40;intent="";return;
    }
    jumpWait=170;begin("vault");
    intent="";
   }
   return;
  }
  if(!hasLineOfSight(target)){travel(foe,.31);return;}
  if(dist>3.1){
   travel(foe,dist>4?(staggered?.321:.297):.157);return;
  }
  if(clip().equals("run")||clip().equals("walk")||clip().startsWith("start_")){
   begin(clip().endsWith("run")?"stop_run":"stop_walk");return;
  }
  // Never backpedal in a loop when both centres overlap. Lock facing once.
  if(dist>.01)aim(foe);
  if(braceWait<=0&&pressure>=2&&dist<2.9){
   braceWait=staggered?155:170;pressure=0;chain=0;begin("brace");return;
  }
  if(bellWait<=0&&rhythm>0&&rhythm%3==0){
   bellWait=staggered?100:145;rhythm++;chain=0;begin("bell");return;
  }
  boolean arc=dist<=1.55 || (combo++%2==0);
  // Alternate a single attack with a double. The last phase can extend a third strike.
  chain=phase>=3&&rhythm%3==1?2:staggered||rhythm%2==1?1:0;
  rhythm++;begin(arc?"arc":"pendulum");
 }
 @Override public void tick(){
  setDeltaMovement(Vec3.ZERO);super.tick();
  if(level().isClientSide){stride.advance(getX(),getZ(),entityData.get(FACING),clip());setYRot(entityData.get(FACING));setYBodyRot(getYRot());setYHeadRot(getYRot());return;}
  if(!(level() instanceof ServerLevel l)||Watch.journal==null||this!=Watch.active){discard();return;}
  look(entityData.get(FACING));entityData.set(TICKS,++clock);leapWait--;rushWait--;braceWait--;bellWait--;jumpWait--;grace--;flinch--;
  if(winner!=null){if(clock>=33)discard();return;}
  if(Watch.journal.finished()){discard();return;}
  List<ServerPlayer> players=l.players().stream().filter(this::eligible).sorted(Comparator.comparingDouble(p->p.distanceToSqr(this))).toList();
  for(ServerPlayer p:List.copyOf(bar.getPlayers()))if(!players.contains(p))bar.removePlayer(p);
  for(ServerPlayer p:players)if(!bar.getPlayers().contains(p))bar.addPlayer(p);
  bar.setProgress(Mth.clamp(getHealth()/getMaxHealth(),0,1));
  for(var guest:players)shares.present(guest.getUUID(),l.getGameTime());
  if(players.isEmpty()&&engaged&&++absent>=12){
   // No combatants remain. The next valid crossing must start a fresh encounter.
   discard();return;
  }
  if(!mobile()){if(!players.isEmpty())absent=0;act(l,players);return;}
  if(players.isEmpty())return;
  absent=0;
  if(!engaged){engaged=true;leapWait=108;bellWait=65;aim(players.getFirst().position());begin("draw");return;}
  approach(players.getFirst());
 }
}
