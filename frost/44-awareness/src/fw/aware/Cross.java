package fw.aware;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.effect.*;
import net.minecraft.sounds.*;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.neoforge.network.PacketDistributor;
import net.bettercombat.logic.PlayerAttackHelper;

final class Cross {
 final long start;
 final ItemStack main,off;
 final Vec3 front;
 final int sign,slot;
 final double right,left;
 int first=-1;
 boolean landed;
 static boolean armed(ServerPlayer p){return Melee.pair(p)&&PlayerAttackHelper.isDualWielding(p);}
 static LivingEntity find(ServerPlayer p,Vec3 front,int side,Cross combo){
  var eye=p.getEyePosition();var axis=front.cross(new Vec3(0,1,0)).normalize();
  LivingEntity best=null;double score=-100;
  for(var x:p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(3.2),q->q!=p&&q.isPickable()&&Melee.valid(p,q))){
   var b=x.getBoundingBox();var d=b.getCenter().subtract(eye);
   if(b.distanceToSqr(eye)>9||d.normalize().dot(front)<.56&&
      (d.multiply(1,0,1).dot(front)<0||b.clip(eye,eye.add(front.scale(3))).isEmpty()))continue;
   double y=eye.y-.36+front.y*d.length();
   if(y<b.minY-.2||y>b.maxY+.2)continue;
   var shoulder=eye.add(0,-.34,0).add(axis.scale(.21*side));
   if(p.level().clip(new ClipContext(shoulder,b.getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
   double weight=front.dot(d.normalize())+.42*side*axis.dot(d.normalize())-.045*d.length();
   if(combo!=null&&x.getId()==combo.first)weight-=2;
   if(weight>score){best=x;score=weight;}
  }
  return best;
 }
 Cross(ServerPlayer p){
  main=p.getMainHandItem();off=p.getOffhandItem();slot=p.getInventory().selected;
  front=p.getLookAngle();sign=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
  right=Melee.base(p)*.65;left=Melee.other(p)*.65;
  start=Melee.now(p);p.getPersistentData().putLong("fwMeleeLock",start+18);
  p.resetAttackStrengthTicker();signal(p,1);
 }
 static void signal(ServerPlayer p,int phase){
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),17,phase));
 }
 void tick(ServerPlayer p,Melee.State s){
  long t=Melee.now(p)-start;
  if(t>=18){s.cross=null;return;}
  if(p.getMainHandItem()!=main||p.getOffhandItem()!=off||p.getInventory().selected!=slot||!armed(p)||p.isUsingItem()||p.isSleeping()||front.dot(p.getLookAngle())<.65){
   signal(p,0);s.cross=null;return;
  }
  if(t==7||t==9)p.level().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.58f,t==7?.96f:1.35f);
  if(t!=9&&t!=11)return;
  boolean second=t==11;
  int side=second?-sign:sign;
  var x=find(p,front,side,second?this:null);if(x==null)return;
  if(!second)first=x.getId();
  boolean same=second&&landed&&x.getId()==first&&x.getLastHurtByMob()==p;
  int old=x.invulnerableTime;s.special=true;
  try{
   if(same)x.invulnerableTime=0;
   if(!Infusion.damage(p,x,second?off:main,(float)(second?left:right)))return;
   if(!landed)Melee.refund(p,22);
   Trials11.cross(p,x);landed=true;
   (second?off:main).hurtAndBreak(1,p,second?EquipmentSlot.OFFHAND:EquipmentSlot.MAINHAND);
   Steel.impact(p,x,22,same?2:side);
   p.level().playSound(null,x.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.55f,second?1.26f:.87f);
   if(second){
    var v=x.position().subtract(p.position()).multiply(1,0,1).normalize();
    if(!Crush.fixed(x))x.knockback(same?.29:.14,-v.x,-v.z);
   }
   if(same){
    x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,1),p);
    p.level().playSound(null,x.blockPosition(),SoundEvents.TRIDENT_HIT_GROUND,SoundSource.PLAYERS,.4f,1.58f);
   }
  }finally{if(same)x.invulnerableTime=Math.max(old,x.invulnerableTime);s.special=false;}
 }
}
