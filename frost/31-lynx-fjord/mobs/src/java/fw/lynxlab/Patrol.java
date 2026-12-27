package fw.lynxlab;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.*;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;
import java.util.*;

final class Patrol extends PathfinderMob {
 static final Map<String,DeferredHolder<EntityType<?>,EntityType<Patrol>>> types=new LinkedHashMap<>();
 static void register(IEventBus mod){
  register(mod,"watchman",.84f,1.98f,17.9,.269);
  register(mod,"ice",.94f,.87f,15,.293);
  register(mod,"toad",1.32f,1.53f,17.9,.214);
  register(mod,"moth",.94f,2.1f,11.9,.245);
 }
 static void register(IEventBus mod,String kind,float width,float height,double hp,double speed){
  var type=SnowHound.TYPES.register(kind,()->EntityType.Builder.<Patrol>of(Patrol::new,MobCategory.MISC)
       .sized(width,height).clientTrackingRange(6).updateInterval(1).build(LynxLab.ID+":"+kind));
  types.put(kind,type);
  mod.addListener((EntityAttributeCreationEvent e)->e.put(type.get(),Mob.createMobAttributes()
       .add(Attributes.MAX_HEALTH,hp).add(Attributes.MOVEMENT_SPEED,speed)
       .add(Attributes.ATTACK_DAMAGE,5).add(Attributes.KNOCKBACK_RESISTANCE,.12)
       .add(Attributes.FOLLOW_RANGE,36).build()));
 }
 static <T> EntityDataAccessor<T> key(EntityDataSerializer<T> s){return SynchedEntityData.defineId(Patrol.class,s);}
 static final EntityDataAccessor<Boolean> LEAD=key(EntityDataSerializers.BOOLEAN);
 LeadPatrol lead;
 static final EntityDataAccessor<String> CLIP=key(EntityDataSerializers.STRING);
 static final EntityDataAccessor<Float> FRAME=key(EntityDataSerializers.FLOAT),AZ=key(EntityDataSerializers.FLOAT),ELEV=key(EntityDataSerializers.FLOAT),ZONEAZ=key(EntityDataSerializers.FLOAT),LENGTH=key(EntityDataSerializers.FLOAT);
 static final EntityDataAccessor<Integer> HIT=key(EntityDataSerializers.INT),MASK=key(EntityDataSerializers.INT),FIRE=key(EntityDataSerializers.INT),ZONE=key(EntityDataSerializers.INT);
 static final EntityDataAccessor<org.joml.Vector3f> IMPACT=key(EntityDataSerializers.VECTOR3),SOURCE=key(EntityDataSerializers.VECTOR3),AREA=key(EntityDataSerializers.VECTOR3);
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
  super.defineSynchedData(b);b.define(LEAD,false);b.define(CLIP,"idle");b.define(FRAME,-1f);b.define(AZ,0f);b.define(ELEV,0f);b.define(ZONEAZ,0f);b.define(LENGTH,0f);
  b.define(MASK,0);b.define(HIT,-999);b.define(FIRE,-999);b.define(ZONE,-999);
  b.define(IMPACT,new org.joml.Vector3f());b.define(SOURCE,new org.joml.Vector3f());b.define(AREA,new org.joml.Vector3f());
 }
 final String kind;
 @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
  super.readAdditionalSaveData(tag);
  PostVitals.restore(this,tag,kind);
 }
 @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
  super.addAdditionalSaveData(tag);
  PostVitals.save(this,tag);
 }
 WatchmanCombat guard;
 LedolazCombat ice;
 SluiceCombat sluice;
 MothCombat moth;
 UUID focus;
 int lost,pathAt;
 boolean veilNext=true;
 final Set<UUID> crossed=new HashSet<>();
 static final double GRIP_HEIGHT=1.09;
 @Override public boolean hurt(DamageSource source,float damage){
  if(lead!=null&&source.getEntity() instanceof ServerPlayer player){
   if(lead.parry(player))return false;
   if(lead.exposed())damage*=1.35f;
  }
  boolean latched=ice!=null&&held();
  boolean hit=super.hurt(source,damage);
  // Shooting it down is a useful counter, but it no longer waits for a second arrow.
  if(hit&&latched&&isAlive()&&!level().isClientSide){
   Vec3 facing=dir(getYRot());
   ice.knockedLoose(new LedolazCombat.Aim(facing.x,facing.z));
   detach();pose("ambush",LedolazCombat.DROP_CUE_END_FRAME);
   if(source.getEntity() instanceof ServerPlayer p){focus=p.getUUID();lost=0;}
  }
  return hit;
 }
 long seq;
 String syncedClip="";float priorFrame;
 double gait,prevGait;
 Patrol(EntityType<? extends Patrol> type,Level w){
  super(type,w);kind=BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();setPersistenceRequired();
  switch(kind){
   case "watchman"->guard=new WatchmanCombat();
   case "ice"->ice=new LedolazCombat();
   case "toad"->sluice=new SluiceCombat();
   case "moth"->moth=new MothCombat();
  }
 }
 @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
  super.onSyncedDataUpdated(key);
  if(key==FRAME&&level().isClientSide){
   float next=entityData.get(FRAME);
   priorFrame=clip().equals(syncedClip)&&next>=seen?Math.max(0,seen):next;
   seen=next;syncedClip=clip();
  }
 }
 float seen;
 @Override public boolean removeWhenFarAway(double d){return false;}
 @Override public void move(MoverType type,Vec3 v){super.move(type,LynxLab.keepOut(this,v));}
 @Override public boolean causeFallDamage(float h,float m,DamageSource d){return ice==null&&moth==null&&super.causeFallDamage(h,m,d);}
 int clock(){return (int)level().getGameTime();}
 String clip(){return entityData.get(CLIP);}
 void pose(String name,double f){
  if(!name.equals(clip())){
   switch(name){
    case "bash","sweep" -> trace.PassAudio.tell(this,"guard",.55f);
    case "spit" -> trace.PassAudio.tell(this,"sluice",.62f);
    case "ambush" -> trace.PassAudio.tell(this,"claw",.8f);
    case "veil","pollen" -> trace.PassAudio.tell(this,"veil",.48f);
   }
  }
  entityData.set(CLIP,name);entityData.set(FRAME,(float)f);
 }
 boolean held(){return getPersistentData().getBoolean("perched");}
 void suspend(BlockPos base){
  var feet=position();
  for(int h=4;h<=6;h++){
   BlockPos beam=base.above(h);
   if(level().getBlockState(beam).getCollisionShape(level(),beam).isEmpty())continue;
   setPos(feet.x,beam.getY()-GRIP_HEIGHT,feet.z);
   if(!level().noCollision(this)){setPos(feet);break;}
   getPersistentData().putDouble("floor",feet.y);
   getPersistentData().putDouble("start",getY());
   getPersistentData().putBoolean("perched",true);
   setNoGravity(true);pose("hang_idle",-1);return;
  }
  LynxLab.LOG.warn("No beam over {}. Claw patrol instead.",base);
 }
 ServerPlayer choose(ServerLevel w){
  ServerPlayer p=focus==null?null:w.getServer().getPlayerList().getPlayer(focus);
  if(LynxLab.player(p,this,24)&&WatchOrder.atPost(this,p,16)){
   if(hasLineOfSight(p))lost=0;
   else lost++;
   if(lost<52)return p;
  }
  if(focus!=null)getNavigation().stop();
  p=null;
  double range=held()?12:moth!=null?10:guard!=null?8.25:9;
  double best=range*range;
  for(var q:w.players())if(LynxLab.player(q,this,range)&&distanceToSqr(q)<best&&WatchOrder.atPost(this,q,14)&&hasLineOfSight(q)){
   double score=WatchOrder.distance(this,q);
   if(score<best){best=score;p=q;}
  }
  focus=p==null?null:p.getUUID();lost=0;
  return p;
 }
 void face(float f){setYRot(f);setYBodyRot(f);setYHeadRot(f);}
 static float heading(double x,double z){return (float)Math.toDegrees(Math.atan2(-x,z));}
 static Vec3 dir(float yaw){double a=Math.toRadians(yaw);return new Vec3(-Math.sin(a),0,Math.cos(a));}
 BlockHitResult ray(Vec3 a,Vec3 b){return level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));}
 void set(EntityDataAccessor<org.joml.Vector3f> k,Vec3 v){entityData.set(k,new org.joml.Vector3f((float)v.x,(float)v.y,(float)v.z));}
 Vec3 vec(EntityDataAccessor<org.joml.Vector3f> k){var v=entityData.get(k);return new Vec3(v.x,v.y,v.z);}
 boolean strike(ServerPlayer p,float hp,Vec3 at){
  if(!LynxLab.player(p,this,16))return false;
  float before=p.getHealth()+p.getAbsorptionAmount();
  if(p.hurt(level().damageSources().mobAttack(this),hp)&&p.getHealth()+p.getAbsorptionAmount()<before){
   set(IMPACT,at);entityData.set(HIT,clock());return true;
  }
  return false;
 }
 @Override public void die(DamageSource s){
  if(!level().isClientSide){pose("death",0);setNoGravity(false);entityData.set(MASK,0);entityData.set(ZONE,-999);}
  super.die(s);
 }
 @Override protected void tickDeath(){
  ++deathTime;
  if(!level().isClientSide&&deathTime>=(ice!=null?54:guard!=null?50:37))remove(RemovalReason.KILLED);
 }
 @Override public void tick(){
  // MoveControl can face the next path node during super.tick(). A toad
  // should turn from its last displayed heading, not that navigation yaw.
  float previousYaw=getYRot();
  super.tick();
  if(level().isClientSide){
   prevGait=gait;
   double d=Math.min(.6,Math.hypot(getX()-xo,getZ()-zo));
   // Grounded socket travel is in bind units. Include the renderer's
   // longitudinal scale or each foot skates 21% on the climber.
   gait+=d/(ice!=null?.79*(clip().equals("run")?1.39:.95):sluice!=null?.84:.97*(clip().equals("run")?1.68:1.04));
   return;
  }
  if(!(level() instanceof ServerLevel w)||!isAlive())return;
  if(tickCount==1){
   // A W11 save can already own this post. Upgrade that same body in place.
   LeadPatrol.assign(this);
   if(getPersistentData().getBoolean(LeadPatrol.ROLE))entityData.set(LEAD,true);
  }
  if(entityData.get(LEAD)&&lead==null)lead=new LeadPatrol(this);
  if(moth!=null||sluice!=null)projectiles(w);
  var p=choose(w);
  Vec3 d=p==null?Vec3.ZERO:p.position().subtract(position());
  double r=d.horizontalDistance();
  if(lead!=null&&lead.tick(w,p,d,r))return;
  float angle=sluice!=null&&p!=null?previousYaw:getYRot();
  if(p!=null&&r>.01&&!held())angle=Mth.approachDegrees(angle,heading(d.x,d.z),23);
  Vec3 dir=dir(angle);double x=dir.x,z=dir.z;
  Vec3 source=position().add(0,ice!=null?.69:1.0,0);
  Vec3 at=p==null?source:p.getBoundingBox().getCenter();
  if(p!=null){
   var b=p.getBoundingBox();
   at=new Vec3(Mth.clamp(getX(),b.minX,b.maxX),Mth.clamp(source.y,b.minY+.12,b.maxY-.12),Mth.clamp(getZ(),b.minZ,b.maxZ));
  }
  boolean clear=p!=null&&hasLineOfSight(p)&&ray(source,at).getType()==HitResult.Type.MISS;
  String clip=null;
  double f=-1,move=1;
  boolean fixed=false;
  float aim=angle;
  if(guard!=null){
   var t=p==null?null:new WatchmanCombat.Target(p.getId(),at.x-getX(),at.y-source.y,at.z-getZ(),clear,true);
   var a=guard.tick(new WatchmanCombat.Input(t,new WatchmanCombat.Aim(x,z),onGround(),false),dt->WatchOrder.book(p,dt));
   if(a.attack()!=null){clip=a.attack().clip;f=a.frame();}
   fixed=a.lockAim();aim=heading(a.aim().x(),a.aim().z());move=a.movementScale();
   if(a.strike()!=null)guard.confirmDamage(a.strike(),strike(p,a.strike().rawHp(),at));
  }else if(ice!=null){
   var t=p==null?null:new LedolazCombat.Target(p.getId(),d.x,d.y,d.z,clear,true);
   double h=getPersistentData().getDouble("start"),floor=getPersistentData().getDouble("floor");
   boolean supported=held()&&!level().getBlockState(BlockPos.containing(getX(),getY()+GRIP_HEIGHT+.01,getZ())).isAir();
   // The prey under the hook is the intended target, not a blocked landing.
   boolean path=supported&&!level().getBlockCollisions(this,getBoundingBox().expandTowards(0,floor-getY()+.01,0).deflate(.01)).iterator().hasNext();
   if(held()&&!supported)detach();
   var a=ice.tick(new LedolazCombat.Input(t,new LedolazCombat.Aim(x,z),onGround(),supported,path,(h-getY())/Math.max(.1,h-floor)));
   if(a.release())detach();
   if(held()){setDeltaMovement(Vec3.ZERO);getNavigation().stop();}
   clip=a.clip();f=a.frame();fixed=a.lockAim();aim=heading(a.aim().x(),a.aim().z());move=a.moveScale();
   if(a.impact()!=null)strike(p,a.impact().hp(),at);
  }else if(sluice!=null){
   var t=p==null?null:new SluiceCombat.Target(p.getId(),d.x,d.y,d.z,clear,true);
   var a=sluice.tick(new SluiceCombat.Input(t,new SluiceCombat.Aim(x,z),onGround(),false),dt->WatchOrder.book(p,dt));
   if(a.attack()!=null){clip=a.attack().clip;f=a.frame();}
   fixed=a.lockAim();aim=heading(a.aim().x(),a.aim().z());move=a.movementScale();
   if(a.swipe()!=null)strike(p,a.swipe().rawHp(),at);
   if(a.shot()!=null)launch(a.shot().sequence(),aim,(float)a.shot().verticalSpeed());
  }else{
   var a=moth.tick(new MothCombat.Input(veilNext&&moth.veilReady()?MothCombat.Move.VEIL:MothCombat.Move.POLLEN,new MothCombat.Aim(x,z),
    clear&&r<7.3&&Math.abs(d.y)<1.9&&d.dot(dir)>r*.75,false));
   clip=a.clip();f=a.frame();fixed=a.locked();aim=heading(a.aim().x(),a.aim().z());move=a.movement();
   if(a.launchVolley()>0){launch(a.launchVolley(),aim,0);veilNext=true;}
   if(a.plantVeil()>0){
    Vec3 point=position().add(dir(aim).scale(1.62)).add(0,1.04,0);
    if(ray(source,point).getType()==HitResult.Type.MISS){
     Vec3 forward=dir(aim),side=new Vec3(forward.z,0,-forward.x);
     // Clip both edges to masonry before synchronising the visible volume.
     double half=MothCombat.VEIL_WIDTH*.5;
     Vec3 left=ray(point,point.subtract(side.scale(half))).getLocation();
     Vec3 right=ray(point,point.add(side.scale(half))).getLocation();
     if(left.distanceTo(right)>.9){
      crossed.clear();
      zone(left.lerp(right,.5),aim,(float)left.distanceTo(right));
     }
    }
    veilNext=false;
   }
   if(a.clearVeil()>0)entityData.set(ZONE,-999);
  }
  if(move<=0||fixed&&clip!=null){
   getNavigation().stop();pathAt=0;
   if(onGround()&&!held()){
    var v=getDeltaMovement();setDeltaMovement(v.x*.47,v.y,v.z*.47);
   }
  }else if(move>0){
   if(sluice!=null&&fixed&&(p==null||!clear)){
    getNavigation().stop();pathAt=0;
   }else if(p==null)LynxLab.wander(this);
   else if(!clear||r>(moth!=null?4.6:sluice!=null?3.85:guard!=null?1.82:1.44)){
    if(tickCount>=pathAt){getNavigation().moveTo(p,move*1.04);pathAt=tickCount+6;}
   }else{
    getNavigation().stop();pathAt=0;
    if(clip!=null&&onGround()&&r<(moth!=null?3.7:1.35)){
     double sign=-.65;
     Vec3 step=dir(aim).scale(.062*move*sign);
     if(!level().noCollision(this,getBoundingBox().move(step).move(0,-.55,0)))move(MoverType.SELF,step);
    }
   }
  }
  if((p!=null||fixed)&&!held())face(aim);
  if(clip!=null)pose(clip,f);
  else if(held())pose("hang_idle",-1);
  else if(hurtTime>0)pose("hurt",(10-hurtTime)*3);
  else if(getDeltaMovement().horizontalDistanceSqr()>.001||!getNavigation().isDone())
   pose(moth!=null?"fly":r>4&&sluice==null?"run":"walk",-1);
  else pose(moth!=null?"hover":"idle",-1);
 }
 void detach(){
  getPersistentData().putBoolean("perched",false);
  setNoGravity(false);setDeltaMovement(0,-.08,0);
 }
 static final ResourceLocation SLOW_ID=ResourceLocation.fromNamespaceAndPath(LynxLab.ID,"pollen");
 static void expire(ServerLevel w){
  for(var p:w.getServer().getPlayerList().getPlayers()){
   var tags=p.getPersistentData();
   if(tags.contains("pollenUntil")&&w.getGameTime()>=tags.getLong("pollenUntil")){
    var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);if(speed!=null)speed.removeModifier(SLOW_ID);
    tags.remove("pollenUntil");
   }
  }
 }
 void slow(ServerPlayer p,MothCombat.Hit hit){
  var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
  if(speed==null)return;
  var prior=speed.getModifier(SLOW_ID);
  if(prior!=null&&prior.amount()<-hit.slow())return;
  speed.removeModifier(SLOW_ID);
  speed.addTransientModifier(new AttributeModifier(SLOW_ID,-hit.slow(),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
  p.getPersistentData().putLong("pollenUntil",level().getGameTime()+hit.slowTicks());
 }
 void zone(Vec3 p,float yaw,float length){
  set(AREA,p);entityData.set(ZONEAZ,yaw);entityData.set(LENGTH,length);entityData.set(ZONE,clock());
 }
 void launch(long id,float yaw,float rel){
  seq=id;entityData.set(AZ,yaw);entityData.set(ELEV,rel);
  set(SOURCE,position());entityData.set(FIRE,clock());
  int live=0;
  for(int i=0;i<(moth!=null?5:1);i++){
   Vec3 muzzle=projectile(i,0);
   if(ray(position().add(0,muzzle.y-getY(),0),muzzle).getType()==HitResult.Type.MISS)live|=1<<i;
  }
  entityData.set(MASK,live);
 }
 Vec3 projectile(int i,double t){
  float yaw=entityData.get(AZ);
  Vec3 forward=dir(yaw),origin=vec(SOURCE);
  if(sluice!=null)return origin.add(forward.scale(SluiceCombat.MUZZLE_Z+SluiceCombat.SHOT_SPEED*t))
      .add(0,SluiceCombat.MUZZLE_Y+entityData.get(ELEV)*t-SluiceCombat.SHOT_GRAVITY*t*(t+1)/2,0);
  int k=i-2;double d=MothCombat.SPEED*t/Math.sqrt(1+MothCombat.DESCENT*MothCombat.DESCENT);
  return origin.add(forward.scale(1.3713682-.025*Math.abs(k))).add(.269*k*forward.z,1.5480325+.046*Math.abs(k)-MothCombat.DESCENT*d,-.269*k*forward.x)
    .add(dir(yaw-(float)MothCombat.needleAngle(i)).scale(d));
 }
 void layIce(Vec3 impact){
  float a=entityData.get(AZ);
  var dir=dir(a);
  float length=0;
  outer:for(int j=1;j<=10;j++){
   var pos=impact.add(dir.scale(.255*j));
   for(double k:new double[]{-.45,0,.45}){
    var q=pos.add(k*dir.z,.06,-k*dir.x);
    var support=ray(q,q.add(0,-.12,0));
    if(support.getDirection()!=Direction.UP||support.getType()!=HitResult.Type.BLOCK||
       ray(q,q.add(0,.95,0)).getType()!=HitResult.Type.MISS)break outer;
   }
   length+=.255f;
  }
  if(length>.1f)zone(impact.add(dir.scale(length/2)).add(0,.026,0),a,length);
 }
 void projectiles(ServerLevel w){
  int age=clock()-entityData.get(ZONE);
  if(moth!=null&&age>=3&&age<MothCombat.VEIL_LIFE-5){
   Vec3 center=vec(AREA),normal=dir(entityData.get(ZONEAZ));
   for(ServerPlayer p:w.players()){
    if(!LynxLab.player(p,this,18)||crossed.contains(p.getUUID()))continue;
    Vec3 point=p.getBoundingBox().getCenter(),v=point.subtract(center);
    if(!MothCombat.inCurtain(v.dot(normal),v.x*normal.z-v.z*normal.x,v.y,entityData.get(LENGTH)))continue;
    if(ray(center,point).getType()!=HitResult.Type.MISS)continue;
    crossed.add(p.getUUID());
    slow(p,new MothCombat.Hit(p.getId(),0,.30,24));
    p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze()-1,p.getTicksFrozen()+55));
   }
  }
  if(sluice!=null&&clock()-entityData.get(ZONE)<SluiceCombat.ICE_TICKS){
   var p0=vec(AREA);Vec3 d=dir(entityData.get(ZONEAZ));
   for(var q:w.players()){
    if(!LynxLab.player(q,this,15)||!q.onGround())continue;
    var rel=q.position().subtract(p0);
    if(Math.abs(rel.y)<.14&&Math.abs(rel.dot(d))<entityData.get(LENGTH)/2&&Math.abs(rel.x*d.z-rel.z*d.x)<SluiceCombat.ICE_WIDTH/2){
     var v=q.getDeltaMovement();
     if(v.horizontalDistance()>.01&&v.horizontalDistance()<.39){q.setDeltaMovement(v.multiply(1.17,1,1.17));q.hurtMarked=true;}
    }
   }
  }
  int live=entityData.get(MASK),t=clock()-entityData.get(FIRE);
  if(live==0||t<=0)return;
  int duration=moth!=null?MothCombat.VOLLEY_LIFE:13;
  if(t>duration){entityData.set(MASK,0);return;}
  for(int i=0;i<5;i++){
   if((live&(1<<i))==0)continue;
   Vec3 start=projectile(i,t-1),end=projectile(i,t);

   var block=ray(start,end);
   boolean solid=block.getType()!=HitResult.Type.MISS;
   double best=solid?block.getLocation().distanceToSqr(start):Double.MAX_VALUE;
   ServerPlayer victim=null;
   Vec3 at=null;
   for(var q:w.players()){
    if(!LynxLab.player(q,this,16))continue;
    var box=q.getBoundingBox();
    var hit=box.contains(start)?start:box.clip(start,end).orElse(null);
    if(hit!=null&&start.distanceToSqr(hit)<best){best=start.distanceToSqr(hit);victim=q;at=hit;}
   }
   if(victim==null&&!solid&&t<duration)continue;
   live&=~(1<<i);
   Integer id=victim==null?null:victim.getId();
   if(moth!=null){
    var hit=moth.collide(seq,i,id,victim!=null);
    if(hit!=null&&strike(victim,hit.rawHp(),at))slow(victim,hit);
   }else{
    var kind=victim!=null?SluiceCombat.Surface.ENTITY:!solid?SluiceCombat.Surface.EXPIRED:
      block.getDirection()==Direction.UP?SluiceCombat.Surface.FLOOR:SluiceCombat.Surface.WALL;
    var result=sluice.resolve(seq,kind,id,true);
    if(result.strike()!=null)strike(victim,result.strike().rawHp(),at);
    if(result.floorIce())layIce(block.getLocation());
   }
  }
  entityData.set(MASK,live);
 }
}
