package fw.aware;

import net.bettercombat.api.*;
import net.bettercombat.network.Packets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

public final class Counter {
 static boolean available(ServerPlayer p){
  return Shadow.blade(p)&&Loadout.get(p,3)==14&&Melee.funded(p,14);
 }
 static void mark(ServerPlayer p,LivingEntity x,boolean perfect){
  var s=Melee.state(p);
  s.markReady=available(p);
  long until=s.markReady?s.mark:s.readUntil;
  if(until>Melee.now(p))
   PacketDistributor.sendToPlayer(p,new Shadow.Fx(x.getId(),10,(int)(until-Melee.now(p))*(s.markReady?1:-1)));
  else PacketDistributor.sendToPlayer(p,new Shadow.Fx(-1,10,0));
  if(!perfect)return;
  p.level().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_HIT_GROUND,SoundSource.PLAYERS,.53f,1.66f);
  p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.66f,1.34f);
 }
 static void clear(ServerPlayer p){
  var s=Melee.state(p);s.mark=0;s.marked=null;s.perfectUntil=0;s.readUntil=0;s.markReady=false;PacketDistributor.sendToPlayer(p,new Shadow.Fx(-1,10,0));
 }
 static boolean armed(Player p){
  if(p instanceof ServerPlayer sp)return Melee.state(sp).mark>Melee.now(sp)&&available(sp);
  return p.getPersistentData().getLong("fwReplyEnd")>p.level().getGameTime();
 }
 static AttackHand hand(Player p,AttackHand h){
  if(h==null||h.isOffHand()||!Shadow.blade(p)||!armed(p))return h;
  var a=h.attack();
  var cut=new WeaponAttributes.Attack(a.conditions(),WeaponAttributes.HitBoxShape.VERTICAL_PLANE,1,a.movementSpeedMultiplier(),1,47.5,.48,"frosteye:riposte_uppercut_right",a.swingSound(),a.impactSound(),List.of());
  return new AttackHand(cut,h.combo(),false,h.attributes(),h.itemStack());
 }
 public static boolean cut(WeaponAttributes.Attack a){return a!=null&&a.angle()==47.5&&a.upswing()==.48;}
 public static boolean target(Player p,LivingEntity x){
  return x!=null&&x.isAlive()&&x.isPickable()&&!p.isAlliedTo(x)&&p.hasLineOfSight(x)
   &&x.getBoundingBox().distanceToSqr(p.getEyePosition())<=Math.pow(Math.min(3,p.entityInteractionRange()),2)
   // Trace already requires the first body on the aim ray. A second 3D
   // cone to its *centre* rejected a clear hit to the head at arm's length.
   &&x.position().subtract(p.position()).multiply(1,0,1).dot(p.getLookAngle())>=-1.e-5
   &&Lunge.trace(p).victim()==x;
 }
 static Packets.C2S_AttackRequest narrow(ServerPlayer p,Packets.C2S_AttackRequest packet){
  var s=Melee.state(p);int[] ids={};
  if(armed(p)&&Shadow.blade(p)&&p.getInventory().selected==packet.selectedSlot()){
   s.counterTick=Melee.now(p);s.counterId=-1;
   if(p.serverLevel().getEntity(s.marked) instanceof LivingEntity x&&Melee.valid(p,x)&&target(p,x)&&Arrays.stream(packet.entityIds()).anyMatch(i->i==x.getId())){
    ids=new int[]{x.getId()};s.counterId=x.getId();s.perfectReply=s.perfectUntil>Melee.now(p);Melee.pay(p,14);
   }
   clear(p);
  }
  return new Packets.C2S_AttackRequest(packet.comboCount(),packet.isSneaking(),packet.selectedSlot(),ids.length==0?-1:ids[0],ids);
 }
 static void impact(ServerPlayer p,LivingEntity x,boolean perfect){
  if(perfect&&!Crush.fixed(x)){
   var v=x.position().subtract(p.position()).multiply(1,0,1).normalize();
   x.knockback(.38,-v.x,-v.z);
  }
  Steel.impact(p,x,14,perfect?2:1);
  p.level().playSound(null,x.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.64f,.89f);
 }
}
