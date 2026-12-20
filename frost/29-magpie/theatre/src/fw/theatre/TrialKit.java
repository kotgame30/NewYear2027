package fw.theatre;
import net.minecraft.core.component.DataComponents;
import net.minecraft.commands.Commands;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import java.util.*;

final class TrialKit {
 private static final String KEY="frost_theatre_loan";
 private static final Item[] ARMOR={Items.IRON_HELMET,Items.IRON_CHESTPLATE,Items.IRON_LEGGINGS,Items.IRON_BOOTS};
 private static final EquipmentSlot[] SLOTS={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
 private static final Set<UUID> BORROWERS=new HashSet<>();
 static void register(){NeoForge.EVENT_BUS.addListener(TrialKit::commands);NeoForge.EVENT_BUS.addListener(TrialKit::tick);NeoForge.EVENT_BUS.addListener(TrialKit::toss);NeoForge.EVENT_BUS.addListener(TrialKit::death);}
 private static void commands(RegisterCommandsEvent event){
  event.getDispatcher().register(Commands.literal("trial_leave")
   .requires(c->c.isPlayer() && Theatre.world!=null && c.getLevel()==Theatre.world)
   .executes(c->leave(c.getSource().getPlayerOrException())));
 }
 private static int leave(ServerPlayer p){
  var w=Theatre.world;
  if(w==null||p.level()!=w||!Ragling.ROOM.contains(p.position())||!p.isAlive()||
     p.isPassenger()||groundwork.Integrated.freezes(w))return 0;
  // Stay within the public ticket office. Failure leaves both the kit and the trial intact.
  for(int ring=0;ring<=3;ring++)for(int x=-ring;x<=ring;x++)for(int d=-ring;d<=ring;d++){
   if(Math.max(Math.abs(x),Math.abs(d))!=ring)continue;
   var pos=SnowPlay.at(x,68,d);
   w.getChunk(pos);
   if(!w.getBlockState(pos.below()).isFaceSturdy(w,pos.below(),Direction.UP)||
      !w.getFluidState(pos).isEmpty())continue;
   var v=Vec3.atBottomCenterOf(pos);
   var a=p.getBoundingBox().move(v.subtract(p.position()));
   if(!w.noCollision(p,a)||!w.getEntitiesOfClass(ServerPlayer.class,a,q->!q.isSpectator()).isEmpty())continue;
   p.teleportTo(v.x,v.y,v.z);
   if(p.position().distanceToSqr(v)>.04)return 0;
   p.setDeltaMovement(Vec3.ZERO);
   p.fallDistance=0;
   BORROWERS.remove(p.getUUID());
   reclaim(p);
   p.containerMenu.broadcastChanges();
   w.getEntitiesOfClass(RoomActor.class,Ragling.ROOM.inflate(.5),
      actor->actor.slot==null&&actor.trialOwner(p.getUUID())).forEach(actor->actor.discard());
   return 1;
  }
  p.sendSystemMessage(Component.literal("Выход занят."));
  return 0;
 }
 static boolean valid(ServerPlayer p){
  if(p.isAlive()&&!p.isSpectator()&&!p.isCreative())return true;
  p.sendSystemMessage(Component.literal("Для теста переключись в выживание."));
  return false;
 }
 static boolean available(ServerPlayer p){
  int empty=0,need=has(p,Items.IRON_SWORD)?0:1;
  for(int i=0;i<36;i++)if(p.getInventory().getItem(i).isEmpty())empty++;
  for(int i=0;i<SLOTS.length;i++)if(!has(p,ARMOR[i])&&!p.getItemBySlot(SLOTS[i]).isEmpty())need++;
  if(empty>=need)return true;
  p.sendSystemMessage(Component.literal("Освободи "+(need-empty)+" ячеек инвентаря для тестового комплекта."));
  return false;
 }
 static boolean prepare(ServerPlayer p){
  if(p.level()!=Theatre.world)return false;
  var id=p.getUUID();
  var area=Ragling.ROOM.inflate(.5);
  var rag=Theatre.world.getEntitiesOfClass(Ragling.class,area,e->!e.isRemoved());
  var thread=Theatre.world.getEntitiesOfClass(Threader.class,area,e->!e.isRemoved());
  var stage=Theatre.world.getEntitiesOfClass(StageMob.class,area,e->!e.isRemoved());
  if(rag.stream().anyMatch(e->e.isAlive()&&!e.trialOwner(id))||
     thread.stream().anyMatch(e->e.isAlive()&&!e.trialOwner(id))||
     stage.stream().anyMatch(e->e.isAlive()&&!e.trialOwner(id))){
   p.sendSystemMessage(Component.literal("Другой игрок уже проходит испытание."));
   return false;
  }
  if(!enter(p))return false;
  rag.stream().filter(e->!e.isAlive()||e.trialOwner(id)).forEach(e->e.discard());
  thread.stream().filter(e->!e.isAlive()||e.trialOwner(id)).forEach(e->e.discard());
  stage.stream().filter(e->!e.isAlive()||e.trialOwner(id)).forEach(e->e.discard());
  return true;
 }
 private static boolean enter(ServerPlayer p){
  if(p.level()!=Theatre.world||!valid(p))return false;
  var pos=Ragling.ENTRY;
  Theatre.world.getChunk((int)Math.floor(pos.x/16),(int)Math.floor(pos.z/16));
  if(!Theatre.world.noCollision(p,p.getBoundingBox().move(pos.subtract(p.position())))){
   p.sendSystemMessage(Component.literal("Вход в тестовую комнату занят."));return false;
  }
  p.teleportTo(pos.x,pos.y,pos.z);
  p.fallDistance=0;
  return true;
 }
 private static boolean tagged(ItemStack v){return !v.isEmpty()&&v.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean(KEY);}
 private static boolean has(ServerPlayer p,Item item){
  for(int i=0;i<p.getInventory().getContainerSize();i++){ItemStack v=p.getInventory().getItem(i);if(v.is(item)&&tagged(v))return true;}
  return false;
 }
 private static ItemStack make(Item item){
  var v=new ItemStack(item);var tag=new CompoundTag();tag.putBoolean(KEY,true);
  v.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
  v.set(DataComponents.CUSTOM_NAME,Component.literal("Тестовый комплект"));
  return v;
 }
 static void grant(ServerPlayer p){
  BORROWERS.add(p.getUUID());
  if(!has(p,Items.IRON_SWORD))p.getInventory().add(make(Items.IRON_SWORD));
  for(int i=0;i<SLOTS.length;i++){
   if(has(p,ARMOR[i]))continue;
   var stack=make(ARMOR[i]);
   if(p.getItemBySlot(SLOTS[i]).isEmpty())p.setItemSlot(SLOTS[i],stack);
   else p.getInventory().add(stack);
  }
  p.sendSystemMessage(Component.literal("К кассе: /trial_leave"));
  p.containerMenu.broadcastChanges();
 }
 private static void tick(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0)return;
  boolean outside=p.level()!=Theatre.world||!Ragling.ROOM.contains(p.position());
  if(!outside)return;
  if(!BORROWERS.remove(p.getUUID())&&p.tickCount%100!=0)return;
  reclaim(p);
 }
 private static void reclaim(ServerPlayer p){
  for(int i=0;i<p.getInventory().getContainerSize();i++)if(tagged(p.getInventory().getItem(i)))p.getInventory().setItem(i,ItemStack.EMPTY);
  if(tagged(p.containerMenu.getCarried()))p.containerMenu.setCarried(ItemStack.EMPTY);
 }
 private static void toss(ItemTossEvent e){
  if(tagged(e.getEntity().getItem())){e.getEntity().discard();e.setCanceled(true);}
 }
 private static void death(LivingDropsEvent e){
  if(e.getEntity() instanceof ServerPlayer)e.getDrops().removeIf(x->tagged(x.getItem()));
 }
}