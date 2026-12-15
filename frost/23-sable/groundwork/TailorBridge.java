package groundwork;

import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public final class TailorBridge {
 public static Predicate<ServerPlayer> upgradeAllowed=p->false;
 private static final String MOD="travelersbackpack", PREFIX="com.tiviacz.travelersbackpack.";
 private static final ResourceLocation STANDARD=ResourceLocation.fromNamespaceAndPath(MOD,"standard");
 private static boolean reported;
 private TailorBridge(){}

 @SuppressWarnings("unchecked")
 private static <T> DataComponentType<T> component(String key){
  return (DataComponentType<T>)BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath(MOD,key));
 }
 private static void warn(Exception e){
  if(!reported){reported=true;System.err.println("FROST SABLE: Traveler's Backpack API unavailable: "+e);}
 }
 private static final class Api {
  static final Method equipped=method("capability.AttachmentUtils","getWearingBackpack",Player.class);
  static final Method items=method("components.BackpackContainerContents","getItems");
  static final Method initialize=method("inventory.BackpackWrapper","initializeSize",ItemStack.class);
  private static Method method(String type,String name,Class<?>...args){
   try{return Class.forName(PREFIX+type).getMethod(name,args);}catch(ReflectiveOperationException e){warn(e);return null;}
  }
 }
 private static boolean standard(ItemStack s){return !s.isEmpty()&&BuiltInRegistries.ITEM.getKey(s.getItem()).equals(STANDARD);}
 private static Set<ItemStack> carried(ServerPlayer p){
  Set<ItemStack> stacks=Collections.newSetFromMap(new IdentityHashMap<>());
  var inv=p.getInventory();
  for(int n=0;n<inv.getContainerSize();n++)if(standard(inv.getItem(n)))stacks.add(inv.getItem(n));
  if(Api.equipped!=null)try{
   if(Api.equipped.invoke(null,p) instanceof ItemStack s&&standard(s))stacks.add(s);
  }catch(ReflectiveOperationException e){warn(e);}
  return stacks;
 }
 public static boolean hasBackpack(ServerPlayer p){return !carried(p).isEmpty();}
 public static int backpackLoad(ServerPlayer p){return read(p,s->true,false);}
 public static int backpackMatching(ServerPlayer p,Predicate<ItemStack> filter){return read(p,filter,true);}
 private static int read(ServerPlayer p,Predicate<ItemStack> want,boolean quantities){
  var key=TailorBridge.<Object>component("backpack_container");
  if(key==null||Api.items==null)return 0;
  int answer=0;
  for(ItemStack pack:carried(p)){
   Object data=pack.get(key);if(data==null)continue;
   try{
    if(Api.items.invoke(data) instanceof Iterable<?> list)for(Object value:list)
     if(value instanceof ItemStack s&&!s.isEmpty()&&want.test(s))answer+=quantities?s.getCount():1;
   }catch(ReflectiveOperationException e){warn(e);}
  }
  return answer;
 }
 private record Fee(Predicate<ItemStack> has,int count){}
 private static Fee item(Item item,int n){return new Fee(s->s.is(item),n);}
 private static final Fee COIN=new Fee(s->s.is(Items.GOLD_NUGGET)&&s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)
   .copyTag().getBoolean("lucky_coin"),1);
 private static final Fee[] BUY={item(Items.LEATHER,8),item(Items.STRING,4),item(Items.CHEST,1),COIN};
 private static final Fee[] ALTER={item(Items.LEATHER,4),item(Items.STRING,2),item(Items.IRON_INGOT,2),COIN};
 private static void say(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
 private static boolean afford(ServerPlayer p,Fee[] cost){
  var inv=p.getInventory();
  for(Fee f:cost){int owed=f.count;for(int n=0;n<36&&owed>0;n++)if(f.has.test(inv.getItem(n)))owed-=inv.getItem(n).getCount();if(owed>0)return false;}
  return true;
 }
 private static void pay(ServerPlayer p,Fee[] cost){
  var inv=p.getInventory();
  for(Fee f:cost){int owed=f.count;for(int n=0;n<36&&owed>0;n++){
   ItemStack s=inv.getItem(n);if(!f.has.test(s))continue;
   int take=Math.min(owed,s.getCount());s.shrink(take);owed-=take;
  }}
 }
 public static void converse(ServerPlayer p,Entity e){if(e instanceof SableTailor tailor)tailor.converse(p);}
 public static void stitch(ServerPlayer p,Entity e){if(e instanceof SableTailor tailor)tailor.stitch(p);}
 public static void service(ServerPlayer p,Entity npc,boolean upgrade){
  if(!(npc instanceof SableTailor tailor)||!SableWorkshop.ID.equals(npc.getUUID())||p.level()!=npc.level()
     ||p.level().dimension()!=Level.OVERWORLD||p.isCreative()||p.isSpectator()||!p.isAlive()||!npc.isAlive()
     ||p.distanceToSqr(npc)>36||!p.hasLineOfSight(npc)||!p.level().getWorldBorder().isWithinBounds(p.blockPosition())
     ||Integrated.freezes(p.level()))return;
  var inv=p.getInventory();var size=TailorBridge.<Integer>component("storage_slots");
  Item item=BuiltInRegistries.ITEM.get(STANDARD);
  if(item==Items.AIR||Api.initialize==null||size==null){say(p,"Соболь: мастерская рюкзаков сейчас недоступна.");return;}
  Fee[] fee=upgrade?ALTER:BUY;
  if(upgrade&&!upgradeAllowed.test(p)){say(p,"Соболь: сначала закончи моё второе задание.");return;}
  ItemStack result;
  if(upgrade){
   var held=p.getMainHandItem();
   if(!standard(held)){say(p,"Соболь: возьми рюкзак в основную руку.");return;}
   if(held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean("frost_sable_expanded")){
    say(p,"Соболь: у этого рюкзака уже есть дополнительный ряд.");return;
   }
   result=held.copy();
  }else{
   if(hasBackpack(p)){say(p,"Соболь: у тебя уже есть походный рюкзак.");return;}
   result=new ItemStack(item);
  }
  if(!afford(p,fee)){say(p,upgrade?"Соболь: нужно 4 кожи, 2 нити, 2 железных слитка и монета удачи.":"Соболь: нужно 8 кожи, 4 нити, сундук и монета удачи.");return;}
  try{Api.initialize.invoke(null,result);}catch(ReflectiveOperationException e){warn(e);return;}
  if(upgrade){
   final int normal=result.getOrDefault(size,0);
   if(normal<=0||normal>63){say(p,"Соболь: у этого рюкзака необычный размер.");return;}
   result.set(size,normal+9);
   CustomData.update(DataComponents.CUSTOM_DATA,result,t->t.putBoolean("frost_sable_expanded",true));
  }
  var before=new ArrayList<ItemStack>(36);
  for(int n=0;n<36;n++)before.add(inv.getItem(n).copy());
  pay(p,fee);
  if(upgrade)inv.setItem(inv.selected,result);
  else if(!inv.add(result)||!result.isEmpty()){
   for(int n=0;n<36;n++)inv.setItem(n,before.get(n));
   inv.setChanged();p.containerMenu.broadcastChanges();say(p,"Соболь: освободи слот в сумке.");return;
  }
  inv.setChanged();p.containerMenu.broadcastChanges();tailor.present(p,upgrade);
  say(p,upgrade?"Соболь добавил девять ячеек. Содержимое осталось внутри.":"Соболь сшил походный рюкзак.");
 }
}
