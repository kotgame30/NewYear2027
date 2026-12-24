package fw.ll;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import java.util.*;
import static fw.ll.Nocturne.*;
public class Actor extends PathfinderMob {
 static final EntityDataAccessor<Boolean> ECHO=SynchedEntityData.defineId(Actor.class,EntityDataSerializers.BOOLEAN);
 static final EntityDataAccessor<String> CLIP=SynchedEntityData.defineId(Actor.class,EntityDataSerializers.STRING);
 static final EntityDataAccessor<Integer> START=SynchedEntityData.defineId(Actor.class,EntityDataSerializers.INT),HIT=SynchedEntityData.defineId(Actor.class,EntityDataSerializers.INT),MIRROR=SynchedEntityData.defineId(Actor.class,EntityDataSerializers.INT);
 static final EntityDataAccessor<Float> DASH=SynchedEntityData.defineId(Actor.class,EntityDataSerializers.FLOAT),ANG=SynchedEntityData.defineId(Actor.class,EntityDataSerializers.FLOAT);
 static final EntityDataAccessor<org.joml.Vector3f> BOUNCE=vec(),END=vec(),IMPACT=vec(),ORIGIN=vec();
 static EntityDataAccessor<org.joml.Vector3f> vec(){return SynchedEntityData.defineId(Actor.class,EntityDataSerializers.VECTOR3);}
 Vec3 prevTarget,drift=Vec3.ZERO;
 // Local prediction for allies. Never used to apply damage or to extend a hitbox.
 long contactAt=-1000,followAt=-1000;
 java.util.UUID plannedGuest;
 int sidestepUntil;
 int closeStrikes,nextArc;
 MirrorStep pathToGlass;
 int nextRush,braceUntil,turnReady;int outsideSince=-1;final int kind;int post=-2,ready,phase=1,cycle,stage,nextPath,hitAt=-1,restUntil;boolean flying,escaped;
 float oldFrame=-1;String last="";Vec3 home,heading=Vec3.ZERO,goal;ServerPlayer victim;
 final ServerBossEvent bar;final HashSet<UUID> touched=new HashSet<>();
 Actor(EntityType<? extends Actor> type,Level w,int i){
  super(type,w);kind=i;setPersistenceRequired();xpReward=0;
  bar=i==5?new ServerBossEvent(Component.literal("Стекольщик"),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS):null;
 }
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
  super.defineSynchedData(b);b.define(ECHO,false);b.define(CLIP,"idle");b.define(START,0);b.define(HIT,-999);b.define(MIRROR,-1);b.define(ANG,0f);b.define(DASH,0f);
  for(var v:List.of(BOUNCE,END,IMPACT,ORIGIN))b.define(v,new org.joml.Vector3f());
 }
 @Override public Component getTypeName(){return Component.literal(title[kind]);}
 @Override public boolean removeWhenFarAway(double d){return false;}
 String clip(){return entityData.get(CLIP);}
 String rest(){return kind==2?(flying?"hover":"perch"):kind==0&&cycle==0?"hide":"idle";}
 float angle(){return entityData.get(ANG);}
 int now(){return (int)level().getGameTime();}
 float frame(){return Math.max(0,now()-entityData.get(START))*Hunt.rate(this);}
 int length(){return duration.getOrDefault(kind+clip(),30);}
 static boolean loop(String k){return switch(k){case "idle","hide","perch","hover","walk","hunt","run","fly","crawl","rush"->true;default->false;};}
 Vec3 point(EntityDataAccessor<org.joml.Vector3f> a){var p=entityData.get(a);return new Vec3(p.x,p.y,p.z);}
 void put(EntityDataAccessor<org.joml.Vector3f> a,Vec3 v){entityData.set(a,v.toVector3f());}
 void face(Vec3 v){
  Vec3 d=v.subtract(position()).multiply(1,0,1).normalize();if(d.lengthSqr()<.9)return;
  heading=d;float ang=(float)Math.toDegrees(Math.atan2(-d.x,d.z));entityData.set(ANG,ang);setYRot(ang);setYHeadRot(ang);setYBodyRot(ang);
 }
 void begin(String k){
  if(k.equals("dive")&&goal!=null){put(END,goal);entityData.set(MIRROR,-2);}if(!duration.containsKey(kind+k))throw new IllegalArgumentException(kind+k);
  entityData.set(DASH,0f);
  if(kind==5)entityData.set(ECHO,k.equals("smash")&&phase>=2);
  if(kind==5){
   if(!loop(k)){pathToGlass=null;setDeltaMovement(getDeltaMovement().multiply(0,1,0));nextPath=tickCount;}
  }
  if(kind!=5&&!loop(k)){
   nextPath=tickCount;
   if(!k.equals("hurt")&&!k.equals("death"))Glasshouse.halt(this);
  }
  entityData.set(START,now());entityData.set(CLIP,k);put(ORIGIN,position());oldFrame=-1;touched.clear();
  if(!loop(k))getNavigation().stop();
  if(QA&&!loop(k))System.out.println("NOCTURNE "+kind+" "+k+" t="+now());
 }
 void change(String k){entityData.set(CLIP,k);}
 void idle(String k){if(!clip().equals(k))begin(k);}
 void sound(SoundEvent se,float pitch){level().playSound(null,getX(),getY(),getZ(),se,SoundSource.HOSTILE,1f,pitch);}
 void clearBar(){if(bar!=null)bar.removeAllPlayers();}
 @Override public void remove(RemovalReason r){clearBar();super.remove(r);}
 boolean target(ServerPlayer p){return p!=null&&p.level()==level()&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&(kind!=5?!inside(p.position()):member(p));}
 final WeakSpot[] spots=new WeakSpot[2];
 boolean exposed(){
  return (kind==1&&clip().equals("snare")&&frame()>=15&&frame()<32)||(kind==5&&clip().equals("breach")&&frame()>=42&&frame()<102);
 }
 void updateSpots(ServerLevel w){
  for(int j=0;j<(kind==1?2:1);j++){
   if(!exposed()){if(spots[j]!=null){spots[j].discard();spots[j]=null;}continue;}
   Vec3 center=Combat.weakPoint(this,(int)frame(),j);
   boolean fresh=spots[j]==null||spots[j].isRemoved();
   if(fresh){spots[j]=SPOT.get().create(w);spots[j].owner=this;}
   spots[j].setPos(center.x,Math.max(getY()+.01,center.y-.305),center.z);
   if(fresh)w.addFreshEntity(spots[j]);
  }
 }
 @Override public boolean hurt(DamageSource s,float amount){return receive(s,amount,false);}
 boolean receive(DamageSource s,float amount,boolean weak){
  if(level().isClientSide)return false;
  ServerPlayer p=s.getEntity() instanceof ServerPlayer v?v:null;
  if(kind==5&&(!target(p)||!inside(position())||clip().equals("awaken")||!Combat.visible(this,getEyePosition(),p.getEyePosition())))return false;
  if(!weak&&exposed()&&target(p)){
   Vec3 x=p.getEyePosition(),y=x.add(p.getLookAngle().scale(4.5));
   for(var part:spots)if(part!=null&&part.getBoundingBox().inflate(.06).clip(x,y).isPresent()){weak=true;break;}
  }
  boolean sever=kind==1&&weak&&exposed()&&target(p);
  if(kind==5&&weak&&exposed())amount*=1.5f;
  boolean ok=super.hurt(s,amount);
  if(QA&&ok)System.out.println("NOCTURNE damaged "+kind+" "+amount);
  if(ok&&isAlive()){
   if(kind==5&&amount>=7&&(clip().equals("delay")||clip().equals("reflect"))&&frame()<23){
    begin("stagger");sound(SoundEvents.GLASS_HIT,.7f);return true;
   }
   if(target(p))victim=p;
   if(sever){if(QA)System.out.println("NOCTURNE SEVER");entityData.set(START,now()-20);change("sever");oldFrame=30;impact(position().add(heading.scale(1.3)));sound(SoundEvents.WOOD_BREAK,.9f);}
   else if(kind==3&&!escaped&&getHealth()<getMaxHealth()*.7){escaped=true;begin("hurt");stage=1;}
   else if(loop(clip())&&(kind!=5?tickCount>=braceUntil:pathToGlass==null&&amount>=7&&tickCount>=braceUntil&&distanceTo(p)<4)){
    if(kind!=5)braceUntil=tickCount+39;
    if(kind==5)braceUntil=tickCount+54;
    begin("hurt");
   }
  }return ok;
 }
 void impact(Vec3 v){put(IMPACT,v);entityData.set(HIT,now());}
 @Override public void die(DamageSource s){
  if(!level().isClientSide&&level() instanceof ServerLevel w){
   begin("death");if(kind==2){setNoGravity(false);setDeltaMovement(Vec3.ZERO);}clearBar();if(post>=0)set(w,"llposts","post"+post,1);
   if(kind==5&&post==-1){set(w,"llposts","cleared",1);
    sound(SoundEvents.GLASS_BREAK,.52f);}
  }super.die(s);
 }
 @Override protected void tickDeath(){if(++deathTime>=Math.ceil(duration.get(kind+"death")/1.5)&&!level().isClientSide)remove(RemovalReason.KILLED);}
 void pursue(Vec3 v,String move,double speed){
  if(tickCount>=nextPath){getNavigation().moveTo(v.x,v.y,v.z,speed);nextPath=tickCount+(kind==5?9:4);}
  Vec3 vel=getDeltaMovement();face(vel.horizontalDistance()>.025?position().add(vel):v);
  idle(vel.horizontalDistance()>.01?move:rest());
 }
 @Override public void tick(){
  super.tick();
  if(!(level() instanceof ServerLevel w)||!isAlive())return;
  if(kind==1||kind==5)updateSpots(w);
  if(home==null){home=position();face(position().add(Combat.dir(getYRot())));begin(rest());}
  if(kind==5){
   bar.setProgress(getHealth()/getMaxHealth());
   for(ServerPlayer p:w.players())if(member(p))bar.addPlayer(p);else bar.removePlayer(p);
  }
  if(!target(victim)||distanceToSqr(victim)>49*49||tickCount%20==1){
   ServerPlayer prev=victim;victim=null;
   double best=Double.POSITIVE_INFINITY;
   for(ServerPlayer p:w.players()){
    if(!target(p))continue;
    double d=distanceToSqr(p),reach=kind==5?64:p==prev?21:kind==0?8:kind==2?13:10.5;
    if(d>=best||d>reach*reach)continue;
    if(kind!=5){
     if(!hasLineOfSight(p)&&!(p==prev&&d<144&&getNavigation().isInProgress()))continue;
     // Keep a second group at its post until a player approaches or attacks it.
     if(d>16&&p!=prev&&w.getEntitiesOfClass(Actor.class,p.getBoundingBox().inflate(16),
       other->other!=this&&other.isAlive()&&other.kind!=5&&other.victim==p).size()>=3)continue;
    }
    victim=p;best=d;
   }
  }
  if(kind==5||victim!=null||prevTarget!=null){
   Vec3 sample=victim==null?null:victim.position();
   Vec3 step=prevTarget==null||sample==null?Vec3.ZERO:sample.subtract(prevTarget).multiply(1,0,1);
   drift=step.length()>.45?Vec3.ZERO:drift.lerp(step,.55);
   prevTarget=sample;
  }
  float f=frame();String k=clip();
  if(kind!=5&&target(victim)&&(k.equals("listen")||k.equals("scan")||k.equals("sense"))){
   begin(rest());Combat.decide(this,w,victim);return;
  }
  if(!loop(k)){
   Combat.advance(this,w,k,f);
   if(!isAlive()||entityData.get(START)==now()&&f>0)return;
   oldFrame=f;
   if(f>=length())Combat.finish(this,clip());
   return;
  }
  if(!target(victim)){
   if(kind==5){pathToGlass=null;closeStrikes=0;}
   if(flying){begin("land");return;}
   if(position().distanceTo(home)>2.0){pursue(home,kind==3?"crawl":kind==2?"perch":"walk",.64);return;}
   idle(rest());if(kind!=5&&tickCount%157==Math.floorMod(post,137)){
    String watch=switch(kind){case 2->"scan";case 3->"sense";default->"listen";};begin(watch);}
   return;
  }
  Combat.decide(this,w,victim);
 }
}

