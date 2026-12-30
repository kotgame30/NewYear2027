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

/** A target is picked from the server player's sight line. The network carries just the slot. */
final class Aim {
 final ServerPlayer p;
 final int id,range;
 Vec3 at,look,face;LivingEntity x;
 List<BlockPos> water;
 boolean rime,powder;
 int extra,discount;
 float absorbed;
 long completed=-1;
 String fail;
 Aim(ServerPlayer p,int id){this.p=p;this.id=id;this.range=Arcana.at(id).range();look=p.getLookAngle();face=Steel.face(p);at=p.position();}
 Aim reject(String why){fail=why;return this;}
 static boolean live(ServerPlayer p,LivingEntity x){return x!=null&&x.isAlive()&&!x.isRemoved()&&x.level()==p.level()&&!x.isSpectator();}
 static boolean allied(ServerPlayer p,LivingEntity x){
  return p.isAlliedTo(x)||x instanceof ServerPlayer q&&q!=p&&groundwork.SkillBridge.paired(p,q);
 }
 static boolean enemy(ServerPlayer p,LivingEntity x){
  if(x==p||!live(p,x)||allied(p,x)||x instanceof OwnableEntity pet&&pet.getOwner()==p)return false;
  if(x instanceof Eidolon spirit)return spirit.canBeAttackedBy(p);
  return Melee.opponent(x)&&(!(x instanceof ServerPlayer q)||!q.isCreative()&&p.canHarmPlayer(q)&&p.getServer().isPvpAllowed());
 }
 static boolean friend(ServerPlayer p,LivingEntity x){
  return live(p,x)&&(x==p||x instanceof ServerPlayer&&allied(p,x)||x instanceof Eidolon guide&&guide.guideFor(p));
 }
 static boolean sees(ServerPlayer p,LivingEntity x,double range){
  return live(p,x)&&x.getBoundingBox().distanceToSqr(p.getEyePosition())<=(range+.001)*(range+.001)
    &&(p==x||p.hasLineOfSight(x)||Melee.clear(p,p.getEyePosition(),Omen.middle(x)));
 }
 static boolean clearTo(ServerPlayer p,Vec3 from,LivingEntity x){
  return Melee.clear(p,from,Omen.middle(x))||Melee.clear(p,from,x.getEyePosition());
 }
 static LivingEntity pick(ServerPlayer p,double range,boolean friendly,double pad){
  Vec3 a=p.getEyePosition(),b=a.add(p.getLookAngle().scale(range));
  var ray=p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
  double first=a.distanceToSqr(ray.getLocation())+.00001;LivingEntity best=null;
  for(var x:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(1.2),e->e!=p&&e.isPickable())){
   if(!sees(p,x,range))continue;
   var box=x.getBoundingBox().inflate(pad);
   var contact=box.contains(a)?a:box.clip(a,b).orElse(null);
   if(contact==null||contact.distanceToSqr(a)>=first)continue;
   if(x instanceof Eidolon e&&e.owner()==p&&!e.guideFor(p))continue;
   best=x;first=contact.distanceToSqr(a);
  }
  return (friendly?friend(p,best):enemy(p,best))?best:null;
 }
 static Vec3 floor(ServerPlayer p,Vec3 point,double up,double down){
  Vec3 a=point.add(0,up,0),b=point.add(0,-down,0);
  if(!p.level().hasChunkAt(BlockPos.containing(point)))return null;
  var hit=p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
  if(hit.getType()==HitResult.Type.MISS||hit.getDirection()!=Direction.UP)return null;
  return hit.getLocation().add(0,.008,0);
 }
 static boolean permitted(ServerPlayer p,BlockPos pos){
  var l=p.level();
  return l.hasChunkAt(pos)&&l.getWorldBorder().isWithinBounds(pos)&&!l.isOutsideBuildHeight(pos)&&l.mayInteract(p,pos)&&!groundwork.Groundwork.protects(l,pos);
 }
 static boolean dry(ServerPlayer p,Vec3 at,double width,double height){
  if(at==null)return false;
  var pos=BlockPos.containing(at);
  if(!p.level().hasChunkAt(pos)||!p.level().getFluidState(pos).isEmpty())return false;
  var box=new AABB(at.x-width*.5,at.y+.01,at.z-width*.5,at.x+width*.5,at.y+height,at.z+width*.5);
  return p.level().getWorldBorder().isWithinBounds(box)&&p.level().noCollision(p,box)&&!p.level().getBlockState(BlockPos.containing(at.add(0,-.06,0))).is(Blocks.MAGMA_BLOCK);
 }
 static boolean corridor(ServerPlayer p,Vec3 at){
  if(!dry(p,at,p.getBbWidth(),p.getBbHeight())||!permitted(p,BlockPos.containing(at))||!permitted(p,p.blockPosition())||
     Math.abs(at.y-p.getY())>1.3||p.isPassenger()||p.isFallFlying()||!p.onGround())return false;
  int steps=Math.max(1,(int)Math.ceil(p.position().distanceTo(at)*5));
  for(int j=1;j<=steps;j++){
   var v=p.position().lerp(at,j/(double)steps);
   var g=floor(p,v,.67,.67);
   if(g==null||!permitted(p,BlockPos.containing(g))||door(p,g)||!dry(p,g,p.getBbWidth(),p.getBbHeight()))return false;
  }
  return true;
 }
 static boolean door(ServerPlayer p,Vec3 at){
  for(var pos:BlockPos.betweenClosed(BlockPos.containing(at),BlockPos.containing(at.add(0,2,0)))){
   var block=p.level().getBlockState(pos).getBlock();
   if(block instanceof DoorBlock||block instanceof TrapDoorBlock||block instanceof FenceGateBlock||block instanceof NetherPortalBlock)return true;
  }
  return false;
 }
 static List<LivingEntity> around(ServerPlayer p,Vec3 at,double radius,int limit,LivingEntity exclude){
  var center=at.add(0,.57,0);
  var list=p.level().getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(radius,Math.min(2.5,radius),radius),
   x->x!=exclude&&enemy(p,x)&&Melee.floorGap(at,x)<=radius*radius&&Math.abs(x.getY()-at.y)<=2.35&&clearTo(p,center,x));
  list.sort(Comparator.comparingDouble(e->e.distanceToSqr(at)));
  return list.subList(0,Math.min(limit,list.size()));
 }
 Vec3 ground(double fallback){
  var ray=p.level().clip(new ClipContext(p.getEyePosition(),p.getEyePosition().add(look.scale(range)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
  Vec3 v;
  if(ray.getType()!=HitResult.Type.MISS){
   if(ray.getDirection()==Direction.UP)v=ray.getLocation().add(0,.02,0);
   else v=ray.getLocation().subtract(face.scale(.65));
  }else{
   var hit=pick(p,range,false,.2);
   v=hit==null?p.position().add(face.scale(fallback)):hit.position();
  }
  var g=floor(p,v,.65,2.4);
  if(g==null||g.distanceTo(p.position())>range+.03||!Melee.clear(p,p.getEyePosition(),g.add(0,.16,0)))return null;
  return g;
 }
 boolean wallSpace(){
  if(at==null||p.position().distanceTo(at)<1.12)return false;
  var side=face.cross(new Vec3(0,1,0));
  for(int j=-3;j<=3;j++){
   var v=at.add(side.scale(j*.44));Vec3 g=floor(p,v,.55,.55);
   if(g==null||!dry(p,g,.38,2.16)||door(p,g)||!permitted(p,BlockPos.containing(g)))return false;
  }
  return true;
 }
 boolean unobstructed(){return at!=null&&Melee.clear(p,at.add(0,.15,0),at.add(0,4.2,0));}
 Aim prepare(Magic m){
  long t=m.now();
  switch(id){
   case 41 -> {
    if(m.trap!=null&&m.pair(49,41)&&m.trap.hitBy(p)){at=m.trap.at;rime=true;}
    else{x=pick(p,range,false,.16);at=x==null?p.getEyePosition().add(look.scale(range)):Omen.middle(x);}
   }
   case 47 -> {x=pick(p,range,false,.55);at=x==null?p.getEyePosition().add(look.scale(range)):Omen.middle(x);}
   case 58 -> {x=pick(p,range,false,.15);at=x==null?p.getEyePosition().add(look.scale(range)):Omen.middle(x);}
   case 43,44,49,53,63 -> {
    at=ground(switch(id){case 43->2.6;case 49->3.6;case 53->3.1;default->range-.45;});
    if(at==null)return reject("Наведитесь на видимую поверхность");
    if(id==43&&!wallSpace())return reject("Для стены нужно три свободных блока");
    if((id==49||id==53)&&!permitted(p,BlockPos.containing(at)))return reject("Здесь установка запрещена");
    if(id==49&&!dry(p,at,.3,.2))return reject("Здесь нельзя начертить знак");
    if(id==53&&(!dry(p,at,.6,1.8)||at.distanceTo(p.position())<1))return reject("Нужно место для двойника");
    if(id==63&&!unobstructed())return reject("Над целью слишком мало места");
   }
   case 45,56,57,59,64,65,69,152,156,157 -> {
    x=pick(p,range,false,.16);if(x==null)return reject("Наведитесь на противника");at=Omen.middle(x);
    if(id==45&&m.crack(x)<=t+Arcana.at(id).prep())return reject("Сначала оставьте трещину");
    if(id==156&&m.embers(x)<1)return reject("Нужен ваш поджог");
    if(id==157&&!m.sealed(x))return reject("Нужна ваша печать");
    if(id==152&&!m.bladeReady(x))return reject("Сначала ударьте гравированным клинком");
    if((id==56||id==157)&&Eidolon.spawnPoint(p)==null)return reject("Рядом нет места для призыва");
   }
   case 55 -> {
    x=m.image;if(!sees(p,x,range)||!corridor(p,x.position()))return reject("Нужен двойник и свободный путь к нему");
    at=x.position();
   }
   case 70,71,73,74,158 -> {
    if(!p.isShiftKeyDown())x=pick(p,range,true,.25);
    if(x==null)x=p;at=Omen.middle(x);
    if(id==158&&(Magic.starOn(x)!=null||m.star!=null))return reject("Связь уже действует");
    if((id==74||id==158&&x==p)&&Runes.shielded(x))return reject("На цели уже есть щит");
   }
   case 51 -> {if(Runes.shielded(p))return reject("Щит ещё действует");}
   case 154 -> {
    if(Codex.data(p).getBoolean("bridge")){
     water=IceSpan.route(p);
     if(water.isEmpty())return reject("Нужна открытая вода и безопасный берег");
     at=Vec3.atBottomCenterOf(water.getFirst().above());extra=4*Math.max(0,water.size()-3);
    }else{
     at=ground(3.2);
     if(at==null||!permitted(p,BlockPos.containing(at)))return reject("Укажите открытый участок земли");
     if(!Fields.snow(p,at)){
      if(!NorthIce.powder(p,at,face))return reject("Наведитесь на снег или лёд");
      powder=true;extra=8;
     }
    }
   }
   case 155 -> {if(Eidolon.spawnPoint(p)==null)return reject("Рядом нет места для хранителя");}
   case 62,68,75 -> {}
   default -> {return reject("Эту технику нельзя применить из ячейки");}
  }
  return this;
 }
}
