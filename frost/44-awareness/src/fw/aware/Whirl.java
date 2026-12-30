package fw.aware;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.network.PacketDistributor;

final class Whirl {
 final long start;
 final int rank,sign;
 final ItemStack blade;
 final Vec3 front;
 final double radius,damage;
 final Set<UUID> touched=new HashSet<>();
 boolean paid;
 int landed;
 Whirl(ServerPlayer p,int r){
  start=Melee.now(p);rank=r;radius=2+.5*r;blade=p.getMainHandItem();
  damage=Melee.base(p)*(r==1?.8:.95);
  front=Vec3.directionFromRotation(0,p.getYRot());
  sign=p.getMainArm()==HumanoidArm.RIGHT?-1:1;
  p.getPersistentData().putLong("fwMeleeLock",start+20);
  p.resetAttackStrengthTicker();
  signal(p,r);
  p.level().playSound(null,p.blockPosition(),SoundEvents.ARMOR_EQUIP_IRON.value(),SoundSource.PLAYERS,.38f,.84f);
 }
 static void signal(ServerPlayer p,int r){
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),16,r));
 }
 static double phase(double age){
  double t=Math.clamp((age-11)/5,0,1);
  return t-.34*Math.sin(t*2*Math.PI)/(2*Math.PI);
 }
 // Order contact by the blade's travel, even when the ring contains more
 // enemies than the cap. A nearer enemy behind the blade cannot reserve a hit.
 double travelTo(ServerPlayer p,LivingEntity x){
  var v=x.position().subtract(p.position()).multiply(1,0,1).normalize();
  return (Math.atan2(front.cross(v).y*sign,front.dot(v))+1.24+2*Math.PI)%(2*Math.PI)/(2*Math.PI);
 }
 boolean inReach(ServerPlayer p,LivingEntity x){
  double y=p.getY(.57);
  var b=x.getBoundingBox();
  if(y+.42<b.minY||y-.55>b.maxY||!x.isPickable()||!Melee.valid(p,x))return false;
  var a=new Vec3(p.getX(),y,p.getZ());
  return p.level().clip(new ClipContext(a,b.getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
 }
 void tick(ServerPlayer p,Melee.State s){
  long t=Melee.now(p)-start;
  if(t>=20||p.getMainHandItem()!=blade||p.isUsingItem()||p.isPassenger()||!Shadow.blade(p)){
   if(t<20)signal(p,0);
   s.whirl=null;return;
  }
  if(t==9)p.level().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.95f,.72f);
  if(t<12||t>16)return;
  int limit=2+2*rank;
  var candidates=p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
   x->x!=p&&Melee.floorGap(p.position(),x)<=radius*radius&&inReach(p,x));
  double from=phase(t-1),to=phase(t);
  candidates.removeIf(x->touched.contains(x.getUUID())||travelTo(p,x)<from||travelTo(p,x)>=to);
  candidates.sort(Comparator.<LivingEntity>comparingDouble(x->travelTo(p,x)).thenComparingDouble(p::distanceToSqr));
  int left=limit-touched.size();
  for(var x:candidates){
   if(left<=0)break;
   left--;
   var v=x.position().subtract(p.position()).multiply(1,0,1).normalize();
   touched.add(x.getUUID());
   s.special=true;
   try{
    if(!x.hurt(p.damageSources().playerAttack(p),(float)damage))continue;
    if(!paid){Melee.refund(p,20);paid=true;blade.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);}
    // Each landed hit adds momentum to the sweep. The third and later
    // contacts push out of the circle, never increasing damage or hit count.
    boolean rolling=++landed>=3;
    var push=rolling?v.scale(.96).add(v.z*.28*sign,0,-v.x*.28*sign):v.scale(.84).add(v.z*.54*sign,0,-v.x*.54*sign);
    if(!Crush.fixed(x))x.knockback(rolling?.43:.26,-push.x,-push.z);
    Steel.impact(p,x,20,sign*(rolling?2:1));
    p.level().playSound(null,x.blockPosition(),SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,.32f,.92f+.055f*touched.size());
   }finally{s.special=false;}
  }
 }
}
