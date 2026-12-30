package fw.aware;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;
import static fw.aware.Alchemy.*;

/** The bottle and the blade stay in their original hands for the whole pour.
 * No inventory reservation or payment survives an interruption. */
@EventBusSubscriber(modid="frosteye")
public final class Infusion {
 static final int TIME=22;
 static final int[] TONES={0xb5ef44,0x6eeaff,0xffcb43,0xcf85ff};
 static boolean oil(int kind){return kind>=8&&kind<12;}
 static InteractionHand opposite(InteractionHand h){return h==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;}
 static int charge(ItemStack s){
  if(!s.has(DataComponents.CUSTOM_DATA)||!Melee.sword(s))return 0;
  var tag=data(s);
  return oil(tag.getInt("fwOil"))?Math.clamp(tag.getInt("fwDose"),0,8):0;
 }
 static int kind(ItemStack s){
  if(!s.has(DataComponents.CUSTOM_DATA)||!Melee.sword(s))return -1;
  var tag=data(s);int k=tag.getInt("fwOil");
  return oil(k)&&tag.getInt("fwDose")>0?k:-1;
 }
 static int doses(ItemStack bottle){return data(bottle).getInt("power")>=2?8:5;}
 private record Pour(InteractionHand hand,int slot,ItemStack bottle,ItemStack edge,long since){
  boolean valid(ServerPlayer p){
   return p.isAlive()&&!p.isSpectator()&&!p.isSleeping()&&p.getInventory().selected==slot&&
    p.getItemInHand(hand)==bottle&&p.getItemInHand(opposite(hand))==edge&&
    !edge.isEmpty()&&Melee.sword(edge)&&!bottle.isEmpty()&&oil(id(bottle))&&
    p.containerMenu==p.inventoryMenu&&!Melee.state(p).busy()&&!Magic.busy(p);
  }
 }
 private static final Map<ServerPlayer,Pour> pours=new WeakHashMap<>();
 static InteractionResultHolder<ItemStack> start(Player player,InteractionHand hand){
  ItemStack s=player.getItemInHand(hand),blade=player.getItemInHand(opposite(hand));
  if(!Melee.sword(blade)){
   if(player instanceof ServerPlayer p)Cloak.msg(p,"Возьмите клинок в другую руку");
   return InteractionResultHolder.fail(s);
  }
  if(!player.isAlive()||player.isSpectator()||player.isSleeping()||player.isUsingItem())return InteractionResultHolder.fail(s);
  // Match client prediction and authority. A held key must not replay a
  // second empty pour when the player still holds a stack after success.
  if(kind(blade)==id(s)&&charge(blade)>=doses(s)&&data(blade).getInt("fwOilQ")>=data(s).getInt("quality")){
   if(player instanceof ServerPlayer p)Cloak.msg(p,"Клинок уже покрыт · "+charge(blade));
   return InteractionResultHolder.fail(s);
  }
  if(player instanceof ServerPlayer p){
   var next=new Pour(hand,p.getInventory().selected,s,blade,Elixir.time(p));
   if(!next.valid(p))return InteractionResultHolder.fail(s);
   pours.put(p,next);
  }
  player.startUsingItem(hand);
  return InteractionResultHolder.consume(s);
 }
 static void pour(ServerPlayer p,ItemStack s,int remaining){
  var pending=pours.get(p);
  if(pending==null||s!=pending.bottle||!pending.valid(p)){
   pours.remove(p);p.stopUsingItem();return;
  }
  int tick=TIME-remaining;
  if(tick==3)cue(p,SoundEvents.BOTTLE_EMPTY,.28f,1.56f);
  if(tick==8)cue(p,SoundEvents.BOTTLE_FILL,.27f,1.32f);
  if(tick==13)cue(p,SoundEvents.POINTED_DRIPSTONE_DRIP_WATER,.36f,1.53f);
 }
 static void cue(ServerPlayer p,SoundEvent sound,float volume,float pitch){
  p.level().playSound(null,p.getX(),p.getEyeY()-.36,p.getZ(),sound,SoundSource.PLAYERS,volume,pitch);
 }
 static void finish(ServerPlayer p,ItemStack s){
  var pending=pours.remove(p);
  if(pending==null||s!=pending.bottle||!pending.valid(p)||Elixir.time(p)-pending.since<TIME-1)return;
  var blade=pending.edge;int count=doses(s),kind=id(s),quality=Math.clamp(data(s).getInt("quality"),0,2);
  CustomData.update(DataComponents.CUSTOM_DATA,blade,v->{v.putInt("fwOil",kind);v.putInt("fwDose",count);v.putInt("fwOilQ",quality);});
  p.getCooldowns().addCooldown(s.getItem(),8);
  cue(p,SoundEvents.GRINDSTONE_USE,.19f,1.67f);
  cue(p,SoundEvents.AMETHYST_BLOCK_CHIME,.33f,kind==9?1.6f:kind==11?.81f:1.13f);
  Cloak.msg(p,recipes[kind].name()+" · "+count+" ударов");
  Elixir.consume(p,s,true);
 }
 @SubscribeEvent public static void end(PlayerTickEvent.Post e){
  if(e.getEntity() instanceof ServerPlayer p&&pours.containsKey(p)){
   var v=pours.get(p);
   if(!p.isUsingItem()||p.getUseItem()!=v.bottle||!v.valid(p)||Elixir.time(p)>v.since+TIME+2){
    pours.remove(p);if(p.getUseItem()==v.bottle)p.stopUsingItem();
   }
  }
 }
 @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)pours.remove(p);}
 @SubscribeEvent public static void guard(AttackEntityEvent e){
  if(e.getEntity().isUsingItem()&&oil(id(e.getEntity().getUseItem())))e.setCanceled(true);
 }

 // Vanilla and Better Combat expose the attacking sword as MAIN_HAND while
 // handling a hit. Our delayed off-hand cuts and released wave do not.
 // Bind only the exact DamageSource, so recursive thorns or procs cannot steal it.
 private record Contact(DamageSource source,ItemStack weapon){}
 private static Contact contact; // server thread exclusively
 static boolean damage(ServerPlayer p,LivingEntity x,ItemStack weapon,float value){
  var source=p.damageSources().playerAttack(p);var previous=contact;
  contact=new Contact(source,weapon);
  try{return x.hurt(source,value);}finally{contact=previous;}
 }
 static ItemStack weapon(ServerPlayer p,DamageSource source){
  return contact!=null&&contact.source==source?contact.weapon:p.getMainHandItem();
 }
 public static boolean slowed(LivingEntity x){
  return !x.level().isClientSide&&x.getPersistentData().getLong("fwSlow")>x.level().getGameTime();
 }
}
