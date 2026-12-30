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

/** One transient spellbook per connected caster. Permanent state resides in Codex and AtlasPoints. */
@EventBusSubscriber(modid="frosteye")
public final class Magic {
 static final Map<ServerPlayer,Magic> active=new IdentityHashMap<>();
 static Magic of(ServerPlayer p){return active.computeIfAbsent(p,Magic::new);}
 static boolean busy(ServerPlayer p){var m=active.get(p);return m!=null&&(m.cast!=null||m.work!=null);}
 static boolean locked(ServerPlayer p){return busy(p)||Codex.data(p).getLong("combat")>Melee.now(p);}
 static boolean formBusy(ServerPlayer p,int id){var m=active.get(p);return m!=null&&(id==155&&m.keeper!=null||id==154&&(m.field!=null||!m.bridge.isEmpty()));}
 final Solitary light=new Solitary();
 final ServerPlayer p;
 final ServerLevel level;
 final Map<LivingEntity,Long> cracks=new HashMap<>();
 final Map<LivingEntity,Weave.Burn> flames=new HashMap<>();
 final Map<LivingEntity,Long> fuses=new HashMap<>();
 final Map<LivingEntity,Long> weakness=new HashMap<>();
 final List<Fields.Bolt> bolts=new ArrayList<>();
 final List<IceSpan> bridge=new ArrayList<>();
 final Deque<Fields.Trace> trail=new ArrayDeque<>();
 final Map<LivingEntity,Long> scald=new HashMap<>();
 final Map<LivingEntity,Long> trailHit=new HashMap<>();
 final Deque<Relics.Sighting> path=new ArrayDeque<>();
 LivingEntity seal,mist,chill,spring,star,bladeTarget;
 long sealUntil,mistUntil,chillUntil,springUntil,springNext,starUntil,bladeUntil;
 long veilUntil,swapUntil,trailEnd,trailUntil;
 long request=-1;
 int regen,guards,sequence,commands;
 int bladeSlot;ItemStack blade;
 Fields.Wall wall;Fields.Trap trap;Fields.Field field;
 Eidolon wolf,image,keeper,guard;
 Relics.Sun sun;Relics.Work work;
 Aim cast;int hand;ItemStack held,offhand;long release;
 int last,combo;long since;LivingEntity previous;
 Magic(ServerPlayer p){this.p=p;level=p.serverLevel();}
 long now(){return level.getGameTime();}
 int r(int id){return rank(p,id);}
 boolean kin(int school){return Codex.affinity(p,school);}
 int mana(){return Vitals.mana(p);}
 void give(int n){if(n>0)Vitals.setMana(p,mana()+n);}
 void combat(){
  var d=Codex.data(p);d.putLong("combat",now()+160);d.putLong("rest",now()+600);
 }
 int price(int id){
  int base=Arcana.at(id).price();
  if(Arcana.attack(id))return Math.max(1,cost(p,base)-Relics.inscription(p.getMainHandItem()));
  return cost(p,base);
 }
 static int cost(ServerPlayer p,int n){int r=rank(p,46);return (n*(r==0?100:95-5*r)+99)/100;}
 long left(int id){
  var d=Codex.data(p);var a=Arcana.at(id);
  return Math.max(Math.max(Codex.time(p,id),d.getLong("global")),a.group()==0?0:d.getLong("lock"+a.group()))-now();
 }
 void pay(int id){pay(id,price(id));}
 void pay(int id,int amount){
  var d=Codex.data(p);var a=Arcana.at(id);long t=now();
  d.putLong("cd."+a.key(),t+a.cooldown());d.putLong("global",t+13);
  if(a.group()>0)d.putLong("lock"+a.group(),t+a.group());
  spend(amount);Melee.state(p).clockChanged=true;
  if(r(46)>0)Omen.passive(p,46);
 }
 void spend(int amount){
  Vitals.setMana(p,mana()-amount);regen=0;
  Codex.data(p).putLong("pause",now()+40);combat();Cloak.stop(p);
 }
 boolean available(){
  return northatlas.AtlasPoints.canUse(p)&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isSleeping()&&level==p.level()&&p.connection!=null&&
   !p.isUsingItem()&&!p.isPassenger()&&p.containerMenu==p.inventoryMenu&&!Melee.state(p).busy()&&Melee.state(p).stepEnd<=now()
   &&!Defense.acting(p)&&!Stealth.occupied(p)&&work==null&&cast==null&&!Mastery.busy(p)&&!NightMoves.busy(p)&&!Oaths.silenced(p);
 }
 static void cast(ServerPlayer p,int id){
  if(!Arcana.active(id)||Arcana.attack(id)||!northatlas.AtlasPoints.canUse(p)||rank(p,id)<1||p.isRemoved()||p.isSpectator()||!p.isAlive())return;
  boolean assigned=false;for(int j=0;j<3;j++)if(Loadout.get(p,j)==id)assigned=true;
  if(!assigned)return;
  var m=of(p);
  if(m.request==m.now())return;m.request=m.now();
  if(!m.available()){Cloak.msg(p,"Завершите текущее действие");return;}
  if(m.light.recast(m,id))return;
  if(Codex.data(p).getLong("global")>m.now()){Cloak.msg(p,"Завершите предыдущее заклинание");return;}
  if(Relics.command(m,id))return;
  long left=m.left(id);
  if(left>0){Cloak.msg(p,"До готовности "+String.format(Locale.ROOT,"%.1f",left/20.)+" с");return;}
  var a=new Aim(p,id).prepare(m);
  if(a.fail!=null){Cloak.msg(p,a.fail);return;}
  int needed=HighMagic.cost(m,a);
  if(m.mana()<needed){Cloak.msg(p,"Мана · "+m.mana()+" / "+needed);return;}
  m.begin(a);
 }
 void begin(Aim a){
  int id=a.id;int wait=Arcana.at(id).prep();
  // A fast follow-up must land after the opener's vanilla hurt window.
  // Never reset the victim's invulnerability for unrelated attackers.
  if(id==152&&a.x!=null&&bladeReady(a.x))wait=Math.max(wait,(int)(bladeUntil-now()-49));
  int need=HighMagic.cost(this,a);
  if(mana()<need)return;
  if(id!=73){pay(id,need);HighMagic.charged(this,a);}
  cast=a;guards=r(40);release=now()+wait;
  held=p.getMainHandItem();offhand=p.getOffhandItem();hand=p.getInventory().selected;
  if(id>=152)last=0;
  trailUntil=0;
  if(wait==0){finish();return;}
  Omen.emit(p,a.x,id,Omen.WIND,r(id),wait,p.getEyePosition(),a.at);
 }
 void breakCast(){
  if(cast==null)return;
  int fraction=(int)(1000*Math.clamp(1.-(release-now())/(double)Math.max(1,Arcana.at(cast.id).prep()),0.,1.));
  Omen.emit(p,null,cast.id,Omen.STOP,fraction,6,p.getEyePosition(),p.position());
  held=offhand=null;cast=null;guards=0;last=0;Cloak.msg(p,"Подготовка прервана");
 }
 void hit(float damage){
  if(damage<=0)return;
  combat();
  if(work!=null)Relics.cancel(this);
  if(cast==null||cast.id==152)return;
  if(damage<=2&&guards>0){guards--;Omen.aura(p,p,40,guards,10);return;}
  breakCast();
 }
 void finish(){
  Aim a=cast;int id=a.id;a.completed=now();cast=null;held=offhand=null;guards=0;sequence++;
  if(id==73){
   if(!Solitary.removable(p,r(73))||mana()<price(73)){Cloak.msg(p,"Очищение не требуется");return;}
   pay(73);
  }
  Omen.emit(p,a.x,id,Omen.RELEASE,r(id),9,p.getEyePosition(),a.at);
  if(id==41||id==58){Fields.launch(this,a);return;}
  if(a.x!=null&&!Aim.sees(p,a.x,a.range)){miss(a);return;}
  if(a.x!=null&&!(id>=70&&id<=74||id==55)&&!Aim.enemy(p,a.x)){miss(a);return;}
  if((id==43||id==44||id==49||id==53||id==63)&&(!Melee.clear(p,p.getEyePosition(),a.at.add(0,.12,0))||p.position().distanceTo(a.at)>a.range+.15)){miss(a);return;}
  if(id==154&&!NorthIce.spanValid(this,a)){give(price(154)+a.extra);Codex.data(p).remove("cd."+Arcana.at(154).key());Melee.state(p).clockChanged=true;miss(a);return;}
  if(id>=152){Relics.use(this,a);return;}
  if(Weave.apply(this,a))end(id,a.x,now());else miss(a);
 }
 long intercepted=-1;
 void miss(Aim a){last=0;if(intercepted==now())return;Omen.pulse(p,a.id,-1,a.at);Cloak.msg(p,"Цель ушла");}
 boolean bladeReady(LivingEntity x){
  return x==bladeTarget&&bladeUntil>now()&&p.getMainHandItem()==blade&&p.getInventory().selected==bladeSlot&&Relics.dedication(blade)>0;
 }
 long crack(LivingEntity x){return cracks.getOrDefault(x,0L);}
 int embers(LivingEntity x){var fire=flames.get(x);return fire==null?0:fire.remaining;}
 boolean sealed(LivingEntity x){return seal==x&&sealUntil>now();}
 boolean pair(int from,int to){return pairAt(from,to,now());}
 // A short flight may end past the window. Only successful impacts count,
 // but the interval is measured between releases, independent of distance.
 boolean pairAt(int from,int to,long when){
  int window=from==43||from==58?60:80;
  return last==from&&when>=since&&when<since+window&&r(from)>0&&r(to)>0&&Codex.data(p).getLong("pair")<=when;
 }
 boolean on(int from,Aim a){return pairAt(from,a.id,a.completed<0?now():a.completed)&&previous==a.x;}
 void link(int key,LivingEntity x,Vec3 at){
  combo=key;last=0;previous=null;Codex.data(p).putLong("pair",now()+160);
  Omen.emit(p,x,Weave.second[key],Omen.COMBO,key,23,at,Omen.middle(p));
 }
 void end(int id,LivingEntity x,long t){
  if(Codex.data(p).getLong("pair")>t){last=0;return;}
  last=id;previous=x;since=t;
 }

