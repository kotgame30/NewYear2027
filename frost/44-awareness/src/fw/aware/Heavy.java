package fw.aware;

import net.bettercombat.api.*;
import net.bettercombat.network.Packets;
import net.bettercombat.logic.PlayerAttackHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import java.util.*;

public final class Heavy {
 LivingEntity primary;
 boolean vanilla,connected,down;
 long finishUntil;
 int rank,sign;
 double radius,half;
 float damage;
 public static boolean blade(AttackHand h){
  return h!=null&&!h.isOffHand()&&h.attributes().isTwoHanded()&&"claymore".equals(h.attributes().category());
 }
 public static boolean wide(AttackHand h){
  return blade(h)&&h.attack().hitbox()==WeaponAttributes.HitBoxShape.HORIZONTAL_PLANE;
 }
 static boolean visible(ServerPlayer p,LivingEntity x,double radius,double half){
  if(!Melee.valid(p,x)||!x.isPickable()||p.isPassengerOfSameVehicle(x))return false;
  Vec3 eye=p.getEyePosition(),look=p.getLookAngle(),delta=x.getBoundingBox().getCenter().subtract(eye);
  if(x.getBoundingBox().distanceToSqr(eye)>radius*radius)return false;
  if(delta.horizontalDistanceSqr()>.001&&look.horizontalDistanceSqr()>.001&&
    (delta.x*look.x+delta.z*look.z)<Math.cos(half)*delta.horizontalDistance()*look.horizontalDistance())return false;
  double y=eye.y-.35+look.y*Math.min(radius,delta.length());
  if(y<x.getBoundingBox().minY-.24||y>x.getBoundingBox().maxY+.24)return false;
  return p.level().clip(new ClipContext(eye,x.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
 }
 public static Packets.C2S_AttackRequest begin(ServerPlayer p,Packets.C2S_AttackRequest req,AttackHand h){
  var s=Melee.state(p).heavy;s.primary=null;
  // Precision moves already intersected the first hitbox along the aim ray.
  // Applying the ordinary swing cone to its centre again drops valid tip hits
  // near a shoulder, especially when using the two-handed thrust animation.
  if(h!=null&&(Lunge.thrust(h.attack())||Counter.cut(h.attack())||Duet.cut(h.attack())))return req;
  if(!blade(h)||!Shadow.blade(p)||!p.getMainHandItem().is(h.itemStack().getItem()))return req;
  s.down=!wide(h);
  s.rank=wide(h)?Melee.rank(p,17):0;
  if(s.rank==0&&!p.getMainHandItem().is(Pierce.CLAYMORE.get()))return req;
  s.sign=(h.attack().animation().endsWith("left")?-1:1)*(p.getMainArm()==HumanoidArm.RIGHT?1:-1);
  s.radius=Math.min(3.75,PlayerAttackHelper.getRangeForItem(p,p.getMainHandItem())*h.attack().rangeMultiplier());
  s.half=Math.toRadians(Math.min(180,h.attack().angle()+(s.rank==1?20:s.rank==2?35:0))/2);
  s.vanilla=s.connected=false;s.damage=0;
  double best=-Double.MAX_VALUE;
  for(int id:req.entityIds()){
   if(!(p.serverLevel().getEntity(id) instanceof LivingEntity x)||!visible(p,x,s.radius,s.half))continue;
   Vec3 v=x.getBoundingBox().getCenter().subtract(p.getEyePosition());
   double score=(req.cursorTarget()==id?3:0)+v.normalize().dot(p.getLookAngle())-.012*v.length();
   if(score>best){s.primary=x;best=score;}
  }
  int id=s.primary==null?-1:s.primary.getId();
  return new Packets.C2S_AttackRequest(req.comboCount(),req.isSneaking(),req.selectedSlot(),id,id<0?new int[]{}:new int[]{id});
 }
 static void sweep(ServerPlayer p,SweepAttackEvent e){
  var s=Melee.state(p);long t=Melee.now(p);
  if(s.thrustTick==t||s.counterTick==t||s.duet.contact==t){e.setSweeping(false);return;}
  var h=s.heavy;
  if(h.primary!=null&&h.primary==e.getTarget()){h.vanilla=e.isSweeping();e.setSweeping(false);}
 }
 public static void end(ServerPlayer p){
  var s=Melee.state(p);var h=s.heavy;var main=h.primary;h.primary=null;
  if(main==null||!h.connected||h.damage<=0)return;
  if(h.down&&h.finishUntil>Melee.now(p)&&Melee.rank(p,17)>0){
   h.finishUntil=0;
   var dir=main.position().subtract(p.position()).normalize();
   if(!Crush.fixed(main))main.knockback(.42,-dir.x,-dir.z);
   Steel.impact(p,main,17,2);
   p.level().playSound(null,main.blockPosition(),SoundEvents.MACE_SMASH_GROUND,SoundSource.PLAYERS,.53f,1.2f);
  }else spark(p,main,true);
  if(h.rank==0)return;
  double ratio=h.rank==1?.4:.6;
  var list=p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(h.radius),x->x!=main&&visible(p,x,h.radius,h.half));
  list.sort(Comparator.comparingDouble(x->x.distanceToSqr(main)));
  int count=0;
  for(var x:list){
   double raw=h.damage*ratio;
   if(h.vanilla&&main.getBoundingBox().inflate(1,.25,1).intersects(x.getBoundingBox()))
    raw=Math.max(raw,1+p.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO)*h.damage);
   s.special=true;
   try{
    if(x.hurt(p.damageSources().playerAttack(p),(float)raw)){
     var dir=x.position().subtract(p.position()).normalize();
     if(!Crush.fixed(x))x.knockback(h.rank==1?.22:.32,-dir.x+h.sign*dir.z*.34,-dir.z-h.sign*dir.x*.34);
     h.finishUntil=Melee.now(p)+50;
     Trials11.heavy(p,main,x);spark(p,x,false);
    }
   }finally{s.special=false;}
   if(++count==2)break;
  }
 }
 static void spark(ServerPlayer p,LivingEntity x,boolean primary){
  Steel.impact(p,x,17,primary?Melee.state(p).heavy.sign:0);
  if(primary)p.level().playSound(null,x.blockPosition(),SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,.74f,.68f);
 }
}
