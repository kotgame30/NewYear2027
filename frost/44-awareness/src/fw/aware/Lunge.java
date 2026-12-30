package fw.aware;
import java.util.*;
import net.bettercombat.api.*;
import net.bettercombat.network.Packets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.sounds.*;
import net.minecraft.core.particles.ParticleTypes;

public final class Lunge {
 static final ResourceLocation RANGE=ResourceLocation.fromNamespaceAndPath("frosteye","lunge");
 public static boolean armed(Player p){
  return p!=null&&p.isAlive()&&!p.isSpectator()&&Shadow.blade(p)&&p.getAttribute(Attributes.ENTITY_INTERACTION_RANGE).getModifier(RANGE)!=null;
 }
 public static boolean thrust(WeaponAttributes.Attack a){
  return a!=null&&a.hitbox()==WeaponAttributes.HitBoxShape.FORWARD_BOX&&a.angle()==12.5&&a.upswing()==.8;
 }
 public static AttackHand hand(Player p,AttackHand h){
  if(p==null||h==null||h.isOffHand())return h;
  if(!armed(p))return Duet.hand(p,Counter.hand(p,h));
  var a=h.attack();
  String name=h.attributes().isTwoHanded()?"frosteye:pole_stab":"frosteye:point_stab";
  var jab=new WeaponAttributes.Attack(a.conditions(),WeaponAttributes.HitBoxShape.FORWARD_BOX,1,a.movementSpeedMultiplier(),1,12.5,.8,name,a.swingSound(),a.impactSound(),List.of());
  return new AttackHand(jab,h.combo(),false,h.attributes(),h.itemStack());
 }
 public record Trace(LivingEntity victim,Vec3 end){}
 public static Trace trace(Player p){
  var start=p.getEyePosition();double reach=Math.min(3.5,p.entityInteractionRange());
  Vec3 end=start.add(p.getLookAngle().scale(reach));
  var wall=p.level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
  end=wall.getLocation();
  LivingEntity first=null;double best=start.distanceToSqr(end);
  for(var x:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(start,end).inflate(.16),v->v!=p&&v.isAlive()&&!v.isSpectator()&&v.isPickable()&&!p.isPassengerOfSameVehicle(v))){
   var box=x.getBoundingBox().inflate(.075,.035,.075);
   var pos=box.contains(start)?start:box.clip(start,end).orElse(null);
   if(pos==null||x.getBoundingBox().distanceToSqr(start)>reach*reach)continue;
   double d=pos.distanceToSqr(start);
   if(d<best&&p.hasLineOfSight(x)){best=d;first=x;}
  }
  return new Trace(first,start.add(p.getLookAngle().scale(Math.sqrt(best))));
 }
 public static Packets.C2S_AttackRequest narrow(ServerPlayer p,Packets.C2S_AttackRequest packet,AttackHand hand){
  if(hand!=null&&Duet.cut(hand.attack()))return Duet.narrow(p,packet);
  if(hand!=null&&Counter.cut(hand.attack()))return Counter.narrow(p,packet);
  if(hand==null||!thrust(hand.attack()))return packet;
  int[] ids={};
  if(armed(p)&&Melee.funded(p,13)&&Loadout.get(p,3)==13&&p.getInventory().selected==packet.selectedSlot()){
   var hit=trace(p);var x=hit.victim();
   if(x!=null&&Melee.valid(p,x)&&Arrays.stream(packet.entityIds()).anyMatch(i->i==x.getId()))ids=new int[]{x.getId()};
   var s=Melee.state(p);s.thrustTick=Melee.now(p);s.thrustId=ids.length==0?-1:ids[0];s.point=hit.end();
   s.longPoint=x!=null&&x.getBoundingBox().distanceToSqr(p.getEyePosition())>9;
   Melee.pay(p,13);
   Steel.show(p,13,0,p.getEyePosition(),hit.end().subtract(p.getEyePosition()));
   p.level().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THROW.value(),SoundSource.PLAYERS,.33f,1.72f);
  }
  return new Packets.C2S_AttackRequest(packet.comboCount(),packet.isSneaking(),packet.selectedSlot(),ids.length==0?-1:ids[0],ids);
 }
 static void contact(ServerPlayer p,Vec3 point,boolean edge){
  var l=p.serverLevel();
  Steel.show(p,13,edge?2:1,point,p.getLookAngle());
  if(edge)p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.43f,1.53f);
  l.playSound(null,point.x,point.y,point.z,SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.62f,1.31f);
 }
}
