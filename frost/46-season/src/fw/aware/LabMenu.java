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
import static fw.aware.Alchemy.*;
public class LabMenu extends ChestMenu {
 final ServerPlayer p;final BlockPos pos;final ServerLevel origin;
 long start;int first=-1,other=-1;
 int mode,pair=-1;String status="";
 int seasonEntry;int[] lastSeason;SeasonScroll.Confirmation confirm;
 int slot(int k){return mode==0?11+(k/5)*9+k%5:10+(k/4)*9+2*(k%4);}
 static void bag(ServerPlayer p){if(r(p,7)==0){Cloak.msg(p,"Изучите алхимическую сумку");return;}
  p.openMenu(new SimpleMenuProvider((id,inv,u)->new LabMenu(id,inv,null,2),Component.literal("✦ Сумка · нажмите на предмет")));}
 LabMenu(int id,net.minecraft.world.entity.player.Inventory inv,BlockPos pos){this(id,inv,pos,pos==null?0:1);}
 LabMenu(int id,net.minecraft.world.entity.player.Inventory inv,BlockPos pos,int mode){
  super(MenuType.GENERIC_9x6,id,inv,new SimpleContainer(54),6);
  this.p=(ServerPlayer)inv.player;this.pos=pos;this.origin=p.serverLevel();this.mode=mode;refresh();
 }
 public boolean stillValid(Player u){return u==p&&p.isAlive()&&!p.isSpectator()&&(pos==null||p.level()==origin&&p.level().getBlockState(pos).is(Blocks.BREWING_STAND)&&p.distanceToSqr(pos.getCenter())<=25&&p.level().mayInteract(p,pos));}
 void put(int i,ItemStack s){getContainer().setItem(i,s);}
 static Item[] glyph={Items.AIR,Items.BOOK,Items.BLAZE_POWDER,Items.SPIDER_EYE,Items.BREWING_STAND,Items.HONEY_BOTTLE,Items.GLISTERING_MELON_SLICE,Items.RABBIT_HIDE,Items.SNOWBALL,Items.GOLDEN_APPLE,Items.QUARTZ,Items.SPLASH_POTION,Items.IRON_SWORD,Items.GLOWSTONE_DUST,Items.LAPIS_LAZULI,Items.NETHER_STAR};
 static ItemStack icon(Item i,String t,String...l){return label(i.getDefaultInstance(),t,l);}
 int slotsCount(){return r(p,7)*9;}
 ItemStack read(int i){return ItemStack.parseOptional(p.registryAccess(),state(p).getCompound("bag"+i));}
 int[] lastQuest,lastMagic,lastStealth;int lastBook=-1,lastOptions=-1,revealMagic=-1;boolean magicEntry,specialEntry;
 boolean revealTome;int lastT=-1,lastResearch=-1;int lastPoints=-1;int[] lastMelee;int[] lastSlots,lastRanks;
 void syncPoints(){
  int n=northatlas.AtlasPoints.balance(p);
  int[] slots=Loadout.read(p),ranks=Loadout.ranks(p);
  int research=Transmute.researchProgress(p);
  int trans=(state(p).getBoolean("tome")?1:0)+2*r(p,16)+8*Transmute.spent(p);
  int[] melee=Melee.ranks(p),stealth=Stealth.read(p);
  int[] magic=Codex.read(p);int known=Codex.books(p),options=Codex.options(p);
  int[] quest=Pilgrimage.snapshot(p);
  int[] season=SeasonScroll.snapshot(p,this);
  if(Arrays.equals(season,lastSeason)&&Arrays.equals(stealth,lastStealth)&&Arrays.equals(quest,lastQuest)&&Arrays.equals(magic,lastMagic)&&lastBook==known&&lastOptions==options&&Arrays.equals(lastMelee,melee)&&lastT==trans&&lastResearch==research&&Arrays.equals(lastSlots,slots)&&Arrays.equals(lastRanks,ranks)&&lastPoints==n&&getSlot(40).getItem().is(Items.EXPERIENCE_BOTTLE))return;
  lastSeason=season;lastStealth=stealth;lastQuest=quest;lastOptions=options;lastBook=known;lastMagic=magic;lastMelee=melee;lastT=trans;lastResearch=research;lastPoints=n;lastSlots=slots;lastRanks=ranks;
  var token=icon(Items.EXPERIENCE_BOTTLE,"Очки · "+n,"Очки Северного атласа");
  net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,token,d->{
   d.putIntArray("season",season);d.putIntArray("seasonPaid",SeasonProgress.ranks(p));d.putIntArray("arcana",magic);d.putIntArray("pilgrimage",quest);d.putInt("magicBooks",known);d.putInt("inv",Codex.invested(p,magic));
   d.putInt("revealMagic",revealMagic);d.putBoolean("magicEntry",magicEntry);d.putBoolean("specialEntry",specialEntry);d.putInt("forms",options);
   d.putIntArray("stealth",stealth);d.putIntArray("melee",melee);d.putInt("trans",trans);d.putInt("research",research);d.putBoolean("revealTome",revealTome);d.putInt("points",n);d.putIntArray("bindings",slots);d.putIntArray("learned",ranks);});
  put(40,token);
 }
 void refresh(){
  getContainer().clearContent();
  if(mode==0){
   for(int i=1;i<=15;i++){
    String req="";for(int k:need[i])req+=skills[k]+(k==6||i==15&&k==10?" II":" I")+" ";
    put(slot(i-1),icon(glyph[i],skills[i]+"  "+r(p,i)+"/"+max(i),text[i],req.isEmpty()?"Начальный навык":req,r(p,i)==max(i)?"Изучено":"Изучить · очков "+cost(i,r(p,i))));
   }
   for(int i=1;i<=15;i++){
    var icon=getSlot(slot(i-1)).getItem();icon.setCount(Math.min(icon.getMaxStackSize(),1+r(p,i)));
   }
   syncPoints();
  }else if(mode==1){
   for(int k=0;k<16;k++){
    var a=recipes[k];boolean ok=r(p,a.skill())>=a.rank();
    put(slot(k),label(items.get(k).get().getDefaultInstance(),a.name(),detail(p,k),
      ok||state(p).getBoolean("know"+k)?"§f"+a.ingredient().getDescription().getString():"Неизвестный образец",
      ok?"ЛКМ · выбрать":"Нужно · "+skills[a.skill()]+" "+a.rank(),
      k<8&&r(p,15)>0?"ПКМ · начать синтез":""));
   }
   if(pair>=0)put(2,items.get(pair).get().getDefaultInstance());
   if(first>=0)put(0,new ItemStack(Items.CLOCK));
   put(1,icon(Items.NETHER_WART,"Основа каждой варки","Пустая бутылочка + адский нарост",freeFuel(p)?"Без топлива":state(p).getBoolean("focus")?"25 маны":"Огненный порошок","Добавьте ингредиент из рецепта"));
   put(7,icon(Items.GLOWSTONE_DUST,pair<0?"Великий синтез":"Выбрано · "+recipes[pair].name(),"ПКМ по первому, ЛКМ по второму","Дополнительно · светопыль","Нажмите здесь для отмены"));
  }else{
   for(int i=0;i<18;i++)put(18+i,i<slotsCount()||!read(i).isEmpty()?read(i):icon(Items.GRAY_STAINED_GLASS_PANE,"Нужна сумка II"));
   put(40,icon(Items.CHEST,"Нажмите на вещь для переноса","Зелья, колбы и компоненты","Вместимость · "+slotsCount()));
  }
  put(4,icon(Items.WRITABLE_BOOK,status.isEmpty()?"Нагрузка · "+Elixir.load(p)+"/100":status,"От 75 · слабость и замедление","Спадает на 1 в секунду"));
  put(46,icon(Items.ENCHANTED_BOOK,"Навыки"));put(48,icon(Items.RABBIT_HIDE,"Сумка"));
  put(50,icon(Items.SPYGLASS,"Опознать образец","Выберите бутылку в инвентаре","Образец не расходуется"));
  if(mode==1)put(40,icon(state(p).getBoolean("focus")?Items.LAPIS_LAZULI:Items.BLAZE_POWDER,"Топливо · "+(state(p).getBoolean("focus")?"25 маны":"порошок"),"ЛКМ · сменить источник"));
  if(pos!=null)put(52,icon(Items.BREWING_STAND,"Рецепты"));
  broadcastChanges();
 }
 static boolean accepted(ItemStack s){
  if(Supplies.consumable(s)||Alchemy.id(s)>=0||s.getItem() instanceof PotionItem||s.is(Items.GLASS_BOTTLE)||s.is(Items.NETHER_WART)||s.is(Items.BLAZE_POWDER)||s.is(Items.GLOWSTONE_DUST))return true;
  for(var a:recipes)if(s.is(a.ingredient()))return true;return false;
 }
 void transfer(int i){
  if(i>=18&&i<36){
   var s=read(i-18);if(s.isEmpty()){status=i-18>=slotsCount()?"Нужен следующий ранг":"Выберите вещь в инвентаре";return;}
   if(p.getInventory().getFreeSlot()>=0||find(p,z->ItemStack.isSameItemSameComponents(z,s)&&z.getCount()+s.getCount()<=z.getMaxStackSize())>=0){state(p).remove("bag"+(i-18));p.getInventory().placeItemBackInInventory(s);}
   else status="Освободите ячейку инвентаря";
  }else if(i>=54){
   var s=getSlot(i).getItem();if(s.isEmpty()||!accepted(s)){status="Только алхимические припасы";return;}
   for(int j=0;j<slotsCount();j++)if(read(j).isEmpty()){
    state(p).put("bag"+j,s.save(p.registryAccess()));getSlot(i).set(ItemStack.EMPTY);return;
   }status="Сумка заполнена";
  }
 }
 private long lastPulse=Long.MIN_VALUE;
 private void station(int tick){
  if(pos==null||first<0||lastPulse==tick||tick%6!=0)return;
  lastPulse=tick;
  double x=pos.getX()+.5,y=pos.getY()+.83,z=pos.getZ()+.5;
  int colour=COLOURS[other>=0&&tick/6%2!=0?other:first];
  var tint=new org.joml.Vector3f((colour>>16&255)/255f,(colour>>8&255)/255f,(colour&255)/255f);
  if(tick==0||tick==18||tick==36||tick==60)origin.playSound(null,pos,
    tick==0?SoundEvents.BOTTLE_EMPTY:tick==60?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,
    SoundSource.BLOCKS,tick==60?.34f:.19f,tick==36?1.63f:tick==60?1.37f:1.04f);
  if(tick<15)origin.sendParticles(ParticleTypes.SMOKE,x,y,z,1,.04,.034,.04,.009);
  else origin.sendParticles(new DustParticleOptions(tint,tick==60?.82f:.59f),x,y+.12,z,tick==60?7:2,.129,.076,.129,.035);
  if(tick==60)origin.sendParticles(ParticleTypes.END_ROD,x,y+.04,z,4,.09,.028,.09,.029);
 }
 @Override public void broadcastChanges(){
  if(first>=0&&p.containerMenu==this){
   long elapsed=p.level().getGameTime()-start;
   if(!stillValid(p)||elapsed>=60){
    status=stillValid(p)?brew(p,first,other):"Варка прервана";
    if(status.startsWith("Готово")){
     station(60);
     if(other>=0)status="Синтез завершён";
    }
    first=other=pair=-1;refresh();
   }else{
    station((int)elapsed);
    if(elapsed%4==0)put(0,new ItemStack(Items.CLOCK,(int)elapsed+1));
   }
  }
  if(p!=null&&status.isEmpty()&&p.tickCount%20==0)put(4,icon(Items.WRITABLE_BOOK,"Нагрузка · "+Elixir.load(p)+"/100","От 75 · слабость и замедление","Спадает на 1 в секунду"));
  if(p!=null&&mode==0&&p.tickCount%10==0)syncPoints();
  super.broadcastChanges();
 }
 @Override public ItemStack quickMoveStack(Player u,int slot){return ItemStack.EMPTY;}
 @Override public void clicked(int i,int button,ClickType type,Player u){
  if(first>=0||!stillValid(u)||type!=ClickType.PICKUP||i<0||i>=slots.size()||!getCarried().isEmpty())return;
  if(button!=0&&!(mode==1&&button==1&&i>=10&&i<=25))return;
  status="";
  if(i==41&&mode==0)Transmute.learnRank(p);
  else if(i==46||i==48||i==52&&pos!=null||i==50){mode=i==46?0:i==52?1:i==48?2:3;pair=-1;
   if(mode==3){mode=0;status="Выберите зелье в инвентаре";}
  }else if(mode==2)transfer(i);
  else if(i>=54){
   int k=Alchemy.id(getSlot(i).getItem());
   if(k<0||r(p,1)==0)status="Нужны основы и алхимический образец";
   else{state(p).putBoolean("know"+k,true);status=recipes[k].name()+" · "+recipes[k].ingredient().getDescription().getString();}
  }else if(i==7&&mode==1)pair=-1;
  else if(i==40&&mode==1&&button==0){var d=state(p);d.putBoolean("focus",!d.getBoolean("focus"));status=d.getBoolean("focus")?"Топливо · 25 маны":"Топливо · порошок";}
  else for(int k=0;k<16;k++)if(i==slot(k)){
   if(mode==0&&k<15)status=learn(p,k+1)?"Изучено · "+skills[k+1]:"Проверьте ранг, условия и очки";
   if(mode==1){
    if(button==1&&k<8&&r(p,15)>0){pair=k;status="Выберите второй эликсир";}
    else if(button==0){
     int a=pair<0?k:pair,b=pair<0?-1:k;
     status=prepare(p,a,b,false);
     if(status.isEmpty()){first=a;other=b;start=p.level().getGameTime();lastPulse=Long.MIN_VALUE;}
    }
   }
  }
  refresh();sendAllDataToRemote();
 }
}
