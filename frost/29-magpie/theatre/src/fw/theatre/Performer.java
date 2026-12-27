package fw.theatre;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.joml.Vector3f;

public final class Performer extends PathfinderMob implements fw.trials.Guarded {
 @Override public void blockedBy(ServerPlayer p){
  var f=Theatre.fight;
  if(f!=null&&(this==f.bird||this==f.doll[0]||this==f.doll[1])&&Theatre.inHall(p))
   f.shares.assist(p.getUUID(),level().getGameTime());
 }
 @Override protected void actuallyHurt(DamageSource s,float amount){
  float before=getHealth();
  super.actuallyHurt(s,amount);
  var f=Theatre.fight;
  if(f!=null&&this==f.bird&&s.getEntity() instanceof ServerPlayer p&&Theatre.inHall(p))
   f.shares.hit(p.getUUID(),before-getHealth(),level().getGameTime());
 }
 // Cached mixed pose, shared across every vertex & world attachment of this actor.
 RoomFights.Slot elite;
 boolean roomElite(){return elite!=null;}
 int torso=-1, rightPose=-1, leftPose=-1; float[] basis;
 float[] blend;
 static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frosttheatre");
 static final DeferredHolder<EntityType<?>,EntityType<Performer>> JUMPER=type("jumper",.64f,1.68f),
  WARDEN=type("warden",1.14f,1.78f), BIRD=type("magpie",1.05f,2.77f), KNOT=type("knot",.55f,.49f);
 private static DeferredHolder<EntityType<?>,EntityType<Performer>> type(String name,float w,float h){
  return TYPES.register(name,()->EntityType.Builder.<Performer>of(Performer::new,MobCategory.MISC)
       .sized(w,h).noSave().fireImmune().clientTrackingRange(10).updateInterval(1).build("frosttheatre:"+name));
 }
 static void register(IEventBus mod){
  TYPES.register(mod);
  mod.addListener((EntityAttributeCreationEvent e)->{
   for(var x:java.util.List.of(JUMPER,WARDEN,BIRD,KNOT)) e.put(x.get(),Mob.createMobAttributes()
     .add(Attributes.MAX_HEALTH,x==BIRD?168:36).add(Attributes.MOVEMENT_SPEED,.2).add(Attributes.KNOCKBACK_RESISTANCE,1)
     .add(Attributes.ATTACK_DAMAGE,6).add(Attributes.FOLLOW_RANGE,36).build());
  });
 }
 private static <T> EntityDataAccessor<T> key(EntityDataSerializer<T> d){return SynchedEntityData.defineId(Performer.class,d);}
 static final EntityDataAccessor<String> ACTION=key(EntityDataSerializers.STRING);
 static final EntityDataAccessor<Integer> AGE=key(EntityDataSerializers.INT), PEER=key(EntityDataSerializers.INT),
    A=key(EntityDataSerializers.INT),B=key(EntityDataSerializers.INT),FLAGS=key(EntityDataSerializers.INT);
 static final EntityDataAccessor<Integer> WINDOW=key(EntityDataSerializers.INT), CYCLE=key(EntityDataSerializers.INT), IMPACT=key(EntityDataSerializers.INT);
 static final EntityDataAccessor<Float> RADIUS=key(EntityDataSerializers.FLOAT), FACING=key(EntityDataSerializers.FLOAT);
 static final EntityDataAccessor<Vector3f> POS=key(EntityDataSerializers.VECTOR3),ZONE=key(EntityDataSerializers.VECTOR3);
 public Performer(EntityType<? extends Performer> type, Level l){
  super(type,l); setNoGravity(true);setNoAi(true);setPersistenceRequired();xpReward=0;
 }
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){
  super.defineSynchedData(b);b.define(ACTION,"idle");b.define(AGE,0);b.define(PEER,-1);b.define(A,-1);b.define(B,-1);
  b.define(WINDOW,0);b.define(CYCLE,0);b.define(IMPACT,0);b.define(RADIUS,0f);
  b.define(FACING,0f);b.define(FLAGS,0);b.define(POS,new Vector3f());b.define(ZONE,new Vector3f());
 }
 public int part(){return getType()==JUMPER.get()?0:getType()==WARDEN.get()?1:getType()==BIRD.get()?2:3;}
 public String clip(){return entityData.get(ACTION);}
 public int age(){return entityData.get(AGE);}
 public int window(){return entityData.get(WINDOW);}
 public int cycle(){return entityData.get(CYCLE);}
 public int impact(){return entityData.get(IMPACT);}
 public float radius(){return entityData.get(RADIUS);}
 void cue(int frame,double r,int window,int cycle){
  entityData.set(IMPACT,frame);entityData.set(RADIUS,(float)r);
  entityData.set(WINDOW,window);entityData.set(CYCLE,cycle);
 }
 public float facing(){return entityData.get(FACING);}
 public int flags(){return entityData.get(FLAGS);}
 void closeWindow(){entityData.set(FLAGS,flags()&~16);cue(0,0,0,cycle());}
 public Vec3 anchor(){if(part()==3)return position();var p=entityData.get(POS);return new Vec3(p.x,p.y,p.z);}
 public Vec3 mark(){var p=entityData.get(ZONE);return new Vec3(p.x,p.y,p.z);}
 private void vector(EntityDataAccessor<Vector3f> key,Vec3 value){
  Vector3f old=entityData.get(key);
  // Never mutate SynchedEntityData in place. Skip boxing unchanged float triples.
  if(old.x!=(float)value.x||old.y!=(float)value.y||old.z!=(float)value.z)entityData.set(key,value.toVector3f());
 }
 void state(Vec3 point,float facing,String clip,int tick,int flags,int peer,int right,int left,Vec3 mark){
  setDeltaMovement(Vec3.ZERO);if(!position().equals(point))setPos(point);setYRot(facing);setYHeadRot(facing);setYBodyRot(facing);
  entityData.set(ACTION,clip);entityData.set(AGE,tick);entityData.set(FACING,facing);
  entityData.set(FLAGS,flags);entityData.set(PEER,peer);entityData.set(A,right);entityData.set(B,left);
  if(part()!=3)vector(POS,point);vector(ZONE,mark);
 }
 @Override public boolean removeWhenFarAway(double dist){return false;}
 @Override public boolean isPushable(){return false;}
 @Override protected void doPush(Entity e){}
 @Override public void push(double x,double y,double z){}
 @Override public boolean isPickable(){return !isRemoved() && (flags()&8)==0;}
 @Override public void die(DamageSource source){
  // Keep the final pose on the very same actor; never enter vanilla's death roll or drop path.
  if(!level().isClientSide&&Theatre.fight!=null&&Theatre.fight.bird==this){
   if(Theatre.fight.ending())return;
   var player=Theatre.attacker(this,source);
   if(player!=null){
    setHealth(1);
    Theatre.fight.defeatedPhase(player);
    return;
   }
  }
  super.die(source);
  if(roomElite() && isDeadOrDying())elite.killed(this,source);
 }
 @Override public boolean hurt(DamageSource s,float amount){
  if(level().isClientSide||amount<=0)return false;
  if(roomElite()){
   if(!(s.getEntity() instanceof ServerPlayer player) || !elite.room.contains(player)
      || groundwork.Integrated.freezes(player.serverLevel()) || !player.hasLineOfSight(this))return false;
   if(s.getDirectEntity()!=player && Theatre.projectileOwner(s)!=player)return false;
   if(s.getDirectEntity()==player && !player.canInteractWithEntity(this,0))return false;
   return super.hurt(s,amount);
  }
  if(Theatre.fight==null||Theatre.fight.bird!=this){
   var shooter=Theatre.projectileOwner(s);
   return shooter!=null && Theatre.cut(this,shooter);
  }
  var p=Theatre.attacker(this,s);
  if(p==null)return false;
  float hp=getHealth();
  // The last fraction of a nominal six-point sword hit can differ by one float ULP.
  if(amount>0&&amount<hp&&hp-amount<=.00002f)amount=hp;
  boolean applied=super.hurt(s,amount);
  if(applied&&getHealth()<hp)Theatre.fight.punish(p,hp,Theatre.fight.ending()||Theatre.fight.phases.transitioning()?0:getHealth());
  return applied;
 }
}
