package fw.aware;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.network.PacketDistributor;

final class Guard {
 Vec3 direction=Vec3.ZERO;
 long last=-100;
 int still;
 Vec3 anchor;
 // Standing firm for half a second protects the shield itself. The bonus is
 // lost immediately on lowering, stepping or leaving the ground.
 void plant(ServerPlayer p,boolean up){
  if(!up||!p.onGround()||p.isPassenger()){anchor=null;still=0;return;}
  if(anchor==null||anchor.distanceToSqr(p.position())>.0049){anchor=p.position();still=0;}
  else if(still<10&&++still==10){
   Steel.local(p,18,0); // brief, private cue for the next strong block
  }
 }
 static boolean active(ServerPlayer p){
  return p.isBlocking()&&p.getUseItem().canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHIELD_BLOCK)
    &&!p.getCooldowns().isOnCooldown(p.getUseItem().getItem());
 }
 static void walk(ServerPlayer p,int rank){
  // Vanilla movement while using a shield is 20%. Recover 25/50% of the missing 80%.
  Melee.modifier(p,Attributes.MOVEMENT_SPEED,"shield_walk",rank,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
 }
 void hit(ServerPlayer p,LivingShieldBlockEvent e){
  direction=Vec3.ZERO;
  if(!active(p)||Melee.rank(p,18)==0||e.getBlockedDamage()<=0)return;
  Vec3 src=e.getDamageSource().getSourcePosition();
  Vec3 f=p.getLookAngle().multiply(1,0,1).normalize(),side=new Vec3(f.z,0,-f.x);
  direction=src==null?f:src.subtract(p.position()).multiply(1,0,1).normalize();
  double lateral=direction.dot(side);
  boolean planted=still>=10&&anchor!=null&&p.onGround()&&anchor.distanceToSqr(p.position())<=.0049&&e.shieldDamage()>=4;
  if(planted){
   // The vanilla 3-point threshold still applies. Never turn a light hit
   // into a free block by accidentally dropping it under this threshold.
   e.setShieldDamage(Math.max(3,e.shieldDamage()-Melee.rank(p,18)));
   still=0;
  }
  int power=Math.clamp(Math.round(e.getBlockedDamage()*9),24,100);
  if(last==Melee.now(p))return;
  last=Melee.now(p);
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),14,power*201+100+(int)(lateral*100)));
  var at=p.getEyePosition().add(f.scale(.63)).add(side.scale(lateral*.36)).add(0,-.36,0);
  Steel.show(p,18,planted?-power:power,at,direction);
  p.level().playSound(null,p.blockPosition(),SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.PLAYERS,.18f+power*.002f,1.32f-power*.005f);
 }
 boolean matches(ServerPlayer p,LivingKnockBackEvent e){
  return active(p)&&last==Melee.now(p)&&direction.dot(new Vec3(e.getRatioX(),0,e.getRatioZ()).normalize())>.78;
 }
}
