package fw.aware;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.bettercombat.api.*;
import net.bettercombat.logic.PlayerAttackHelper;
import java.util.List;

public final class Rhythm {
 boolean pending,off,charged;
 int slot;
 ItemStack main,left;
 LivingEntity victim;
 static boolean eligible(ServerPlayer p){
  return (Melee.rank(p,16)>0||NorthArms.twins(p))&&Melee.pair(p)&&PlayerAttackHelper.isDualWielding(p);
 }
 static boolean primed(ServerPlayer p){
  var state=Melee.state(p);var r=state.rhythm;
  return state.bonus>Melee.now(p)&&r.main==p.getMainHandItem()&&r.left==p.getOffhandItem()
   &&r.slot==p.getInventory().selected&&eligible(p);
 }
 static void send(ServerPlayer p,int phase){
  PacketDistributor.sendToPlayer(p,new Shadow.Fx(p.getId(),13,phase));
 }
 static void reset(ServerPlayer p,Melee.State s){
  if(s.count>0||s.bonus>0)send(p,0);
  s.count=0;s.chain=0;s.bonus=0;s.rhythm.pending=false;s.rhythm.victim=null;
 }
 static void tick(ServerPlayer p,Melee.State s,long t){
  if(s.count==0&&s.bonus==0)return;
  var r=s.rhythm;
  if((s.bonus>0?t>=s.bonus:t>s.chain)||r.main!=p.getMainHandItem()||r.left!=p.getOffhandItem()||
      r.slot!=p.getInventory().selected||!eligible(p))reset(p,s);
 }
 public static void begin(ServerPlayer p,AttackHand h){
  var s=Melee.state(p);var r=s.rhythm;
  r.pending=false;r.charged=false;r.victim=null;
  if(h==null||!eligible(p))return;
  tick(p,s,Melee.now(p));
  r.pending=true;r.off=h.isOffHand();r.charged=s.bonus>Melee.now(p)&&!Duet.cut(h.attack())&&!Counter.cut(h.attack())&&!Lunge.thrust(h.attack());
 }
 public static void end(ServerPlayer p){
  var s=Melee.state(p);var r=s.rhythm;
  if(!r.pending)return;
  r.pending=false;var x=r.victim;r.victim=null;
  if(x==null||!eligible(p)){reset(p,s);Blades11.reset(p);return;}
  Blades11.contact(p,x,r.off);
  ForgeMelee.pair(p,x,r.off);
  if(Melee.rank(p,16)<=0)return;
  long t=Melee.now(p);
  if(s.bonus>t&&!r.charged)return;
  if(r.charged){
   s.bonus=0;
   Steel.impact(p,x,16,r.off?-4:4);
   p.level().playSound(null,x.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.55f,1.6f);
  }
  s.count=s.count>0&&s.chain>=t&&r.off!=s.previous?s.count+1:1;
  s.previous=r.off;s.chain=t+40;
  r.main=p.getMainHandItem();r.left=p.getOffhandItem();r.slot=p.getInventory().selected;
  int phase=s.count;
  if(phase==3){s.bonus=t+60;s.count=0;}
  if(phase==3)Steel.show(p,16,3,p.position(),Steel.face(p));
  send(p,r.off?-phase:phase);
  p.playNotifySound(phase==3?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.PLAYERS,phase==3?.6f:.26f,.74f+phase*.23f);
 }
 public static boolean fast(WeaponAttributes.Attack a){return a!=null&&"frosteye:flow_swipe_horizontal_right".equals(a.animation())&&a.upswing()==.335;}
 public static AttackHand hand(Player p,AttackHand h){
  if(h==null||p==null)return h;
  boolean ready=p instanceof ServerPlayer sp?Melee.state(sp).bonus>Melee.now(sp):p.getPersistentData().getLong("fwRhythmUntil")>p.level().getGameTime();
  if(!ready||!Shadow.blade(p)||!Melee.sword(p.getOffhandItem()))return h;
  var a=h.attack();
  var swipe=new WeaponAttributes.Attack(a.conditions(),a.hitbox(),a.damageMultiplier(),a.movementSpeedMultiplier(),a.rangeMultiplier(),a.angle(),.335,"frosteye:flow_swipe_horizontal_right",a.swingSound(),a.impactSound(),List.of());
  return new AttackHand(swipe,h.combo(),h.isOffHand(),h.attributes(),h.itemStack());
 }
}