 // Bit n represents one available follow-up from book 155+n. A follow-up
 // never clears or replaces the actual skill cooldown.
 int commandMask(){
  if(keeper==null&&sun==null&&guard==null&&star==null&&light.rayEnd<=now())return 0;
  long t=now();
  if(!available())return 0;
  if(Codex.data(p).getLong("global")>t)return light.flags(this);
  int flags=0;
  if(Aim.live(p,keeper)&&keeper.orders<3&&keeper.order<=t&&keeper.energy>=15&&mana()>=cost(p,10)
    &&p.distanceToSqr(keeper)<=36&&p.hasLineOfSight(keeper))flags|=1;
  if(sun!=null&&t-sun.started()>=13)flags|=2;
  if(Aim.live(p,guard)&&guard.swing<=0&&guard.remaining()>=14&&Aim.enemy(p,guard.chosen))flags|=4;
  flags|=light.flags(this);
  return flags;
 }
 void tick(){
  long t=now();
  if(cast!=null){
   if(p.isSleeping()||p.isUsingItem()||p.isPassenger()||hand!=p.getInventory().selected||held!=p.getMainHandItem()||offhand!=p.getOffhandItem()||p.containerMenu!=p.inventoryMenu||Melee.state(p).busy())breakCast();
   else if(t>=release)finish();
  }
  var d=Codex.data(p);
  if(mana()<100&&t>=d.getLong("pause")){
   regen+=d.getLong("combat")>t?3:8;
   if(regen>=20){give(regen/20);regen%=20;}
  }else regen=0;
  if(blade!=null&&(t>=bladeUntil||p.getMainHandItem()!=blade||p.getInventory().selected!=bladeSlot)){
   blade=null;bladeTarget=null;
  }
  if(t>=since+90){last=0;previous=null;}
  Weave.tick(this);
  Fields.tick(this);
  Relics.tick(this);
  int flags=commandMask();if(commands!=flags){commands=flags;Melee.state(p).clockChanged=true;}
  if(t%5==0)Runes.scan(this);
 }
 static void clear(ServerPlayer p){
  var m=active.remove(p);
  Runes.clear(p);
  if(m==null)return;
  m.light.clear(m);if(m.commands!=0)Melee.state(p).clockChanged=true;
  m.breakCast();
  if(m.work!=null)Relics.cancel(m);
  for(Entity x:new Entity[]{m.image,m.wolf,m.keeper,m.guard})if(x!=null)x.discard();
  for(var x:m.bridge)x.discard();
  if(m.field!=null)m.field.clear(m);
  if(!p.isRemoved()&&p.connection!=null&&m.level==p.level())Omen.emit(p,null,40,Omen.FADE,0,1,p.position(),p.position());
 }
 @SubscribeEvent public static void player(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p)||p.connection==null||p.isFakePlayer())return;
  var m=active.get(p);
  if(p.isRemoved()||!northatlas.AtlasPoints.canUse(p)||m!=null&&m.level!=p.level()){
   if(m!=null)clear(p);return;
  }
  if(m==null&&(Codex.data(p).getBoolean("mage")||Vitals.mana(p)<100||rank(p,40)>0||rank(p,46)>0||rank(p,52)>0||rank(p,58)>0||rank(p,64)>0||rank(p,70)>0))m=of(p);
  if(m!=null)m.tick();
 }
 @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
 @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
 @SubscribeEvent public static void down(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
 @SubscribeEvent public static void clone(PlayerEvent.Clone e){
  if(e.getEntity() instanceof ServerPlayer p&&e.getOriginal() instanceof ServerPlayer old){
   p.getPersistentData().putInt("fwMana",Vitals.mana(old));Melee.state(p).clockChanged=true;
  }
 }
 @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent e){active.clear();Runes.reset();}
}
