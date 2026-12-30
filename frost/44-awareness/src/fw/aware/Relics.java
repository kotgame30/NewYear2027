package fw.aware;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static fw.aware.Codex.rank;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.ItemLore;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionResult.SUCCESS;

@EventBusSubscriber(modid="frosteye")
public final class Relics {
 record Sighting(Vec3 pos,long time){}
 record Sun(Vec3 at,int strength,long started){}
 static boolean connected(Magic m){return m.star!=null&&m.star!=m.p&&Aim.friend(m.p,m.star)&&m.p.isAlive()&&m.starUntil>m.now()&&m.star.distanceToSqr(m.p)<=100&&m.p.hasLineOfSight(m.star);}
 static void nova(Magic m,boolean manual){
  Embers.explode(m,manual);
 }
 static boolean command(Magic m,int id){
  var p=m.p;var d=Codex.data(p);var t=m.now();
  if(id==156&&m.sun!=null){
   if(t-m.sun.started<13){Cloak.msg(p,"Солнце ещё собирает жар");return true;}
   nova(m,true);
  }else if(id==157&&Aim.live(p,m.guard)){
   Summons.debt(m);
  }else if(id==158&&m.star!=null){
   if(connected(m)){
    if(HighMagic.state(p).dawn>0)return true;
    HighMagic.endStar(m);
   }
   Omen.stop(p,m.star,id);m.star=null;
  }else if(id==155&&Aim.live(p,m.keeper)){
   Summons.order(m);
  }else return false;
  m.last=0;d.putLong("global",Math.max(d.getLong("global"),t+13));return true;
 }
 static void use(Magic m,Aim a){
  var p=m.p;int id=a.id;long t=m.now();var x=a.x;
  switch(id){
   case 152 -> {
    var sword=p.getMainHandItem();int gr=dedication(sword);
    if(gr==0||sword!=m.blade||m.bladeTarget!=x||!Aim.enemy(p,x)||Aim.pick(p,3,false,.22)!=x){m.miss(a);return;}
    m.blade=null;m.bladeTarget=null;
    var state=Melee.state(p);state.special=true;boolean contact;
    try{contact=x.hurt(p.damageSources().playerAttack(p),(float)(Melee.base(p)*(gr==2?1.15:1)*(x instanceof ServerPlayer foe&&resists(foe,id)?.9:1)));}
    finally{state.special=false;}
    if(contact){
     if(gr==1)Runes.slow(m,x,.10,12);
     HighMagic.series(m,x,gr);
     sword.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);Omen.impact(p,x,id,gr);
    }
    p.swing(MAIN_HAND,true);
   }
   case 154 -> {
    NorthIce.launch(m,a);
   }
   case 155 -> {m.keeper=Eidolon.make(m,Codex.data(p).getBoolean("raven")?Eidolon.CROW:155,Eidolon.spawnPoint(p),500,null);Summons.guardian(m);}
   case 156 -> {
    int fire=Weave.extinguish(m,x);if(fire<1)return;
    m.sun=new Sun(x.position(),Math.min(3,fire),t);Embers.start(m);
    Omen.emit(p,null,id,Omen.AURA,m.sun.strength,60,x.position(),Omen.middle(p));
   }
   case 157 -> {
    if(!m.sealed(x)){m.miss(a);return;}
    m.guard=Eidolon.make(m,id,Eidolon.spawnPoint(p),120,x);
    if(m.guard!=null){Weave.consume(m);Summons.link(m);}else m.miss(a);
   }
   case 158 -> {
    HighMagic.bind(m);if(x==p){Runes.shield(m,p,id,120,2,1);return;}
    m.star=x;m.starUntil=t+120;m.debt=0;
    Omen.emit(p,x,id,Omen.AURA,1,120,Omen.middle(p),Omen.middle(x));
   }
  }
 }
 static void tick(Magic m){
  long t=m.now();var p=m.p;
  if(m.sun!=null&&t>=m.sun.started+60)nova(m,false);
  if(m.star!=null&&!connected(m)){Omen.stop(p,m.star,158);m.star=null;}
  if(m.image!=null&&!Aim.live(p,m.image))m.image=null;
  if(m.wolf!=null&&!Aim.live(p,m.wolf))m.wolf=null;
  if(m.guard!=null&&!Aim.live(p,m.guard))m.guard=null;
  if(m.keeper!=null&&!Aim.live(p,m.keeper))m.keeper=null;
  if(t%6==0&&m.r(155)>0){
   while(!m.path.isEmpty()&&m.path.getLast().time<t-Summons.memory(p))m.path.removeLast();
   var ray=m.level.clip(new ClipContext(p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(6)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
   if(ray.getType()!=HitResult.Type.MISS&&(m.path.isEmpty()||m.path.getFirst().pos.distanceToSqr(ray.getLocation())>1))
    m.path.addFirst(new Sighting(ray.getLocation().add(p.getLookAngle().scale(-.05)),t));
  }
  if(m.work!=null)workTick(m);
 }
 static int mark(ItemStack s){return s.isEmpty()||!s.has(DataComponents.CUSTOM_DATA)?0:Alchemy.data(s).getInt("fwEtching");}
 static String inspect(Player p,ItemStack item){
  int value=mark(item);if(value<=0||item.isEmpty())return "";
  var inv=p.getInventory();boolean owned=false;
  for(int n=0;n<inv.getContainerSize();n++)if(item==inv.getItem(n)){owned=true;break;}
  if(!owned)return "";
  return switch(value){
   case 1,2 -> "Модификатор клинка  ·  −"+(value*2)+" маны после скидок";
   case 3 -> "Рунный клинок  ·  −10% скорости на 0,6 с";
   case 4 -> "Рунный клинок  ·  115% урона без замедления";
   case 5 -> "Последняя половина восстановления  ·  −5%";
   case 6 -> "Только звук доспехов  ·  не суммируется";
   default -> Arcana.magic(value-1000)&&wards(value-1000)?"Защита  ·  "+Arcana.at(value-1000).name()+"  −10%":"";
  };
 }
 static int inscription(ItemStack s){int id=mark(s);return id==1?2:id==2?4:0;}
 static int dedication(ItemStack s){int id=mark(s);return id==3?1:id==4?2:0;}
 static boolean cadence(ItemStack s){return mark(s)==5&&Melee.sword(s);}
 static boolean quiet(ItemStack s){return mark(s)==6&&s.getItem() instanceof ArmorItem;}
 // Only metal/leather equipment rustle. Never silence running, landing,
 // weapon, block, voice, or ambient sounds. Multiple pieces do not stack.
 static boolean dampens(Player p,net.minecraft.sounds.SoundEvent sound){
  if(sound==null||!sound.getLocation().getPath().startsWith("item.armor.equip_"))return false;
  for(var s:p.getArmorSlots())if(quiet(s)&&((ArmorItem)s.getItem()).getEquipSound().value().getLocation().equals(sound.getLocation()))return true;
  return false;
 }
 @SubscribeEvent public static void sound(net.neoforged.neoforge.event.PlayLevelSoundEvent e){
  if(e.getSound()==null||e.getNewVolume()<=0)return;
  var event=e.getSound().value();
  if(!event.getLocation().getPath().startsWith("item.armor.equip_"))return;
  Player who=null;
  if(e instanceof net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity a&&a.getEntity() instanceof Player p)who=p;
  if(e instanceof net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition a){
   var pos=a.getPosition();who=a.getLevel().getNearestPlayer(pos.x,pos.y,pos.z,1.35,false);
  }
  if(who!=null&&dampens(who,event))e.setNewVolume(e.getNewVolume()*.90f);
 }
 static boolean resists(ServerPlayer p,int id){
  return id>=40&&java.util.List.of(p.getOffhandItem(),p.getMainHandItem()).stream().anyMatch(a->a.is(Items.SHIELD)&&mark(a)==1000+id);
 }
 static boolean wards(int id){
  return switch(id){case 41,44,45,47,49,53,56,57,58,59,62,63,64,65,69,152,156,157->true;default->false;};
 }
 static String detail(int mark){
  return switch(mark){
   case 1->"Начертание I · −2 маны";case 2->"Начертание II · −4 маны";
   case 3->"Посвящение · Мороз";case 4->"Посвящение · Импульс";
   case 5->"Ритм · восстановление −5%";case 6->"Тихая броня · шум брони −10%";
   default->Arcana.magic(mark-1000)?"Щит · "+Arcana.at(mark-1000).name()+" −10%":"";
  };
 }
 record Work(int id,BlockPos pos,Block station,ItemStack held,ItemStack material,ItemStack snapshot,int mark,int cost,int ticks,long end){}
 @SubscribeEvent public static void bench(PlayerInteractEvent.RightClickBlock e){
  if(e.getHand()!=MAIN_HAND||!e.getEntity().isShiftKeyDown())return;
  var block=e.getLevel().getBlockState(e.getPos()).getBlock();var item=e.getItemStack();var component=e.getEntity().getOffhandItem();
  if(block!=Blocks.CRAFTING_TABLE&&block!=Blocks.SMITHING_TABLE)return;
  if(!Melee.sword(item)&&!(item.getItem() instanceof ArmorItem)&&!item.is(Items.SHIELD))return;
  if(!component.is(Items.AMETHYST_SHARD)&&!component.is(Items.QUARTZ)&&!component.is(Items.LAPIS_LAZULI))return;
  e.setCanceled(true);e.setCancellationResult(SUCCESS);
  if(e.getEntity() instanceof ServerPlayer p&&Aim.permitted(p,e.getPos()))start(p,block,e.getPos());
 }

 static void start(ServerPlayer p,Block block,BlockPos pos){
  var m=Magic.of(p);var item=p.getMainHandItem();var component=p.getOffhandItem();
  if(!m.available()||Magic.locked(p)){Cloak.msg(p,"Работайте вне боя");return;}
  if(item.getCount()!=1||item.isEmpty()||!item.isDamageableItem()){Cloak.msg(p,"Нужна обычная экипировка");return;}
  int id,mark,cost,ticks;
  if(block==Blocks.CRAFTING_TABLE){
   if(m.r(50)==0||!Alchemy.plain(component,Items.LAPIS_LAZULI)||!Melee.sword(item)){Cloak.msg(p,"Начертание · клинок и лазурит");return;}
   id=50;cost=1;ticks=60;mark=m.r(50);
  }else if(!component.is(Items.AMETHYST_SHARD)){
   boolean pulse=Alchemy.plain(component,Items.QUARTZ);
   if(m.r(152)<(pulse?2:1)||!Melee.sword(item)||!pulse&&!Alchemy.plain(component,Items.LAPIS_LAZULI)){
    Cloak.msg(p,"Посвящение · лазурит или кварц");return;
   }
   id=152;cost=1;ticks=100;mark=pulse?4:3;
   if(Chapters.has(p,Chapters.SCRIBE)&&dedication(item)>0&&Codex.data(p).getBoolean("knownEtch"+mark))ticks=40;
  }else{
   if(m.r(153)<1||!Alchemy.plain(component,Items.AMETHYST_SHARD)){Cloak.msg(p,"Нужен Кузнец артефактов и аметист");return;}
   id=153;cost=2;ticks=160;
   if(item.is(Items.SHIELD)){
    int skill=Loadout.get(p,0);
    if(m.r(153)<2||!Arcana.active(skill)||!wards(skill)){Cloak.msg(p,"Нужны ранг II и наносящее урон заклинание в первой ячейке");return;}
    mark=1000+skill;cost=3;ticks=240;
   }else if(Melee.sword(item))mark=5;
   else if(item.getItem() instanceof ArmorItem)mark=6;
   else return;
  }
  if(mark==mark(item)){Cloak.msg(p,"Эта гравировка уже нанесена");return;}
  if(component.getCount()<cost){Cloak.msg(p,"Нужно компонентов · "+cost);return;}
  m.work=new Work(id,pos,block,item,component,item.copy(),mark,cost,ticks,m.now()+ticks);
  if(id==153)ChapterFX.at(p,Chapters.HALLMARK,ChapterFX.BUILD,pos.getCenter().add(0,1.235,0),ticks,mark);
  Omen.emit(p,null,id,Omen.IMPRINT,mark,ticks,pos.getCenter().add(0,.52,0),p.getEyePosition());
  Cloak.msg(p,detail(mark)+" · "+ticks/20+" с");
 }
 static void cancel(Magic m){
  if(m.work==null)return;
  if(m.work.id==153)ChapterFX.at(m.p,Chapters.HALLMARK,ChapterFX.END,m.work.pos.getCenter(),1,0);
  Omen.stop(m.p,null,m.work.id);m.work=null;Cloak.msg(m.p,"Работа прервана · материалы сохранены");
 }
 static void workTick(Magic m){
  var w=m.work;var p=m.p;
  if(p.getMainHandItem()!=w.held||p.getOffhandItem()!=w.material||w.material.getCount()<w.cost||!ItemStack.matches(w.snapshot,w.held)||
    p.distanceToSqr(w.pos.getCenter())>20||m.level.getBlockState(w.pos).getBlock()!=w.station||p.containerMenu!=p.inventoryMenu||
    !Aim.permitted(p,w.pos)||!Melee.clear(p,p.getEyePosition(),w.pos.getCenter().add(0,.54,0))){cancel(m);return;}
  if(m.now()<w.end)return;
  m.work=null;
  var item=w.held;
  int old=mark(item);
  var lore=item.getOrDefault(DataComponents.LORE,ItemLore.EMPTY);
  var lines=new ArrayList<>(lore.lines());
  if(old>0)lines.removeIf(x->x.getString().equals("✧ "+detail(old)));
  if(lines.size()>=256){Cloak.msg(p,"Слишком длинное описание");return;}
  lines.add(Component.literal("✧ "+detail(w.mark)).withStyle(net.minecraft.ChatFormatting.AQUA));
  Gear11.clean(item);
  CustomData.update(DataComponents.CUSTOM_DATA,item,d->d.putInt("fwEtching",w.mark));
  item.set(DataComponents.LORE,new ItemLore(lines));w.material.shrink(w.cost);
  p.getInventory().setChanged();Omen.pulse(p,w.id,1,w.pos.getCenter().add(0,.51,0));Cloak.msg(p,"Готово · "+detail(w.mark));
  if(w.id==152)Codex.data(p).putBoolean("knownEtch"+w.mark,true);
  Pilgrimage.crafted(m,w);
 }
}
