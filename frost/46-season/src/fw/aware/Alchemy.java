package fw.aware;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.inventory.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Alchemy {
 static final int[] COLOURS={0xff9d23,0xff3926,0x337bff,0xff3875,0xc45aff,0x93bad9,0x21eac7,0xb5ee27,0xa9d521,0x49daff,0xffcf44,0x963bdf,0xffb519,0xff5311,0x91cf27,0xff6997};
 static final String KEY="fwAlchemy";
 static final String[] skills={"","Основы алхимии","Боевые настойки","Противоядие","Бережливая варка","Устойчивый организм","Полевая перевязка","Алхимическая сумка","Оружейные масла","Экстренная помощь","Точный состав","Метательные колбы","Отравленный клинок","Катализатор","Концентрация эссенций","Великий синтез"};
 static final String[] text={"","Анализ образцов и настойка тепла","Адреналин и зрение / кожа и призрак","Выведение яда / также слабости","Скидка на топливо каждые 3 / 2 варки","Нагрузка −20% / −40%","Бальзам себе · 4 / 5 HP за 2 / 1,25 с","9 / 18 ячеек для припасов","Мороз / паралич и подавление маны","Сразу остановите кровь · 6 HP через 2 с","Сила или время +15% / +30%","Лечение и яд / кислота и огонь","Яд на 5 / 8 попаданий","Радиус 3 / 3,5 блока вместо 2,5","Эфир и адреналин +10 / 20 ед.","Два разных эликсира в одном"};
 static final int[][] need={{},{},{1},{1},{10},{1},{3},{1},{12},{6,5},{1},{2},{3},{11},{2},{10,14}};
 static int cost(int i){return cost(i,0);}
 static int cost(int i,int rank){return northatlas.SeasonRates.price(i==16?143:90+i,rank);}
 static int max(int i){return i==1||i==9||i==15?1:2;}
 static CompoundTag state(ServerPlayer p){var d=p.getPersistentData();if(!d.contains(KEY))d.put(KEY,new CompoundTag());return d.getCompound(KEY);}
 static int r(ServerPlayer p,int i){return state(p).getInt("r"+i);}
 static boolean learn(ServerPlayer p,int i){
  if(i<1||i>15||r(p,i)>=max(i))return false;
  for(int k:need[i])if(r(p,k)<(k==6||i==15&&k==10?2:1))return false;
  if(!northatlas.AtlasPoints.chargeAlchemy(p,cost(i,r(p,i))))return false;

  state(p).putInt("r"+i,r(p,i)+1);if(i==6)NightGear.sync(p);p.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.35f,1.35f);return true;
 }
 record Recipe(String name,int skill,int rank,Item ingredient,int load,String info){}
 static final Recipe[] recipes={
 new Recipe("Морозостойкость",1,1,Items.MAGMA_CREAM,10,"Защита от замерзания · 60 с"),
 new Recipe("Адреналин",2,1,Items.SUGAR,30,"+35 выносливости"),
 new Recipe("Эфир",14,1,Items.LAPIS_LAZULI,25,"+35 маны"),
 new Recipe("Кровоостанавливающий бальзам",1,1,Items.HONEYCOMB,15,"Остановка кровотечения · +4 HP"),
 new Recipe("Призрачная настойка",2,2,Items.PHANTOM_MEMBRANE,35,"Маскировка · 6 с · общий откат"),
 new Recipe("Каменная кожа",2,2,Items.IRON_INGOT,35,"Физический урон −20% · 20 с"),
 new Recipe("Зрение охотника",2,1,Items.GOLDEN_CARROT,15,"Ночное зрение и яркие следы · 60 с"),
 new Recipe("Противоядие",3,1,Items.SPIDER_EYE,10,"Снимает яд · II также слабость"),
 new Recipe("Змеиный яд",12,1,Items.FERMENTED_SPIDER_EYE,0,"Яд и кровотечение · 4 с"),
 new Recipe("Морозное масло",8,1,Items.SNOWBALL,0,"Замедление II · 4 с"),
 new Recipe("Парализующее масло",8,2,Items.PUFFERFISH,0,"Скорость атаки −30% · 5 с"),
 new Recipe("Глушащее масло",8,2,Items.AMETHYST_SHARD,0,"Восстановление маны −50% · 8 с"),
 new Recipe("Кислотная колба",11,2,Items.SLIME_BALL,0,"Броня −6 · 6 с"),
 new Recipe("Зажигательная колба",11,2,Items.FIRE_CHARGE,0,"Поджигает врагов в области"),
 new Recipe("Ядовитая колба",11,1,Items.POISONOUS_POTATO,0,"Облако яда"),
 new Recipe("Лечебная колба",11,1,Items.GLISTERING_MELON_SLICE,0,"Одна доза для вас")};
 static final List<net.neoforged.neoforge.registries.DeferredItem<Item>> items=new ArrayList<>();
 static {for(int i=0;i<16;i++){int k=i;items.add(Pierce.ITEMS.register("elixir_"+i,()->new Elixir(k)));}}
 static void init(){}
 static int id(ItemStack s){return s.getItem() instanceof Elixir a?a.id:-1;}
 static CompoundTag data(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
 static ItemStack label(ItemStack s,String title,String...lines){
  s.set(DataComponents.CUSTOM_NAME,Component.literal(title).withStyle(net.minecraft.ChatFormatting.GOLD).withStyle(st->st.withItalic(false)));
  List<Component> lore=new ArrayList<>();for(String line:lines)lore.add(Component.literal(line).withStyle(st->st.withItalic(false).withColor(0xa6e5ec)));
  s.set(DataComponents.LORE,new ItemLore(lore));return s;
 }
 static String detail(ServerPlayer p,int i){
  int q=r(p,10),b=r(p,14),rank=r(p,recipes[i].skill);
  if(i==3)return "Остановка крови · +"+(r(p,6)==0?Elixir.scaled(4,q):r(p,6)==1?4:5)+" HP";
  return detail(i,q,b,rank);
 }
 static String detail(int i,int q,int b,int rank){
  int duration=Elixir.scaled(switch(i){case 0,6->1200;case 4->120;case 5->400;case 10->100;case 11->160;default->80;},q);
  String span=String.format(Locale.ROOT,"%.1f с",duration/20f);
  return switch(i){
   case 0->"От замерзания · "+span;
   case 1->"Выносливость +"+Elixir.scaled(35+10*b,q);
   case 2->"Мана +"+Elixir.scaled(35+10*b,q);
   case 3->"Остановка крови · +"+Elixir.scaled(4,q)+" HP";
   case 15->"Одна доза · 4 HP за касание · 4 с";
   case 4->"Маскировка · "+span;
   case 5->"Физический урон −20% · "+span;
   case 6->"Ночное зрение и следы · "+span;
   case 7->rank==2?"Снимает яд и слабость":"Снимает яд";
   case 8->"Яд и кровотечение · "+span;
   case 9->"Замедление II · "+span;
   case 10->"Скорость атаки −30% · "+span;
   case 11->"Игроки · приток маны −50% · "+span;
   default->recipes[i].info+" · зона "+span;
  };
 }
 static ItemStack make(ServerPlayer p,int i,int second){
  var recipe=recipes[i];int q=r(p,10),rank=r(p,recipe.skill),boost=r(p,14),cat=r(p,13);
  ItemStack s=items.get(i).get().getDefaultInstance();
  CustomData.update(DataComponents.CUSTOM_DATA,s,d->{d.putInt("secondaryRank",second<0?0:r(p,recipes[second].skill));d.putInt("form",i);d.putInt("quality",q);d.putInt("power",rank);d.putInt("second",second+1);d.putInt("boost",boost);d.putInt("area",cat);});
  var lines=new ArrayList<String>();lines.add(detail(p,i));if(second>=0)lines.add(detail(p,second));
  lines.add("Качество · "+new String[]{"обычное","тонкое","совершенное"}[q]);
  if(i>=12)lines.add("Радиус · "+(2.5+.5*cat)+" бл.");
  else if(i>=8){lines.add("Клинок в другой руке · "+(rank==2?8:5)+" ударов");lines.add("Удерживайте ПКМ · 1,1 с");}
  else lines.add("Нагрузка · "+(recipe.load+(second<0?0:recipes[second].load)));
  lines.add("Мастер · "+p.getGameProfile().getName());
  return label(s,recipe.name+(second<0?"":" + "+recipes[second].name),lines.toArray(String[]::new));
 }
 static boolean plain(ItemStack s,Item item){return s.is(item)&&s.getComponentsPatch().isEmpty();}
 static int find(ServerPlayer p,java.util.function.Predicate<ItemStack> test){
  for(int i=0;i<36;i++)if(test.test(p.getInventory().getItem(i)))return i;return -1;
 }
 static boolean freeFuel(ServerPlayer p){
  int rank=r(p,4);return rank>0&&(state(p).getInt("made")+1)%(4-rank)==0;
 }
 static String brew(ServerPlayer p,int i,int second){return prepare(p,i,second,true);}
 static String prepare(ServerPlayer p,int i,int second,boolean commit){
  if(!p.isAlive()||p.isSpectator())return "Варка недоступна";
  if(i<0||i>=16||second < -1||second>=8||second==i)return "Неверная смесь";
  var a=recipes[i];if(r(p,a.skill)<a.rank)return "Нужен навык · "+skills[a.skill]+" "+a.rank;
  if(second>=0&&(i>=8||r(p,15)==0||r(p,recipes[second].skill)<recipes[second].rank))return "Синтез недоступен";
  List<Item> inputs=new ArrayList<>(List.of(Items.GLASS_BOTTLE,Items.NETHER_WART,a.ingredient));
  boolean mana=!freeFuel(p)&&state(p).getBoolean("focus");
  if(mana&&Vitals.mana(p)<25)return "Для варки нужно 25 маны";
  if(!freeFuel(p)&&!mana)inputs.add(Items.BLAZE_POWDER);
  if(second>=0){inputs.add(recipes[second].ingredient);inputs.add(Items.GLOWSTONE_DUST);}
  var use=new ArrayList<ItemStack>();
  for(Item type:inputs){int slot=find(p,s->plain(s,type));if(slot<0)return "Нужно · "+type.getDescription().getString();use.add(p.getInventory().getItem(slot));}
  var result=make(p,i,second);
  if(p.getInventory().getFreeSlot()<0&&find(p,s->ItemStack.isSameItemSameComponents(s,result)&&s.getCount()<s.getMaxStackSize())<0&&use.stream().noneMatch(s->s.getCount()==1))return "Освободите ячейку";
  if(!commit)return "";
  if(mana)Vitals.setMana(p,Vitals.mana(p)-25);use.forEach(s->s.shrink(1));p.getInventory().placeItemBackInInventory(result);
  var d=state(p);d.putInt("made",d.getInt("made")+1);d.putBoolean("know"+i,true);Transmute.research(p,i);SeasonProgress.brew(p,i,second);WinterTrials.brew(p,i);if(second>=0)WinterTrials.brew(p,second);
  p.playNotifySound(SoundEvents.BREWING_STAND_BREW,SoundSource.PLAYERS,.65f,1.1f);return "Готово · "+a.name;
 }
 static void open(ServerPlayer p,BlockPos pos){
  if(p.isSpectator()||!p.isAlive())return;
  p.openMenu(new SimpleMenuProvider((id,inv,u)->new LabMenu(id,inv,pos),Component.literal(pos==null?"✦ Алхимия · навыки":"✦ Лаборатория · варка")));
 }
 @SubscribeEvent public static void stand(PlayerInteractEvent.RightClickBlock e){
  if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown()||!e.getLevel().getBlockState(e.getPos()).is(Blocks.BREWING_STAND))return;
  e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
  if(e.getEntity() instanceof ServerPlayer p&&!p.isSpectator()&&p.level().mayInteract(p,e.getPos())&&!Workshop.stand(p,e.getPos())&&!Transmute.standAction(p,e.getPos()))open(p,e.getPos());
 }
 @SubscribeEvent public static void commands(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("alchemy").executes(c->{open(c.getSource().getPlayerOrException(),null);return 1;})
   .then(literal("atlas").executes(c->{
    var p=c.getSource().getPlayerOrException();
    var key=net.minecraft.resources.ResourceLocation.parse("frostwar:northern_atlas");
    for(int i=0;i<p.getInventory().getContainerSize();i++){
     var book=p.getInventory().getItem(i);
     if(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(book.getItem()).equals(key)){
      book.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);return 1;
     }
    }
    Cloak.msg(p,"Нужен Атлас Северных земель");return 0;
   }))
   .then(literal("bag").executes(c->{LabMenu.bag(c.getSource().getPlayerOrException());return 1;}))
   .then(literal("aid").executes(c->{Elixir.aid(c.getSource().getPlayerOrException());return 1;})));
  e.getDispatcher().register(literal("frostalchemy").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();if(getInteger(c,"rank")==0){for(int j=0;j<3;j++)if(Loadout.get(p,j)==99)state(p).remove("bind"+j);Chapters.clearChildren(p,143);state(p).remove("r16");northatlas.AtlasPoints.resetAlchemy(p);}for(int i=1;i<=15;i++)state(p).putInt("r"+i,Math.min(max(i),getInteger(c,"rank")));return 1;
  })));
 }
 @SubscribeEvent public static void clone(PlayerEvent.Clone e){
  if(e.getEntity() instanceof ServerPlayer p&&e.getOriginal() instanceof ServerPlayer old){
   var d=state(old).copy();
   if(e.isWasDeath())for(String k:List.of("warm","stone","clean","hunter","hunterStart","load","loadAt"))d.remove(k);
   p.getPersistentData().put(KEY,d);
  }
 }
}
