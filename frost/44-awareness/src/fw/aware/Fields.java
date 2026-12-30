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

/** Server-only shapes. A wall intersects a swept segment, never replaces the map. */
@EventBusSubscriber(modid="frosteye")
public final class Fields {
 static final class Wall {
  final Vec3 at,n;final long end;LivingEntity patient;
  float[] hp;
  Wall(Magic m,Vec3 centre,Vec3 normal){
   at=centre;n=normal;end=m.now()+100;hp=new float[]{4,4,4};
  }
  int section(Vec3 v){
   return Math.clamp((int)Math.floor(v.subtract(at).dot(n.cross(NorthIce.Y))+1.5),0,2);
  }
  Wall(Magic m,Aim a,int duration){
   at=a.at;n=a.face;end=m.now()+duration;
   Omen.emit(m.p,null,43,Omen.AURA,0,duration,at,at.add(n));
  }
  Vec3 intercept(Vec3 a,Vec3 b){
   double from=a.subtract(at).dot(n),to=b.subtract(at).dot(n);
   if(Math.abs(from-to)<.00001||from*to>0&&Math.min(Math.abs(from),Math.abs(to))>.14)return null;
   Vec3 v=a.lerp(b,Math.clamp(from/(from-to),0.,1.));
   if(v.y<at.y-.21||v.y>at.y+2.35||v.subtract(at).horizontalDistanceSqr()>2.30)return null;
   if(hp!=null&&hp[section(v)]<=0)return null;
   return v;
  }
  void sign(Magic m,boolean available){
   Omen.emit(m.p,null,43,Omen.MARK,available?1:0,(int)Math.max(1,end-m.now()),at,at.add(n));
  }
  void block(Magic m,Vec3 v,boolean arrow){block(m,v,arrow,4);}
  void block(Magic m,Vec3 v,boolean arrow,float price){
   if(hp!=null){
    int i=section(v);hp[i]=Math.max(0,hp[i]-Math.max(1,price));
    ChapterFX.send(m.p,Chapters.CITADEL,hp[i]<=0?ChapterFX.BREAK:ChapterFX.HIT,null,14,i,at,v);return;
   }
   Omen.emit(m.p,null,43,Omen.CONTACT,1,9,v,v.add(n));
   if(patient!=null&&arrow){sign(m,false);Weave.heal(m,patient,3);Omen.emit(m.p,patient,70,Omen.LINK,5,12,v,Omen.middle(patient));patient=null;}
  }
 }
 record Hit(Magic book,Wall pane,Vec3 at){}
 static Hit wall(Level level,Vec3 a,Vec3 b){
  Hit h=null;
  for(var m:Magic.active.values())if(m.level==level&&m.wall!=null&&m.wall.end>m.now()){
   var v=m.wall.intercept(a,b);
   if(v!=null&&(h==null||v.distanceToSqr(a)<h.at.distanceToSqr(a)))h=new Hit(m,m.wall,v);
  }
  for(var entry:NorthIce.records.entrySet()){
   var p=entry.getKey();var w=entry.getValue().crest;
   if(p.level()!=level||w==null||w.end<=Melee.now(p))continue;
   var v=w.intercept(a,b);
   if(v!=null&&(h==null||v.distanceToSqr(a)<h.at.distanceToSqr(a)))h=new Hit(Magic.of(p),w,v);
  }
  return h;
 }
 static Vec3 limit(Magic m,Aim a){
  var h=wall(m.level,m.p.getEyePosition(),a.at);
  if(h==null)return a.at;
  h.pane.block(h.book,h.at,false);a.x=null;return h.at;
 }
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void projectile(EntityTickEvent.Pre e){
  if(!(e.getEntity() instanceof Projectile shot)||shot.level().isClientSide()||shot.isRemoved()||shot instanceof net.minecraft.world.entity.projectile.FishingHook)return;
  Vec3 a=shot.position(),b=a.add(shot.getDeltaMovement());
  if(a.distanceToSqr(b)<.00004||shot instanceof net.minecraft.world.entity.projectile.ThrownTrident trident&&trident.isNoPhysics())return;
  var h=wall(shot.level(),a,b);
  if(Oaths.projectile(shot,a,h==null?b:h.at))return;
  if(h==null||!Melee.clear(h.book.p,a,h.at))return;
  // Do not steal a hit on someone already standing in front of the wall.
  for(var x:shot.level().getEntitiesOfClass(LivingEntity.class,new AABB(a,h.at).inflate(.25),x->x!=shot.getOwner()&&!x.isSpectator()&&x.isPickable()))
   if(x.getBoundingBox().clip(a,h.at).isPresent())return;
  h.pane.block(h.book,h.at,shot instanceof net.minecraft.world.entity.projectile.AbstractArrow&&!(shot instanceof net.minecraft.world.entity.projectile.ThrownTrident),
   shot instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow?(float)(arrow.getBaseDamage()*arrow.getDeltaMovement().length()):shot instanceof net.minecraft.world.entity.projectile.Snowball?1:4);
  if(shot instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow&&
    (arrow.pickup==net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED||arrow instanceof net.minecraft.world.entity.projectile.ThrownTrident)){
   // Drop a recoverable projectile on its incoming side. Inventory, loyalty,
   // owner checks, enchantments and pickup remain vanilla; never dupe an item.
   Vec3 normal=h.pane.n;
   if(normal.dot(shot.getDeltaMovement())>0)normal=normal.scale(-1);
   Vec3 near=h.at.add(normal.scale(.23));
   if(Melee.clear(h.book.p,a,near))shot.setPos(near);
   shot.setDeltaMovement(normal.scale(.065).add(0,-.17,0));
   shot.setNoGravity(false);shot.hurtMarked=true;
  }else shot.discard();
  e.setCanceled(true);
 }
 static final class Trap {
  final Vec3 at;final long end;final int damage;int type;
  Trap(Magic m,Vec3 v,int dmg){
   at=v;end=m.now()+160;damage=dmg;
   Omen.emit(m.p,null,49,Omen.AURA,0,160,at,at.add(Steel.face(m.p)));
  }
  boolean hitBy(ServerPlayer p){
   Vec3 a=p.getEyePosition(),v=at.add(0,.15,0).subtract(a);
   double d=v.dot(p.getLookAngle());
   return d>0&&d<=12&&v.subtract(p.getLookAngle().scale(d)).lengthSqr()<.75&&Melee.clear(p,a,at.add(0,.14,0));
  }
  boolean onPath(ServerPlayer p,Vec3 end){
   Vec3 a=p.position(),v=end.subtract(a).multiply(1,0,1);
   double d=at.subtract(a).dot(v)/Math.max(.0001,v.lengthSqr());
   return d>0&&d<=1.05&&a.add(v.scale(d)).distanceToSqr(at)<=1.44&&Melee.clear(p,p.getEyePosition(),at.add(0,.2,0));
  }
  void arm(Magic m,int key){
   type=key;m.link(key,null,at);
   Omen.emit(m.p,null,49,Omen.AURA,key,(int)(end-m.now()),at,at.add(Steel.face(m.p)));
  }
 }
 static void explode(Magic m,Vec3 at,Trap carried){
  var trap=carried==null?m.trap:carried;
  if(trap==null||m.now()>=trap.end)return;
  if(carried==null){m.trap=null;Omen.stop(m.p,null,49);}
  Omen.pulse(m.p,49,trap.type,at);
  for(var x:Aim.around(m.p,at,2,12,null))if(Runes.damage(m,x,49,trap.damage)>0){
   if(trap.type==1)Runes.slow(m,x,1,20);
   if(trap.type==7)Weave.burn(m,x,3);
  }
 }
 static final class Bolt {
  final Aim a;final Vec3 start,dir;final long time;final int serial;double travelled;
  final double length,speed;
  Bolt(Magic m,Aim a){
   this.a=a;serial=m.sequence;time=m.now();
   start=m.p.getEyePosition().add(0,-.095,0);
   var v=a.at.subtract(start);
   length=a.rime?Math.min(v.length(),a.range):a.range;dir=v.normalize();speed=a.id==41?1.64:1.28;
   var to=start.add(dir.scale(length));
   Omen.emit(m.p,a.x,a.id,Omen.FLY,serial&32767,(int)Math.ceil(length/speed),start,to);
  }
  boolean advance(Magic m){
   var p=m.p;
   Vec3 from=start.add(dir.scale(travelled));
   travelled=Math.min(length,travelled+speed);
   Vec3 to=start.add(dir.scale(travelled));
   var hit=m.level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
   Vec3 stop=hit.getLocation();
   var h=wall(m.level,from,stop);if(h!=null)stop=h.at;
   Vec3 point=null;LivingEntity best=null;
   if(!a.rime)for(var x:m.level.getEntitiesOfClass(LivingEntity.class,new AABB(from,stop).inflate(.5),x->x!=p&&x.isPickable()&&!x.isSpectator())){
    if(x instanceof Eidolon e&&e.owner()==p)continue;
    var box=x.getBoundingBox().inflate(.092);
    var at=box.contains(from)?from:box.clip(from,stop).orElse(null);
    if(at!=null&&(point==null||at.distanceToSqr(from)<point.distanceToSqr(from))){point=at;best=x;}
   }
   var panel=Oaths.plane(m.level,p,from,point!=null?point:stop);
   if(panel!=null){
    float power=a.id==41?(m.r(a.id)==1?6:8)*(m.kin(0)?1.1f:1f):3+m.r(a.id);
    a.absorbed+=Oaths.eat(panel,power-a.absorbed);
    if(a.absorbed>=power){
     Omen.emit(p,null,a.id,Omen.LAND,serial&32767,6,panel.at(),panel.at().add(dir));
     if(m.sequence==serial)m.last=0;return true;
    }
   }
   if(best==null&&h==null&&hit.getType()==HitResult.Type.MISS&&travelled<length)return false;
   int id=a.id;
   boolean success=false;
   if(best!=null&&Aim.enemy(p,best)){
    success=Weave.impact(m,a,best);
   }else if(h!=null)h.pane.block(h.book,h.at,false);
   else if(a.rime&&m.trap!=null&&m.trap.end>m.now()&&stop.distanceToSqr(m.trap.at)<.36&&m.pairAt(49,41,time)){
    m.trap.arm(m,1);success=true;
   }
   Vec3 at=point!=null?point:stop;
   Omen.emit(p,best,id,Omen.LAND,serial&32767,6,at,at.add(dir));
   if(!success)Omen.pulse(p,id,-1,at);
   if(m.sequence==serial){
    if(success)m.end(id,best,time);else m.last=0;
   }
   return true;
  }
 }
 static void launch(Magic m,Aim a){m.bolts.add(new Bolt(m,a));}
 record Trace(Vec3 at,long end){}
 static void trail(Magic m){
  var p=m.p;var t=m.now();
  if(p.isInWaterOrRain())return;
  var at=Aim.floor(p,p.position(),.35,.76);
  if(at==null)return;
  // Never query a teleport-sized bounding box for a 2.2 s fire trail.
  if(!m.trail.isEmpty()&&at.distanceToSqr(m.trail.getLast().at)>36){m.trailEnd=m.trailUntil=0;return;}
  if(m.trail.isEmpty()||m.trail.getLast().at.distanceToSqr(at)>.175||m.trail.getLast().end<t+22){
   m.trail.add(new Trace(at,t+44));Omen.emit(p,null,62,Omen.AURA,0,44,at,at.add(Steel.face(p)));
  }
  if(m.trailUntil>t&&m.trap!=null&&m.trap.at.distanceToSqr(at)<1.17&&Codex.data(p).getLong("pair")<=t){
   m.trap.arm(m,7);m.trailUntil=0;
  }
 }
 static boolean snow(ServerPlayer p,Vec3 at){
  for(double y:new double[]{.05,-.08,-.24}){
   var state=p.level().getBlockState(BlockPos.containing(at.add(0,y,0)));
   if(state.is(net.minecraft.tags.BlockTags.SNOW)||state.is(net.minecraft.tags.BlockTags.ICE)||state.is(Blocks.SNOW_BLOCK))return true;
  }
  return false;
 }

