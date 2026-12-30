package fw.aware;
import java.util.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public class Rush {
 record Request() implements CustomPacketPayload{
  static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","rush"));
  public Type<Request> type(){return TYPE;}
 }
 record Wind(long end,LivingEntity target,Vec3 origin,Vec3 dir,double distance,net.minecraft.world.item.ItemStack weapon){}
 static final Map<ServerPlayer,Wind> runs=new WeakHashMap<>();
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostrush").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,1)).executes(c->{
   var p=c.getSource().getPlayerOrException();p.removeTag("fw_rush");runs.remove(p);
   if(getInteger(c,"rank")==1)p.addTag("fw_rush");
   Cloak.msg(p,"Теневой наскок · "+getInteger(c,"rank"));return 1;
  })));
 }
 static boolean valid(ServerPlayer p,LivingEntity t){
  return Stealth.target(p,t);
 }
 static boolean grounded(ServerPlayer p){
  return p.onGround()&&!p.isPassenger()&&!p.isSleeping()&&!p.isInWaterOrBubble()&&!p.isInLava()&&!p.isFallFlying()&&!p.getAbilities().flying;
 }
 // A movement update may temporarily clear onGround while the feet
 // are already touching a slab. Check the collision surface at impact.
 static boolean planted(ServerPlayer p){
  if(p.isPassenger()||p.isSleeping()||p.isInWaterOrBubble()||p.isInLava()||p.isFallFlying()||p.getAbilities().flying||p.getDeltaMovement().y>.025)return false;
  var foot=p.getBoundingBox();
  return !p.level().noBlockCollision(p,new AABB(foot.minX+.02,foot.minY-.035,foot.minZ+.02,foot.maxX-.02,foot.minY+.001,foot.maxZ-.02));
 }
 static void start(ServerPlayer p){
  if(!p.isAlive()||p.isRemoved()||p.isSpectator()||runs.containsKey(p))return;
  long now=p.level().getGameTime();var d=p.getPersistentData();
  long left=Math.max(d.getLong("fwRushUntil"),Math.max(d.getLong("fwSharedDashUntil"),d.getLong("fwStealthAfterMelee")))-now;
  int energy=Smoke.energy(p,now);
  String fail=Stealth.effect(p,87)==0?"Навык не изучен":left>0?"Теневой наскок · "+((left+19)/20)+" с":!Shadow.blade(p)?"Возьмите клинок":!grounded(p)?"Нужна опора под ногами":p.isUsingItem()||Knife.pending.containsKey(p)||p.getAttackStrengthScale(.5f)<.95?"Дождитесь готовности оружия":energy<30?"Не хватает выносливости":null;
  if(fail!=null){Cloak.msg(p,fail);return;}
  Vec3 a=p.getEyePosition(),v=p.getLookAngle().scale(3+p.entityInteractionRange());
  var h=ProjectileUtil.getEntityHitResult(p.level(),p,a,a.add(v),p.getBoundingBox().expandTowards(v).inflate(1),x->x instanceof LivingEntity&&x!=p&&x.isPickable()&&!x.isSpectator(),.04f);
  if(h==null||!(h.getEntity() instanceof LivingEntity t)||!Stealth.visible(p,t)){
   Cloak.msg(p,"Наведитесь на видимого противника");return;
  }
  Vec3 off=t.position().subtract(p.position()).multiply(1,0,1),dir=off.normalize();
  double dist=Dash.stride(p,0,dir,Math.clamp(off.length()-t.getBbWidth()/2-1.05,0,3));
  if(dist<.25){Cloak.msg(p,"Нет места для разгона");return;}
  Recover.interrupt(p);Cloak.stop(p);Shadow.clear(p);Pierce.cancel(p);
  runs.put(p,new Wind(now+Dash.ticks(0,dist)+1,t,p.position(),dir,dist,p.getMainHandItem()));
  var state=Melee.state(p);state.stepOrigin=null;state.stepBonus=0;
  Melee.state(p).clockChanged=true;d.putLong("fwRushUntil",now+Trail.cooldown(p,87,360));Weave.dodge(p);d.putLong("fwSharedDashUntil",now+200);
  d.putInt("fwSmokeEnergy",energy-30);d.putLong("fwSmokeAt",now);
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Dash.Run(p.getId(),dir.x,dir.z,dist));
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),7,0));
  p.level().playSound(null,p.blockPosition(),SoundEvents.BREEZE_SLIDE,SoundSource.PLAYERS,.6f,.87f);
 }
 @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  Wind w=runs.get(p);if(w==null)return;
  var t=w.target;long dt=w.end-p.level().getGameTime();
  Vec3 travel=p.position().subtract(w.origin);
  double progress=travel.dot(w.dir);
  if(!p.isAlive()||p.isSpectator()||Stealth.effect(p,87)==0||p.isUsingItem()||p.getMainHandItem()!=w.weapon||!Shadow.blade(p)||!valid(p,t)
    ||Math.abs(travel.y)>1.25||Math.abs(travel.x*w.dir.z-travel.z*w.dir.x)>.65
    ||progress<-.45||progress>w.distance+.42||dt< -4){runs.remove(p);return;}
  if(dt==2)PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),2,2));
  // Wait briefly for movement packets. Standing still is never an attack.
  if(dt>0||progress<Math.max(.15,w.distance*.72))return;
  runs.remove(p);
  p.level().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.57f,1.12f);
  Vec3 eye=p.getEyePosition(),toward=t.getBoundingBox().getCenter().subtract(eye);
  if(!planted(p)||!p.hasLineOfSight(t)||t.getBoundingBox().distanceToSqr(eye)>Math.pow(p.entityInteractionRange(),2)||toward.normalize().dot(p.getLookAngle())<.48||p.getAttackStrengthScale(.5f)<.95)return;
  var intervening=ProjectileUtil.getEntityHitResult(p.level(),p,eye,eye.add(toward),p.getBoundingBox().expandTowards(toward).inflate(1),
   x->x instanceof LivingEntity&&x!=p&&x.isPickable()&&!x.isSpectator(),.02f);
  if(intervening==null||intervening.getEntity()!=t)return;
  Shadow.clear(p);Pierce.cancel(p);p.resetAttackStrengthTicker();
  if(t.hurt(p.damageSources().playerAttack(p),(float)(p.getAttributeValue(Attributes.ATTACK_DAMAGE)*1.2))){
   w.weapon.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
   PacketDistributor.sendToPlayersTrackingEntityAndSelf(t,new Shadow.Fx(t.getId(),3,1));
   p.level().playSound(null,t.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.58f,.87f);
  }
 }
}
