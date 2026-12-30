package fw.aware;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Pierce {
 static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("frosteye");
 static final net.neoforged.neoforge.registries.DeferredItem<SwordItem> DAGGER=ITEMS.register("dagger",()->new SwordItem(Tiers.IRON,new Item.Properties().attributes(SwordItem.createAttributes(Tiers.IRON,2,-1.8f))));
 static final net.neoforged.neoforge.registries.DeferredItem<SwordItem> CLAYMORE=ITEMS.register("northern_claymore",()->new SwordItem(Tiers.IRON,new Item.Properties().durability(620).attributes(SwordItem.createAttributes(Tiers.IRON,6,-3.0f))));
 static final net.neoforged.neoforge.registries.DeferredItem<SwordItem> SHORT=ITEMS.register("short_sword",()->new SwordItem(Tiers.IRON,new Item.Properties().attributes(SwordItem.createAttributes(Tiers.IRON,3,-2.2f))));
 static int rank(ServerPlayer p){return Stealth.effect(p,82);}
 static boolean blade(ServerPlayer p){var s=p.getMainHandItem();return s.is(DAGGER.get())||s.is(SHORT.get())||NorthArms.id(s)==12||NorthArms.id(s)==1;}
 static boolean behind(ServerPlayer p,LivingEntity x){
  Vec3 v=p.position().subtract(x.position()).multiply(1,0,1);
  if(v.lengthSqr()<.01)return false;
  double yaw=Math.toRadians(x instanceof net.minecraft.world.entity.player.Player?x.getYRot():x.yBodyRot);
  return v.normalize().dot(new Vec3(-Math.sin(yaw),0,Math.cos(yaw)))<=-.4999999;
 }
 static boolean available(ServerPlayer p){
  long t=p.level().getGameTime();
  return Loadout.get(p,3)==82&&rank(p)>0&&p.isAlive()&&!p.isSpectator()&&blade(p)&&p.getPersistentData().getLong("fwPierceUntil")<=t&&Smoke.energy(p,t)>=12;
 }
 static class Thrust {
  UUID target;final ItemStack weapon;final int slot;long until;boolean spent;int bonus;
  Thrust(ServerPlayer p,int delay){weapon=p.getMainHandItem();slot=p.getInventory().selected;until=p.level().getGameTime()+delay+4;}
 }
 static final Map<ServerPlayer,Thrust> swings=new WeakHashMap<>();
 static void reset(ServerPlayer p){p.removeTag("fw_pierce1");p.removeTag("fw_pierce2");swings.remove(p);}
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostpierce").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");reset(p);
   if(r>0){Shadow.clear(p);p.removeTag("fw_shadow1");p.removeTag("fw_shadow2");p.addTag("fw_pierce"+r);
    for(Item item:List.of(DAGGER.get(),SHORT.get()))if(!p.getInventory().contains(new ItemStack(item))){
     var stack=new ItemStack(item);p.addItem(stack);if(!stack.isEmpty())p.drop(stack,false);
    }
   }
   Cloak.msg(p,"Укол в слабое место · "+(r==0?"снят":"слот атаки · "+r));return 1;
  })));
 }
 public static void cancel(ServerPlayer p){swings.remove(p);}
 public static void start(ServerPlayer p,int delay,boolean main){
  cancel(p);if(!available(p))return;
  int ticks=Math.clamp(delay,1,14);
  Thrust s=new Thrust(p,ticks);swings.put(p,s);
  if(!main){s.spent=true;return;}
  Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().scale(3.2));
  double best=Double.MAX_VALUE;LivingEntity pick=null;
  for(var x:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(4),x->x!=p&&x.isAlive()&&!x.isSpectator()&&x.isPickable())){
   var hit=x.getBoundingBox().inflate(.12).clip(eye,end);
   if(hit.isPresent()&&eye.distanceToSqr(hit.get())<best){best=eye.distanceToSqr(hit.get());pick=x;}
  }
  if(pick==null||!behind(p,pick)||!p.hasLineOfSight(pick)||!Stealth.target(p,pick)){s.spent=true;return;}
  s.target=pick.getUUID();
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),4,ticks));
  p.level().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THROW.value(),SoundSource.PLAYERS,.34f,1.66f);
 }
 @SubscribeEvent public static void attack(AttackEntityEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p)||!available(p))return;
  var s=swings.get(p);
  if(s==null||p.level().getGameTime()>s.until){start(p,1,true);}

 }
 @SubscribeEvent public static void hit(LivingIncomingDamageEvent e){
  if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||!e.getSource().is(DamageTypes.PLAYER_ATTACK)||!available(p)||e.getAmount()<=0)return;
  var x=e.getEntity();var s=swings.get(p);long t=p.level().getGameTime();
  if(s==null||s.spent||s.until<t||!x.getUUID().equals(s.target)||s.slot!=p.getInventory().selected||s.weapon!=p.getMainHandItem())return;
  s.spent=true;
  if(!behind(p,x)||!Stealth.target(p,x)||!p.hasLineOfSight(x))return;
  s.bonus=rank(p);s.until=t;
  e.setAmount(e.getAmount()*(s.bonus==1?1.1f:1.2f));
 }
 @SubscribeEvent public static void confirm(LivingDamageEvent.Post e){
  if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||!e.getSource().is(DamageTypes.PLAYER_ATTACK))return;
  var x=e.getEntity();var s=swings.get(p);long t=p.level().getGameTime();
  if(s==null||s.bonus==0||s.until!=t||!x.getUUID().equals(s.target))return;
  int r=s.bonus;s.bonus=0;if(e.getNewDamage()<=0)return;
  var d=p.getPersistentData();d.putInt("fwSmokeEnergy",Smoke.energy(p,t)-12);d.putLong("fwSmokeAt",t);Melee.state(p).clockChanged=true;d.putLong("fwPierceUntil",t+140);
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(x,new Shadow.Fx(x.getId(),5,r));
  x.level().playSound(null,x.blockPosition(),SoundEvents.PLAYER_ATTACK_CRIT,SoundSource.PLAYERS,.62f,1.32f);
 }
}
