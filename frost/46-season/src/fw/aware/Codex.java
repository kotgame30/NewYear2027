package fw.aware;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import northatlas.AtlasPoints;
import northatlas.SurvivalSkills;
import northatlas.DefenseSkills;
import northatlas.ArcherySkills;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Codex {
 // This compound is cloned on respawn by the existing character save hook.
 // Paid ranks and debits live together in the world Atlas saved data.
 static CompoundTag data(ServerPlayer p){
  var root=Alchemy.state(p);
  if(!root.contains("arcana"))root.put("arcana",new CompoundTag());
  return root.getCompound("arcana");
 }
 static int rank(ServerPlayer p,int i){
  if(i>=91&&i<=105)return Alchemy.r(p,i-90);
  if(Chapters.added(i))return Chapters.owned(p,i);
  if(ArcherySkills.managed(i))return ArcherySkills.owned(p,i);
  if(northatlas.FirearmSkills.managed(i))return northatlas.FirearmSkills.owned(p,i);
  if(DefenseSkills.managed(i))return DefenseSkills.owned(p,i);
  if(SurvivalSkills.managed(i))return SurvivalSkills.owned(p,i);
  var s=Arcana.at(i);
  if(s==null)return i>=9&&i<=27?Melee.rank(p,i):0;
  return Math.clamp(AtlasPoints.arcane(p,s.key()),0,s.costs().length);
 }
 static int[] read(ServerPlayer p){
  int[] out=new int[Chapters.CAP];ArcherySkills.read(p,out);for(int id=0;id<SurvivalSkills.COUNT;id++)out[id]=rank(p,id);
  DefenseSkills.read(p,out);northatlas.FirearmSkills.read(p,out);
  // Potion stacks and swords are unstackable on the client. Never derive their
  // ranks by incrementing the icon count. The existing named rank array is authoritative.
  for(int id=91;id<=105;id++)out[id]=Alchemy.r(p,id-90);
  for(int id:Arcana.TRACKED)if(!SurvivalSkills.managed(id)&&!DefenseSkills.managed(id))out[id]=rank(p,id);
  Chapters.read(p,out);return out;
 }
 static int invested(ServerPlayer p,int[] a){
  int sum=0;
  for(int id=0;id<northatlas.SeasonRates.SIZE;id++){
   var row=northatlas.SeasonRates.get(id);if(row==null||row.group()>=140)continue;
   sum+=row.value(id>=9&&id<=27?Melee.rank(p,id):Stealth.managed(id)?Stealth.paid(p,id):a[id]);
  }
  return sum;
 }
 static boolean needs(ServerPlayer p,int[][] requirements){
  for(int[] r:requirements)if(rank(p,r[0])<r[1])return false;return true;
 }
 static int books(ServerPlayer p){
  int mask=0;
  for(int n=0;n<Pilgrimage.needed.length;n++)if(known(p,Pilgrimage.book(n)))mask|=1<<n;
  return mask;
 }
 static String bookKey(int id){
  if(id==144)return DefenseSkills.key(id);
  if(id==ArcherySkills.RAIN)return ArcherySkills.key(id);
  if(id>=152&&id<=158)return Arcana.at(id).key();
  return Chapters.root(id)?Chapters.owner(id).key():"";
 }
 static boolean known(ServerPlayer p,int i){
  return i==143?Alchemy.state(p).getBoolean("tome"):Chapters.root(i)&&data(p).getBoolean("read."+bookKey(i));
 }
 static boolean defend(ServerPlayer p,int id,int expected){
  if(!DefenseSkills.managed(id)||id==144&&!SeasonProgress.canStudy(p,id))return false;
  boolean ok=DefenseSkills.learn(p,id,expected,id==144&&known(p,id),id==144?invested(p,read(p)):0);
  if(ok&&id==144)p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.42f,1.3f);
  return ok;
 }
 static boolean learn(ServerPlayer p,int id){
  if(Chapters.root(id)&&!SeasonProgress.canStudy(p,id))return false;
  if(Chapters.added(id))return Chapters.purchase(p,id,rank(p,id));
  if(DefenseSkills.managed(id))return defend(p,id,rank(p,id));
  if(SurvivalSkills.managed(id))return SurvivalSkills.learn(p,id,rank(p,id));
  var s=Arcana.at(id);
  if(s==null||!AtlasPoints.canUse(p)||(id==140||id>=152)&&!known(p,id))return false;
  int level=rank(p,id);
  if(level>=s.costs().length||!needs(p,s.needs())||level>0&&!needs(p,s.extra())||s.gate()>0&&invested(p,read(p))<s.gate())return false;
  if(!AtlasPoints.chargeArcane(p,s.key(),level,s.costs()[level]))return false;
  if(Arcana.magic(id)){
   data(p).putBoolean("mage",true);
   if(id==52&&!data(p).contains("affinity"))data(p).putInt("affinity",0);
   if(id>=152)p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.42f,1.3f);
  }
  return true;
 }
 static boolean affinity(ServerPlayer p,int school){return rank(p,52)>0&&data(p).getInt("affinity")==school;}
 static long time(ServerPlayer p,int id){return data(p).getLong("cd."+Arcana.at(id).key());}
 static int options(ServerPlayer p){var d=data(p);return Math.clamp(d.getInt("affinity"),0,5)|(d.getBoolean("bridge")?8:0)|(d.getBoolean("raven")?16:0);}
 static boolean choose(ServerPlayer p,int id,int choice){
  if((id!=52&&id!=154&&id!=155)||choice<0||choice>=(id==52?6:2)||rank(p,id)<1||!AtlasPoints.canUse(p))return false;
  long now=p.level().getGameTime();
  if(data(p).getLong("rest")>now||Magic.locked(p)||Magic.formBusy(p,id)){
   Cloak.msg(p,"Завершите призыв и проведите 30 с вне боя");return false;
  }
  if(id==52){data(p).putInt("affinity",choice);Omen.passive(p,52);}
  else data(p).putBoolean(id==154?"bridge":"raven",choice!=0);
  p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.4f,1.1f);
  return true;
 }
 static ItemStack volume(int id){
  if(!Chapters.root(id))return ItemStack.EMPTY;
  var book=Alchemy.label(new ItemStack(Items.BOOK),"Тайная книга · "+Chapters.owner(id).name(),"ПКМ · прочитать и открыть в атласе","До прочтения книгу можно передать");
  CustomData.update(DataComponents.CUSTOM_DATA,book,d->{if(id==143)d.putBoolean("fwTome",true);else d.putString("fwArcaneBook",bookKey(id));});
  book.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
  return book;
 }
 static int volumeId(ItemStack s){
  if(!s.is(Items.BOOK))return -1;var key=Alchemy.data(s).getString("fwArcaneBook");
  if(!key.isEmpty())for(var book:Chapters.books)if(book.id()!=143&&bookKey(book.id()).equals(key))return book.id();
  return -1;
 }
 @SubscribeEvent public static void readBook(PlayerInteractEvent.RightClickItem e){
  int i=volumeId(e.getItemStack());if(i<0)return;
  e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
  if(e.getEntity() instanceof ServerPlayer p&&p.isAlive()&&!p.isSpectator()){
   if(known(p,i)){Cloak.msg(p,"Книга уже прочитана");return;}
   data(p).putBoolean("read."+bookKey(i),true);e.getItemStack().shrink(1);
   Alchemy.open(p,null);
   if(p.containerMenu instanceof LabMenu m){m.revealMagic=i;m.lastT=-1;m.syncPoints();m.broadcastChanges();}
  }
 }
 static void reset(ServerPlayer p){
  Magic.clear(p);
  for(int i=0;i<4;i++)if(Arcana.magic(Loadout.get(p,i)))Alchemy.state(p).remove("bind"+i);
  for(int root=152;root<=158;root++)Chapters.clearChildren(p,root);
  AtlasPoints.resetArcane(p);
  var saved=data(p);saved.remove("mage");saved.remove("bridge");saved.remove("raven");saved.remove("affinity");
  Melee.state(p).clockChanged=true;
 }
 @SubscribeEvent public static void commands(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostdoctor")
   .then(literal("trial").executes(c->Pilgrimage.begin(c.getSource().getPlayerOrException(),10)))
   .then(literal("book").requires(s->s.hasPermission(2)).executes(c->{
    var p=c.getSource().getPlayerOrException();p.getInventory().placeItemBackInInventory(volume(140));return 1;
   })));
  e.getDispatcher().register(literal("frostspec")
   .executes(c->{var p=c.getSource().getPlayerOrException();Alchemy.open(p,null);
    if(p.containerMenu instanceof LabMenu m){m.specialEntry=true;m.lastT=-1;m.syncPoints();m.broadcastChanges();}return 1;})
   .then(literal("book").requires(s->s.hasPermission(2)).then(argument("number",integer(1,21)).executes(c->{
    var p=c.getSource().getPlayerOrException();
    p.getInventory().placeItemBackInInventory(volume(Chapters.books[getInteger(c,"number")-1].id()));return 1;
   })))
   .then(literal("cancel").executes(c->{var p=c.getSource().getPlayerOrException();
    if(!Pilgrimage.trials.containsKey(p))return 0;Pilgrimage.stop(p);Cloak.msg(p,"Испытание завершено");return 1;})));
  e.getDispatcher().register(literal("frostarchery")
   .then(literal("trial").executes(c->Pilgrimage.begin(c.getSource().getPlayerOrException(),9)))
   .then(literal("book").requires(s->s.hasPermission(2)).executes(c->{
    var p=c.getSource().getPlayerOrException();p.getInventory().placeItemBackInInventory(volume(ArcherySkills.RAIN));return 1;
   })));
  e.getDispatcher().register(literal("frostdefense")
   .then(literal("trial").executes(c->Pilgrimage.begin(c.getSource().getPlayerOrException(),8)))
   .then(literal("book").requires(s->s.hasPermission(2)).executes(c->{
    var p=c.getSource().getPlayerOrException();p.getInventory().placeItemBackInInventory(volume(144));return 1;
   })));
  e.getDispatcher().register(literal("frostmagic")
   .executes(c->{var p=c.getSource().getPlayerOrException();Alchemy.open(p,null);if(p.containerMenu instanceof LabMenu m){m.magicEntry=true;m.lastT=-1;m.syncPoints();m.broadcastChanges();}return 1;})
   .then(literal("book").requires(s->s.hasPermission(2)).then(argument("number",integer(1,7)).executes(c->{
    var p=c.getSource().getPlayerOrException();p.getInventory().placeItemBackInInventory(volume(151+getInteger(c,"number")));return 1;
   })))
   .then(literal("reset").requires(s->s.hasPermission(2)).executes(c->{
    var p=c.getSource().getPlayerOrException();reset(p);Cloak.msg(p,"Очки магии возвращены · книги сохранены");return 1;
   }))
   .then(literal("trials").executes(c->{Pilgrimage.report(c.getSource().getPlayerOrException());return 1;})
    .then(argument("number",integer(1,Pilgrimage.needed.length)).executes(c->Pilgrimage.begin(c.getSource().getPlayerOrException(),getInteger(c,"number"))))));
 }
}