 static final class Field {
  final long end;final Vec3 at,n;final Map<LivingEntity,Long> caught=new HashMap<>();
  Field(Magic m,Aim a){
   end=m.now()+160;at=a.at;n=a.face;
   Omen.emit(m.p,null,154,Omen.AURA,0,160,at,at.add(n));
  }
  boolean inside(LivingEntity x){
   var delta=x.position().subtract(at);double r=x.getBbWidth()*.5;
   return Math.abs(delta.y)<.8&&Math.abs(n.dot(delta))<.55+r&&Math.abs(delta.x*n.z-delta.z*n.x)<1.50+r;
  }
  void tick(Magic m){
   for(var e:caught.entrySet())if(e.getValue()>m.now()&&!inside(e.getKey())){
    Runes.release(m.p,e.getKey());e.setValue(0L);
   }
   if(caught.size()>=4)return;
   for(var x:Aim.around(m.p,at,2.1,12,null))if(inside(x)&&!caught.containsKey(x)&&Runes.slow(m,x,.15,Trail.chilled(x,40))){
    caught.put(x,m.now()+Trail.chilled(x,40));Omen.impact(m.p,x,154,0);if(caught.size()>=4)return;
   }
  }
  void clear(Magic m){for(var e:caught.entrySet())if(e.getValue()>m.now())Runes.release(m.p,e.getKey());}
 }
 static void tick(Magic m){
  long t=m.now();
  if(!m.bolts.isEmpty())m.bolts.removeIf(b->b.time<t&&b.advance(m));
  if(m.wall!=null&&m.wall.end<=t)m.wall=null;
  if(m.trap!=null){
   if(m.trap.end<=t)m.trap=null;
   else if(!Aim.around(m.p,m.trap.at,.79,1,null).isEmpty())explode(m,m.trap.at,null);
  }
  if(m.field!=null){
   if(m.field.end<=t){m.field.clear(m);m.field=null;}else m.field.tick(m);
  }
  m.bridge.removeIf(Entity::isRemoved);
  if(m.trailEnd>t)trail(m);
  while(!m.trail.isEmpty()&&m.trail.getFirst().end<=t)m.trail.removeFirst();
  if(m.trail.isEmpty()){m.trailHit.clear();return;}
  if(t%2==0){
   var bounds=new AABB(m.trail.getFirst().at,m.trail.getFirst().at);
   for(var s:m.trail)bounds=bounds.minmax(new AABB(s.at,s.at));
   for(var x:m.level.getEntitiesOfClass(LivingEntity.class,bounds.inflate(.9,1,.9),v->Aim.enemy(m.p,v)&&m.trailHit.getOrDefault(v,0L)<=t)){
    for(var s:m.trail)if(Melee.floorGap(s.at,x)<.49&&Math.abs(x.getY()-s.at.y)<.8&&Aim.clearTo(m.p,s.at.add(0,.35,0),x)){
     m.trailHit.put(x,t+20);Runes.damage(m,x,62,m.r(62)==1?1:1.5);break;
    }
   }
  }
 }
}
