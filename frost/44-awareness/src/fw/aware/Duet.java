package fw.aware;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.sounds.*;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.neoforge.network.PacketDistributor;
import net.bettercombat.api.*;
import net.bettercombat.network.Packets;
import net.bettercombat.logic.PlayerAttackHelper;

public final class Duet {
 static final class Combo {
  boolean enabled;
  long contact=-1;
  int target=-1,slot;
  ItemStack main,off;
  double leftDamage,rightDamage;
 }
 static boolean available(ServerPlayer p){
  return Melee.pair(p)&&Loadout.get(p,3)==15&&Melee.funded(p,15)&&PlayerAttackHelper.isDualWielding(p);
 }
 static void sync(ServerPlayer p,Melee.State s){
  boolean active=available(p);
  var c=s.duet;
  if(c.enabled!=active||active&&p.tickCount%60==0){
   c.enabled=active;
   PacketDistributor.sendToPlayer(p,new Shadow.Fx(p.getId(),11,active?1:0));
  }
 }
 public static boolean cut(WeaponAttributes.Attack a){return a!=null&&a.angle()==65.25&&a.upswing()==.68;}
 static AttackHand hand(Player p,AttackHand h){
  if(!(p instanceof ServerPlayer sp?available(sp):p.getPersistentData().getBoolean("fwDuet")&&Shadow.blade(p)&&Melee.sword(p.getOffhandItem())))return h;
  var a=h.attack();
  var cut=new WeaponAttributes.Attack(a.conditions(),WeaponAttributes.HitBoxShape.HORIZONTAL_PLANE,1,a.movementSpeedMultiplier(),1,65.25,.68,"frosteye:duet_slash_horizontal_right",a.swingSound(),a.impactSound(),List.of());
  return new AttackHand(cut,h.combo(),false,h.attributes(),h.itemStack());
 }
 public static LivingEntity target(Player p){
  var eye=p.getEyePosition();double range=Math.min(3,p.entityInteractionRange());
  Vec3 end=eye.add(p.getLookAngle().scale(range));
  end=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
  LivingEntity first=null;double best=eye.distanceToSqr(end);
  for(var x:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(.22),q->q!=p&&q.isAlive()&&q.isPickable()&&!q.isSpectator()&&!p.isPassengerOfSameVehicle(q))){
   var box=x.getBoundingBox().inflate(.2,.07,.2);
   var point=box.contains(eye)?eye:box.clip(eye,end).orElse(null);
   if(point==null||x.getBoundingBox().distanceToSqr(eye)>range*range)continue;
   if(eye.distanceToSqr(point)<best){best=eye.distanceToSqr(point);first=x;}
  }
  return first!=null&&Melee.opponent(first)&&!p.isAlliedTo(first)&&p.hasLineOfSight(first)?first:null;
 }
 static Packets.C2S_AttackRequest narrow(ServerPlayer p,Packets.C2S_AttackRequest req){
  int[] ids={};
  if(available(p)&&p.getInventory().selected==req.selectedSlot()&&!p.isUsingItem()&&p.getAttackStrengthScale(.5f)>=.7f){
   var s=Melee.state(p);var c=s.duet;var x=target(p);
   c.contact=Melee.now(p);c.target=-1;
   if(x!=null&&Melee.valid(p,x)&&Arrays.stream(req.entityIds()).anyMatch(i->i==x.getId())){
    c.target=x.getId();ids=new int[]{c.target};
    c.main=p.getMainHandItem();c.off=p.getOffhandItem();c.slot=p.getInventory().selected;
    int r=Melee.rank(p,15);
    double main=Melee.base(p),off=Melee.other(p),cap=Math.max(main,off)*(r==1?.60:.65);
    c.rightDamage=Math.min(main,cap);c.leftDamage=Math.min(off,cap);
    s.second=15;s.firstHit=false;s.victim=x.getUUID();s.next=c.contact+6;
    Melee.pay(p,15);
   }
  }
  return new Packets.C2S_AttackRequest(req.comboCount(),req.isSneaking(),req.selectedSlot(),ids.length==0?-1:ids[0],ids);
 }
 static void follow(ServerPlayer p,Melee.State s,long t){
  var c=s.duet;
  if(!Melee.pair(p)||p.getMainHandItem()!=c.main||p.getOffhandItem()!=c.off||c.slot!=p.getInventory().selected||Loadout.get(p,3)!=15||p.isUsingItem()||p.isSleeping()){
   s.second=0;return;
  }
  if(t==s.next-4){
   PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),12,4));
   p.level().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.43f,1.42f);
  }
  if(t<s.next)return;
  s.second=0;var x=target(p);
  if(x==null||!x.getUUID().equals(s.victim)||!Melee.valid(p,x))return;
  int old=x.invulnerableTime;s.special=true;
  boolean same=s.firstHit&&x.getLastHurtByMob()==p;
  try{
   if(same)x.invulnerableTime=0;
   if(Infusion.damage(p,x,c.off,(float)c.leftDamage)){
    impact(p,x,true);Melee.refund(p,15);
    c.off.hurtAndBreak(1,p,EquipmentSlot.OFFHAND);
   }
  }finally{if(same)x.invulnerableTime=Math.max(old,x.invulnerableTime);s.special=false;}
 }
 static void impact(ServerPlayer p,LivingEntity x,boolean left){
  Steel.impact(p,x,15,left?-1:1);
  p.level().playSound(null,x.blockPosition(),left?SoundEvents.PLAYER_ATTACK_CRIT:SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,.54f,left?1.26f:.87f);
 }
}
