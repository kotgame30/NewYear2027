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

import net.minecraft.network.chat.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

/** Portable versions of the seven school trials, defense and archery trials. They use local terrain and never edit blocks or loot. */
@EventBusSubscriber(modid="frosteye")
public final class Pilgrimage {
 static final String[] title=expand(new String[]{"Дуэль резчика","Заказ каравана","Переправа в метель","Два следа","Печь без топлива","Имена под снегом","Последний дозор","В кольце врагов","Дальний рубеж"},false);
 static final String[] task=expand(new String[]{
  "Назначьте «Рунный удар» в правую ячейку. Ударьте мечом, затем повторите по той же цели в течение 3 с. Две пары без смены цели.",
  "Почините зачарованный клинок на наковальне и нанесите «Начертание» на него. Верстак, лазурит во второй руке, Shift + ПКМ.",
  "С книгой проложите 3 переправы через разные участки воды длиной 1–3 блока. Shift + ПКМ в сторону воды. Проведите путника на берег.",
  "Отметьте книгой два следа на снегу на расстоянии от 6 блоков. Рядом с разведчиком призовите волка и продержитесь 12 с.",
  "Перенесите жар между тремя разными кострами за 45 с. У каждого примените «Искру» или «Вспышку» по врагу, затем Shift + ПКМ книгой по костру.",
  "Прочтите 3 разные эпитафии у табличек или резных каменных кирпичей с книгой и Shift + ПКМ. После каждой снимите «Печать тьмы» «Похищением».",
  "Снимите яд с двух раненых часовых «Очищением» и доведите обоих к зажжённому костру. У костра нажмите Shift + ПКМ книгой.",
  "Назначьте «Отпор» в ячейку. Одним толчком отбросьте хотя бы двух обычных мобов, которые атакуют вас. Держите их в пределах 3 блоков.",
  "Поразите трёх разных враждебных мобов с 12 блоков или дальше. Стреляйте с полным натяжением. Книгу оставьте в инвентаре."
 },true);
 // The original nine trial indices remain stable. Chapter 4 is earned directly in the laboratory.
 static final int[] needed={48,50,43,56,59,65,73,114,160,96,5,111,17,90,6,18,35,16,79,33};
 static int book(int t){return switch(t){
  case 0,1,2,3,4,5,6->152+t;case 7->144;case 8->171;
  case 9,10,11->140+t-9;case 12,13,14,15,16,17,18->145+t-12;case 19->172;default->-1;
 };}
 static String length(int i){return i==14?"2 ночи":i==19?"1 мин":"4 мин";}
 static int index(int book){for(int i=0;i<needed.length;i++)if(book(i)==book)return i;return -1;}
 static String[] expand(String[] initial,boolean task){
  String[] all=Arrays.copyOf(initial,20);
  for(int i=9;i<all.length;i++){var b=Chapters.owner(book(i));all[i]=task?b.task():b.trial();}
  return all;
 }
 static final Map<ServerPlayer,Trial> trials=new IdentityHashMap<>();
 static class Trial {
  final int id;long until,start,hit,fire,defend;
  final Set<UUID> ranged=new HashSet<>();
  int progress;UUID duel;ItemStack item;boolean wait,echo;
  final List<BlockPos> places=new ArrayList<>();final List<Eidolon> guides=new ArrayList<>();
  final Trials11.Run run=new Trials11.Run();
  Vec3 end;
  Trial(int i,long t){id=i;until=t+20*240;start=t;}
 }
 static final String[] hint={"Пары ударов","Ремонт и начертание","Переправы с путником","Два следа и защита разведчика","Переданный жар","Прочитанные эпитафии и печати","Очищения и возвращение к огню","Враги за один толчок","Дальние попадания",
 "Осмотр и помощь","Ремонт и подгонка","Школы магии","Взмах, риск и победа","Верный след","Зимние стоянки",
 "Две стрелы, лечение и костёр","Ближние попадания","Ритм, удар и парирование","Дозорные и дверь","Дальний выстрел со сменой позиции"};
 static int[] snapshot(ServerPlayer p){
  Trial q=trials.get(p);if(q==null)return new int[0];
  int steps=switch(q.id){
   case 1->q.item==null?0:1;
   case 3->q.places.size();
   case 6->(int)q.guides.stream().filter(g->!g.hasEffect(MobEffects.POISON)).count();
   default->q.progress;
  };
  int goal=q.id>=9?Trials11.goal(q.id):q.id<=1||q.id==7?2:3;
  return new int[]{q.id,Math.max(0,(int)((q.until-Melee.now(p)+19)/20)),Math.min(steps,goal),goal};
 }
 static void report(ServerPlayer p){
  say(p,"§6✦ Тайные книги  §7·  Нажмите на испытание с книгой в руке");
  for(int i=0;i<7;i++){
   boolean done=Codex.known(p,152+i);
   var text=Component.literal((done?"§a✓ ":"§b"+(i+1)+"  ")+title[i]+"   §7"+Arcana.at(needed[i]).name());
   int n=i+1;text.withStyle(s->s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/frostmagic trials "+n)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Component.literal(task[n-1]))));
   p.sendSystemMessage(text);
  }
  if(trials.containsKey(p))say(p,"§e"+task[trials.get(p).id]);
 }
 static void say(ServerPlayer p,String s){p.sendSystemMessage(Component.literal(s));}
 static boolean plain(ItemStack s){return Alchemy.plain(s,Items.BOOK);}
 static boolean guide(Trial q,Magic m,Vec3 v){
  if(v==null||!Aim.dry(m.p,v,.59,1.8))return false;
  var g=Eidolon.make(m,Eidolon.GUIDE,v,(int)(q.until-m.now()),null);if(g==null)return false;
  q.guides.add(g);
  if(q.id==6){g.setHealth(3);g.addEffect(new MobEffectInstance(MobEffects.POISON,4800,0,false,false));}
  g.imbue(q.id);return true;
 }
 static int begin(ServerPlayer p,int n){
  int i=n-1;
  if(i<0||i>=needed.length||!northatlas.AtlasPoints.canUse(p))return 0;
  if(!plain(p.getMainHandItem())){say(p,"§eВозьмите в основную руку обычную книгу.");return 0;}
  if(Codex.known(p,book(i))){say(p,"Эту книгу вы уже прочли.");return 0;}
  if(Chapters.baseRank(p,needed[i])<1){say(p,"§eСначала изучите требуемый навык в атласе.");return 0;}
  if(Magic.locked(p)){say(p,"§eДождитесь окончания боя.");return 0;}
  var m=Magic.of(p);stop(p);
  var q=new Trial(i,m.now());trials.put(p,q);
  if(i>=9&&!Trials11.begin(p,q)){stop(p);return 0;}
  if(i==2||i==6){
   Vec3 v=Eidolon.spawnPoint(p);
   if(!guide(q,m,v)||i==6&&!guide(q,m,Aim.floor(p,p.position().scale(2).subtract(v),.85,1.2))){
    say(p,"Освободите место с обеих сторон.");stop(p);return 0;
   }
  }
  say(p,"§6"+title[i]+"  §7·  "+length(i));say(p,task[i]);return 1;
 }
 static void stop(ServerPlayer p){
  var q=trials.remove(p);if(q==null)return;
  if(q.id>=9)Trials11.stop(p,q);
  for(var g:q.guides)g.discard();
  if(q.id==2&&Magic.active.get(p)!=null)for(var cell:Magic.active.get(p).bridge)cell.discard();
 }
 static void reset(){trials.clear();}
 static void reward(ServerPlayer p,Trial q){
  if(trials.get(p)!=q)return;
  var inv=p.getInventory();
  for(int i=0;i<inv.getContainerSize();i++)if(plain(inv.getItem(i))){
   inv.getItem(i).shrink(1);inv.placeItemBackInInventory(Codex.volume(book(q.id)));stop(p);
   if(q.id<7)Omen.passive(p,book(q.id));else p.playNotifySound(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP,net.minecraft.sounds.SoundSource.PLAYERS,.38f,1.35f);
   if(q.id==8)Cloak.msg(p,"§6Дальний рубеж · 3 / 3");
   say(p,"§6Испытание пройдено. §fПрочтите книгу правой кнопкой или передайте её другому игроку.");return;
  }
  q.progress=99;Cloak.msg(p,"Положите в инвентарь обычную книгу");
 }
 static void distantHit(ServerPlayer p,LivingEntity victim,Vec3 start,long fired){
  var q=trials.get(p);
  if(q==null||q.id!=8||q.progress==99||q.until<Melee.now(p)||fired<q.start)return;
  if(!(victim instanceof Mob mob)||DefenseTargets.ambient(mob)||!(Melee.opponent(mob)||DefenseTargets.focus(mob)==p)
      ||start.distanceToSqr(mob.getEyePosition())<144||!q.ranged.add(mob.getUUID()))return;
  step(p,q,3);
 }
 static void pushed(ServerPlayer p,int threats){
  var q=trials.get(p);
  if(q==null||q.id!=7||q.progress==99||q.until<Melee.now(p))return;
  q.progress=Math.min(2,threats);
  if(q.progress==2)reward(p,q);else Cloak.msg(p,"За один толчок · "+q.progress+" / 2");
 }
 static void step(ServerPlayer p,Trial q,int max){
  if(++q.progress>=max)reward(p,q);else Cloak.msg(p,title[q.id]+" · "+q.progress+" / "+max);
 }
 static void guide(Eidolon e){
  var q=trials.get(e.m.p);
  if(q==null||!q.guides.contains(e)){e.discard();return;}
  if(q.id>=9){Trials11.guide(e,q);return;}
  if(q.id==2||q.id==6&&!e.hasEffect(MobEffects.POISON)){
   var p=e.m.p;
   if(q.id==2&&q.end!=null&&Melee.clear(p,e.getEyePosition(),q.end.add(0,1,0)))e.getMoveControl().setWantedPosition(q.end.x,q.end.y,q.end.z,.9);
   else e.pursue(p,1.6);
  }
 }
 static void tick(ServerPlayer p){
  var q=trials.get(p);if(q==null)return;long t=Melee.now(p);
  if(t>q.until||q.guides.stream().anyMatch(x->!Aim.live(p,x))){
   say(p,"§cИспытание окончено. Попробуйте ещё раз.");stop(p);return;
  }
  if(q.progress==99){if(t%20==0)reward(p,q);return;}
  if(q.id>=9){Trials11.tick(p,q,t);return;}
  if(q.id==2&&q.end!=null&&q.end.distanceToSqr(p.position())<6.25&&q.end.distanceToSqr(q.guides.getFirst().position())<1.8){
   q.end=null;step(p,q,3);
  }
  if(q.id==3&&q.defend!=0){
   if(p.distanceToSqr(q.guides.getFirst())>64){q.defend=0;Cloak.msg(p,"Вы отошли от разведчика. Снова призовите волка рядом.");}
   else if(t>=q.defend)reward(p,q);
  }
 }
 @SubscribeEvent public static void repaired(AnvilRepairEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  var q=trials.get(p);if(q!=null&&q.id==10)Trials11.anvil(p,q,e);if(q==null||q.id!=1)return;
  if(Melee.sword(e.getLeft())&&e.getLeft().isEnchanted()&&e.getOutput().is(e.getLeft().getItem())&&e.getOutput().getDamageValue()<e.getLeft().getDamageValue()
    &&e.getOutput().getEnchantments().equals(e.getLeft().getEnchantments())){
   q.item=e.getOutput().copy();Cloak.msg(p,"Нанесите руну, сохранив чары");
  }
 }
 static void crafted(Magic m,Relics.Work w){
  var q=trials.get(m.p);if(q!=null&&q.id==1&&w.id()==50&&q.item!=null&&ItemStack.matches(q.item,w.snapshot()))reward(m.p,q);
 }
 static boolean primed(ServerPlayer p,LivingEntity x){
  var q=trials.get(p);return q==null||q.id!=0||q.progress==99||q.hit>Melee.now(p)&&x.getUUID().equals(q.duel);
 }
 static void physical(ServerPlayer p,LivingEntity x,boolean rune){
  var q=trials.get(p);if(q==null||q.id!=0||x instanceof Eidolon)return;
  long t=Melee.now(p);
  if(q.progress==99)return;
  if(q.duel!=null&&!q.duel.equals(x.getUUID()))q.progress=0;
  if(rune&&x.getUUID().equals(q.duel)&&q.hit>t){q.hit=0;step(p,q,2);return;}
  q.duel=x.getUUID();q.hit=t+60;
  if(Loadout.get(p,3)==48&&Magic.of(p).left(48)<=0)Cloak.msg(p,"Руна готова · ударьте ту же цель за 3 с");
 }
 static void strike(Magic m,int id,LivingEntity x){
  var q=trials.get(m.p);if(q==null)return;
  if(q.id==3&&id==56&&q.places.size()==2&&m.p.distanceToSqr(q.guides.getFirst())<64)q.defend=m.now()+240;
  if(q.id==4&&(id==58||id==59)){q.fire=m.now()+200;Cloak.msg(m.p,"Перенесите жар к костру");}
  if(q.id==5&&id==65&&q.wait&&q.echo){q.wait=false;q.echo=false;step(m.p,q,3);}
 }

 static void use(ServerPlayer p,BlockPos pos){
  var q=trials.get(p);if(q==null||q.progress==99||!p.isShiftKeyDown()||!plain(p.getMainHandItem()))return;
  var m=Magic.of(p);long t=m.now();
  if(q.id==2){
   if(q.end!=null){Cloak.msg(p,"Проведите путника на берег");return;}
   var cells=IceSpan.route(p);
   if(cells.isEmpty()||cells.stream().anyMatch(q.places::contains)){Cloak.msg(p,"Нужна новая переправа длиной 1–3 блока");return;}
   q.end=Vec3.atBottomCenterOf(cells.getLast().relative(p.getDirection()).above());
   q.places.addAll(cells);IceSpan.create(m,cells);Omen.pulse(p,154,1,Vec3.atBottomCenterOf(cells.getFirst().above()));return;
  }
  if(pos==null||q.places.contains(pos)||p.distanceToSqr(pos.getCenter())>30)return;
  var b=m.level.getBlockState(pos);
  if(q.id==3&&q.places.size()<2&&Fields.snow(p,Vec3.atBottomCenterOf(pos.above()))){
   if(!q.places.isEmpty()){
    if(q.places.getFirst().distSqr(pos)<36||!guide(q,m,Eidolon.spawnPoint(p))){Cloak.msg(p,"Отойдите дальше от первого следа");return;}
    say(p,"Призовите волка у разведчика и защитите его 12 с.");
   }
   q.places.add(pos);Omen.local(p,null,155,Omen.RECALL,0,180,pos.getCenter().add(0,.6,0));
  }
  if(q.id==4&&b.getBlock() instanceof CampfireBlock&&q.fire>t){
   if(q.progress==0)q.until=Math.min(q.until,t+900);
   q.places.add(pos);q.fire=0;Omen.pulse(p,156,2,pos.getCenter());step(p,q,3);
  }
  if(q.id==5&&!q.wait&&(b.getBlock() instanceof SignBlock||b.is(Blocks.CHISELED_STONE_BRICKS))){
   q.places.add(pos);q.wait=true;Omen.pulse(p,157,1,pos.getCenter());say(p,"Снимите печать с противника «Похищением».");
  }
  if(q.id==6&&CampfireBlock.isLitCampfire(b)&&q.guides.stream().allMatch(g->!g.hasEffect(MobEffects.POISON)&&g.distanceToSqr(pos.getCenter())<25))reward(p,q);
 }
 @SubscribeEvent public static void onBlock(PlayerInteractEvent.RightClickBlock e){
  if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown()||!plain(e.getItemStack()))return;
  if(e.getLevel().getBlockState(e.getPos()).is(Blocks.ENCHANTING_TABLE)){
   e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
   if(e.getEntity() instanceof ServerPlayer p)report(p);
  }else if(e.getEntity() instanceof ServerPlayer p&&trials.containsKey(p)&&trials.get(p).id<7){
   e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);use(p,e.getPos());
  }
 }
 @SubscribeEvent public static void onItem(PlayerInteractEvent.RightClickItem e){
  if(e.getEntity() instanceof ServerPlayer p&&e.getHand()==InteractionHand.MAIN_HAND&&trials.containsKey(p)&&trials.get(p).id<7)use(p,null);
 }
}
