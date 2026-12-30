package fw.aware;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="frosteye")
public final class Melee {
 static final int[][] prices={northatlas.SeasonRates.costs(9),northatlas.SeasonRates.costs(10),northatlas.SeasonRates.costs(11),northatlas.SeasonRates.costs(12),northatlas.SeasonRates.costs(13),northatlas.SeasonRates.costs(14),northatlas.SeasonRates.costs(15),northatlas.SeasonRates.costs(16),northatlas.SeasonRates.costs(17),northatlas.SeasonRates.costs(18),northatlas.SeasonRates.costs(19),northatlas.SeasonRates.costs(20),northatlas.SeasonRates.costs(21),northatlas.SeasonRates.costs(22),northatlas.SeasonRates.costs(23),northatlas.SeasonRates.costs(24),northatlas.SeasonRates.costs(25),northatlas.SeasonRates.costs(26),northatlas.SeasonRates.costs(27)};
 static int rank(ServerPlayer p,int id){return Alchemy.r(p,100+id);}
 static int[] ranks(ServerPlayer p){int[] a=new int[19];for(int i=0;i<19;i++)a[i]=rank(p,i+9);return a;}
 static boolean learn(ServerPlayer p,int id){
  if(id<9||id>27)return false;
  int[] cost=prices[id-9];int r=rank(p,id);
  boolean blade=rank(p,9)>0,grip=rank(p,10)>0,read=rank(p,11)>0,parry=rank(p,12)>0,stab=rank(p,13)>0,duet=rank(p,15)>0;
  boolean ok=switch(id){
   case 9,10->true;case 11,17,19->blade||grip;case 12,18->grip;
   case 13,15,20->blade;case 14->read||parry;case 16->duet;
   case 21->stab||rank(p,20)>0;case 22->rank(p,15)>=2&&rank(p,16)>0;
   case 23->rank(p,19)>=2&&(rank(p,20)>0||stab);case 24->parry&&rank(p,18)>0;
   case 25->grip||rank(p,19)>0;case 26->read&&(stab||duet)||parry&&rank(p,14)>0;
   default->blade&&grip;
  };
  if(!ok||r>=cost.length||!northatlas.AtlasPoints.chargeMelee(p,cost[r]))return false;
  Alchemy.state(p).putInt("r"+(100+id),r+1);return true;
 }
 static final class State {
  final Guard guard=new Guard();
  final Heavy heavy=new Heavy();
  final Rhythm rhythm=new Rhythm();
  final Duet.Combo duet=new Duet.Combo();
  FrostArc arc; Cross cross; Crush crush; Whirl whirl;
  long counterTick=-1,thrustTick=-1,wind=-1,last=-1,paidTick=-1;
  long mark,readUntil,perfectUntil,tempo,chain,bonus,reflect,next,stepEnd,stepBonus;
  int counterId,thrustId,ordinary=-1,paid,count,arrows,second,forge=-1,stepSkill;
  int windSlot,paidSkill;
  long restedUntil,breathUntil,rimeUntil;
  ItemStack engraved;long engravedUntil;
  UUID chilled;
  boolean clockChanged=true;
  boolean rested;
  boolean off,previous,special,firstHit,readStrike,parried,markReady,perfectReply,longPoint,braced;
  UUID marked,victim;
  ItemStack windBlade,raised;
  Vec3 point,stepOrigin,stepDir;
  double stepMinimum;
  boolean busy(){return crush!=null||cross!=null||whirl!=null||arc!=null||second==15;}
 }
 static final Map<ServerPlayer,State> active=new WeakHashMap<>();
 static State state(ServerPlayer p){return active.computeIfAbsent(p,k->new State());}
 static long now(ServerPlayer p){return p.level().getGameTime();}
 static boolean sword(ItemStack s){return s.is(ItemTags.SWORDS)||s.getItem() instanceof SwordItem;}
 static boolean pair(ServerPlayer p){return Shadow.blade(p)&&sword(p.getOffhandItem());}
 // Lynx and the Witch inherit PathfinderMob directly. The generic Enemy
 // predicate would silently drop both from special attacks. Match only the
 // registered bosses, never NPCs, scenery or the Witch's harmless doubles.
 static boolean dungeonBoss(LivingEntity x){
  return switch(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()).toString()){
   case "frosttheatre:magpie","frostlynx:lamplighter","fwnocturne:glazier","frostwitchvisual:frost_witch"->true;
   default->false;
  };
 }
 public static boolean opponent(LivingEntity x){
  return Shadow.enemy(x)||dungeonBoss(x);
 }
 static boolean valid(ServerPlayer p,LivingEntity x){
  return x!=p&&x.isAlive()&&x.level()==p.level()&&!x.isSpectator()&&(Trials11.instructor(p,x)||opponent(x)&&!Aim.allied(p,x))
   &&(!(x instanceof ServerPlayer q)||!q.isCreative()&&p.canHarmPlayer(q))&&p.hasLineOfSight(x);
 }
 // Circular skills intersect the edge of a body, not the centre of its
 // feet. Vertical bounds, cover and aim are checked by each individual skill.
 static double floorGap(Vec3 origin,LivingEntity x){
  var box=x.getBoundingBox();
  double a=origin.x-Math.clamp(origin.x,box.minX,box.maxX);
  double b=origin.z-Math.clamp(origin.z,box.minZ,box.maxZ);
  return a*a+b*b;
 }
 static boolean clear(ServerPlayer p,Vec3 from,Vec3 to){
  return p.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
 }
 static int energy(ServerPlayer p){return Smoke.energy(p,now(p));}
 static void energy(ServerPlayer p,int n){
  p.getPersistentData().putInt("fwSmokeEnergy",Math.clamp(n,0,100));
  p.getPersistentData().putLong("fwSmokeAt",now(p));
 }
 static int cost(int id){
  return switch(id){
   case 13->10;case 14->12;case 15->14;
   case 19->20;case 20->25;case 21->30;case 22->32;case 23->35;case 24->22;case 25->15;
   default->0;
  };
 }
 static int cost(ServerPlayer p,int id){
  int base=cost(id)-(id==22&&Rhythm.primed(p)?8:0);
  return Blades11.wild(p)?Math.round(base*.8f):base;
 }
 static int cooldown(int id,int rank){
  return switch(id){
   case 13->90-10*rank;case 14->140-20*rank;case 15->120-20*rank;
   case 19,24->280-40*rank;case 20->220-20*rank;case 21->260-20*rank;
   case 22->280;case 23->300;case 25->190-30*rank;default->0;
  };
 }
 static boolean ready(ServerPlayer p,int id){
  long t=now(p);
  return t>=p.getPersistentData().getLong("fwMelee"+id)&&t>=p.getPersistentData().getLong("fwMeleeLock")
   &&!Magic.busy(p)&&!Mastery.busy(p)&&!NightMoves.busy(p)&&!Stealth.occupied(p)&&state(p).stepEnd<=t&&!state(p).busy()&&p.isAlive()&&!p.isSpectator()&&!p.isSleeping();
 }
 static boolean funded(ServerPlayer p,int id){return ready(p,id)&&NightMoves.funded(p,id);}
 static void pay(ServerPlayer p,int id){
  int expense=cost(p,id);long t=now(p);
  int spent=Math.min(energy(p),expense);
  NightMoves.ruby(p,expense-spent);
  energy(p,energy(p)-spent);
  var d=p.getPersistentData();
  d.putLong("fwMelee"+id,t+Trail.cooldown(p,id,cooldown(id,rank(p,id))));
  d.putLong("fwMeleeLock",t+switch(id){case 20->20;case 21->17;case 22->18;case 23->16;case 25->6;default->8;});
  var s=state(p);s.clockChanged=true;s.paid=spent;s.paidSkill=id;s.paidTick=t;s.rested=false;
  if(id==22&&Rhythm.primed(p)){
   Steel.show(p,16,5,p.position(),Steel.face(p));
   p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.43f,1.81f);
  }
  Cloak.stop(p);
 }
 // One receipt per paid action. The combo must start after a real block and
 // actually connect before its deadline, even when both hands or a crowd hit.
 static void refund(ServerPlayer p,int skill){
  var s=state(p);long t=now(p);int expense=s.paid;
  if(s.paidSkill!=skill||expense<=0||s.paidTick<0)return;
  s.paid=0;s.paidSkill=0;
  int r=rank(p,26);
  if(r<1||s.tempo<=t||s.paidTick<s.tempo-60)return;
  int before=energy(p),n=Math.min(100-before,Math.min(expense,r==1?6:10));
  s.tempo=0;
  if(n>0){
   energy(p,before+n);
   Steel.local(p,26,n);
   p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.28f,1.56f);
  }
 }
 static double base(ServerPlayer p){return p.getAttributeValue(Attributes.ATTACK_DAMAGE);}
 static double other(ServerPlayer p){
  double[] n={p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)};
  p.getOffhandItem().forEachModifier(EquipmentSlot.MAINHAND,(a,m)->{if(a.equals(Attributes.ATTACK_DAMAGE)&&m.operation()==AttributeModifier.Operation.ADD_VALUE)n[0]+=m.amount();});
  return n[0];
 }
 static String waitFor(ServerPlayer p,int id){
  long remaining=p.getPersistentData().getLong("fwMelee"+id)-now(p);
  if(remaining<=0)return "Завершите текущий приём";
  long tenth=(remaining+1)/2;
  return "До готовности "+(tenth/10)+(tenth%10==0?"":","+tenth%10)+" с";
 }
 static void cast(ServerPlayer p,int id,int side){
  if(id<19||id>25)return;
  int r=rank(p,id);State s=state(p);long t=now(p);
  if(r<1)return;
  boolean move=id==19||id==25||id==23;
  String fail=!ready(p,id)?waitFor(p,id):!NightMoves.funded(p,id)?"Выносливость "+energy(p)+" / "+cost(p,id):
   id==24&&!Guard.active(p)?"Поднимите щит":id!=24&&p.isUsingItem()?"Завершите использование предмета":
   id==22&&!Cross.armed(p)?"Нужны два клинка":id>=20&&id<=23&&!Shadow.blade(p)?"Возьмите клинок":
   move&&(!p.onGround()||p.isPassenger()||p.isInWaterOrBubble()||p.isFallFlying()||p.getAbilities().flying||p.isInLava()||p.getPersistentData().getLong("fwSharedDashUntil")>t)?"Нужна опора и готовый рывок":null;
  if(fail!=null){Cloak.msg(p,fail);return;}
  if(move){
   double yaw=Math.toRadians(p.getYRot()+(id==25?(side>0?-90:90):0));
   Vec3 v=new Vec3(-Math.sin(yaw),0,Math.cos(yaw));
   double dist=id==23?Crush.path(p,v):Dash.advance(p,v,id==19?3+r:1.5+.5*r);
   if(dist<.3){Cloak.msg(p,"Путь закрыт");return;}
   dist=NightMoves.edge(p,v,dist);
   pay(p,id);Weave.dodge(p);
   p.getPersistentData().putLong("fwSharedDashUntil",t+20);
   p.getPersistentData().putLong("fwStealthAfterMelee",t+200);
   s.stepBonus=0;s.stepOrigin=null;
   if(dist<.08)return;
   if(id==23){s.crush=new Crush(p,v,dist);Rhythm.reset(p,s);}
   else{
    s.stepSkill=id;s.stepDir=v;s.stepEnd=t+Dash.ticks(id,dist);
    s.stepMinimum=.80*(id==19?3+r:1.5+.5*r);
    s.stepOrigin=dist>=s.stepMinimum?p.position():null;
    PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Dash.Run(p.getId(),v.x,v.z,dist,id));
   }
   p.level().playSound(null,p.blockPosition(),SoundEvents.BREEZE_SLIDE,SoundSource.PLAYERS,id==25?.41f:.57f,id==25?1.54f:1.07f);
   return;
  }
  if(id==22&&Cross.find(p,p.getLookAngle(),p.getMainArm()==HumanoidArm.RIGHT?1:-1,null)==null){Cloak.msg(p,"Нет цели");return;}
  pay(p,id);
  if(id==24){
   s.reflect=t+8+8*r;s.arrows=r*2;s.raised=p.getUseItem();
   Steel.show(p,24,s.arrows,Steel.shield(p),Steel.face(p));
   p.level().playSound(null,p.blockPosition(),SoundEvents.ARMOR_EQUIP_CHAIN.value(),SoundSource.PLAYERS,.5f,1.35f);
   return;
  }
  Rhythm.reset(p,s);s.stepBonus=0;
  if(id==20)s.whirl=new Whirl(p,r);
  if(id==21)s.arc=new FrostArc(p,r);
  if(id==22){Blades11.reset(p);s.cross=new Cross(p);}
 }
 public static void wind(ServerPlayer p,int delay,boolean off){
  var s=state(p);if(!Shadow.blade(p)||s.busy()||p.isUsingItem()||delay<=0){s.wind=-1;return;}
  s.wind=now(p)+Math.clamp(delay,1,Math.max(1,(int)Math.ceil(p.getCurrentItemAttackStrengthDelay())));
  s.rested=p.getAttackStrengthScale(.5f)>=.98f&&rank(p,9)>0;
  s.restedUntil=s.wind+2;
  s.braced=false;s.windSlot=p.getInventory().selected;s.windBlade=p.getMainHandItem();s.off=off;
 }
 // BC already synchronises the skeleton. Observers need only one compact
 // accent cue per committed wind-up. This never selects a damage path.
 public static void motion(ServerPlayer p,int delay,boolean off,String animation){
  wind(p,delay,off);
  State s=state(p);
  if(s.wind<now(p)||animation==null)return;
  Blades11.step(p);
  int kind=9;
  if(animation.equals("frosteye:point_stab")||animation.equals("frosteye:pole_stab"))kind=13;
  else if(animation.equals("frosteye:riposte_uppercut_right")&&Counter.armed(p))kind=14;
  else if(animation.equals("frosteye:flow_swipe_horizontal_right")&&s.bonus>now(p))kind=16;
  else if(animation.equals("frosteye:duet_slash_horizontal_right")&&Duet.available(p))kind=15;
  else if(p.getMainHandItem().is(Pierce.CLAYMORE.get()))kind=animation.endsWith("slam")?18:17;
  int sign=(p.getMainArm()==HumanoidArm.RIGHT?1:-1)*(off||kind==17&&animation.endsWith("left")?-1:1);
  PacketDistributor.sendToPlayersTrackingEntity(p,new Steel(p.getId(),29,sign*(kind*32+Math.clamp(delay,1,30)),p.position(),p.getLookAngle()));
 }
 public static void cancelWind(ServerPlayer p){
  var s=state(p);
  if(s.wind>=now(p))PacketDistributor.sendToPlayersTrackingEntity(p,new Steel(p.getId(),29,0,p.position(),Vec3.ZERO));
  s.wind=-1;s.braced=false;s.rested=false;
 }
 public static void miss(ServerPlayer p){
  var s=state(p);cancelWind(p);Rhythm.reset(p,s);Blades11.reset(p);Trials11.miss(p);
  if(s.mark>now(p)&&Counter.available(p))Counter.clear(p);
 }
 @SubscribeEvent public static void hit(LivingIncomingDamageEvent e){
  if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||!e.getSource().is(DamageTypes.PLAYER_ATTACK)||e.getAmount()<=0)return;
  var s=state(p);var x=e.getEntity();long t=now(p);
  if(s.special)return;
  if(Mastery.busy(p)||Stealth.occupied(p)||(s.busy()&&s.duet.contact!=t)||s.stepEnd>t+2){e.setCanceled(true);return;}
  if(!Shadow.blade(p))return;
  s.wind=-1;
  // Take only the intended target from the BC request. Suppress collateral
  // sweeping, including vanilla Sweeping Edge and repeat packets on this tick.
  if(s.duet.contact==t||s.counterTick==t||s.thrustTick==t){
   int id=s.duet.contact==t?15:s.counterTick==t?14:13;
   int target=id==15?s.duet.target:id==14?s.counterId:s.thrustId;
   if(target!=x.getId()||s.last==t||!valid(p,x)){e.setCanceled(true);return;}
   s.last=t;s.ordinary=-1;
   double dmg=id==15?s.duet.rightDamage:base(p)*((id==14?1.1:1)+.1*rank(p,id));
   e.setAmount((float)dmg);return;
  }
  if(s.last==t||!valid(p,x))return;
  s.last=t;s.ordinary=x.getId();
  s.readStrike=s.readUntil>t&&x.getUUID().equals(s.marked)&&rank(p,11)>0;
  double bonus=rank(p,9)*.03;
  if(s.readStrike)bonus+=.05+.05*rank(p,11);
  e.setAmount((float)(e.getAmount()*(1+bonus)));
  if(s.heavy.primary==x)s.heavy.damage=e.getAmount();
 }
 @SubscribeEvent public static void sweepEvent(net.neoforged.neoforge.event.entity.player.SweepAttackEvent e){
  if(e.getEntity() instanceof ServerPlayer p)Heavy.sweep(p,e);
 }
 @SubscribeEvent public static void landed(LivingDamageEvent.Post e){
  if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||!e.getSource().is(DamageTypes.PLAYER_ATTACK)||e.getNewDamage()<=0)return;
  var s=state(p);long t=now(p);
  if(s.special||s.last!=t)return;
  var x=e.getEntity();
  if(s.thrustTick==t&&s.thrustId==x.getId()){
   if(s.longPoint){
    // Reward judging the outer part of the blade, not walking into the hitbox.
    p.getPersistentData().putLong("fwMelee13",t+cooldown(13,rank(p,13))-20);
    s.clockChanged=true;
   }
   Lunge.contact(p,s.point,s.longPoint);refund(p,13);return;
  }
  if(s.counterTick==t&&s.counterId==x.getId()){
   Counter.impact(p,x,s.perfectReply);refund(p,14);return;
  }
  if(s.duet.contact==t&&s.duet.target==x.getId()){
   s.firstHit=true;Duet.impact(p,x,false);refund(p,15);
  }else if(s.ordinary==x.getId()){
   NightTricks.imprint(p,x);
   s.ordinary=-1;
   if(Relics.cadence(p.getMainHandItem())){
    s.engraved=p.getMainHandItem();
    s.engravedUntil=t+(int)Math.ceil(p.getCurrentItemAttackStrengthDelay())+1;
   }
   // A deliberate, fully recovered ordinary attack sustains the next move.
   // Costly attacks, collateral damage and a last-tick weapon swap do not.
   if(s.rested&&s.restedUntil>=t&&s.breathUntil<=t&&p.getMainHandItem()==s.windBlade&&s.windSlot==p.getInventory().selected){
    int before=energy(p),r=rank(p,9);
    s.breathUntil=t+20;
    if(r>0&&before<100){
     int gain=Math.min(100-before,r+1);
     energy(p,before+gain);Steel.local(p,9,10+gain);
    }
   }
   s.rested=false;
   if(s.rimeUntil>t&&x.getUUID().equals(s.chilled)){
    s.rimeUntil=0;s.chilled=null;
    if(x.hasEffect(FrostArc.RIME)){
     var tags=p.getPersistentData();
     tags.putLong("fwMelee21",Math.max(t,tags.getLong("fwMelee21")-40));
     s.clockChanged=true;
     Steel.impact(p,x,21,3);
     p.level().playSound(null,x.blockPosition(),SoundEvents.AMETHYST_CLUSTER_BREAK,SoundSource.PLAYERS,.59f,1.4f);
    }
   }
   if(s.heavy.primary==x)s.heavy.connected=true;
   if(s.readStrike){Counter.clear(p);Steel.impact(p,x,11,1);}
   else if(rank(p,9)>0&&s.heavy.primary!=x&&!s.rhythm.charged){
    int sign=(p.getMainArm()==HumanoidArm.RIGHT?1:-1)*(s.off?-1:1);
    Steel.impact(p,x,9,sign*(s.braced?2:1));
   }
   // Holding a real blow during wind-up pays off only if the return lands.
   if(s.braced&&rank(p,10)>0){
    s.braced=false;
    if(!Crush.fixed(x)){
     var axis=x.position().subtract(p.position()).normalize();
     x.knockback(.11+.04*rank(p,10),-axis.x,-axis.z);
    }
   }
   if(s.stepBonus>t){
    s.stepBonus=0;Steel.local(p,s.stepSkill,0);
    var dir=s.stepSkill==19?s.stepDir:x.position().subtract(p.position()).multiply(1,0,1).normalize();
    if(!Crush.fixed(x))x.knockback(s.stepSkill==19?.33:.20,-dir.x,-dir.z);
    Steel.impact(p,x,s.stepSkill,2);
   }
  }else return;
  if(s.rhythm.pending&&s.rhythm.victim==null)s.rhythm.victim=x;
 }
 @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void block(LivingShieldBlockEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p)||!e.getBlocked()||!e.getOriginalBlock()||!Guard.active(p)||e.getBlockedDamage()<=0)return;
  State s=state(p);long t=now(p);
  s.guard.hit(p,e);
  if(rank(p,26)>0){
   s.tempo=t+60;Steel.local(p,26,0);
  }
  if(!(e.getDamageSource().getDirectEntity() instanceof LivingEntity x)||!valid(p,x)||p.distanceTo(x)>4)return;
  NightMoves.block(p,t);
  int read=rank(p,11),parry=rank(p,12);
  int age=p.getTicksUsingItem()-5;
  boolean perfect=parry>0&&!s.parried&&age>=0&&age<(parry==1?5:8);
  if(!perfect&&read==0)return;
  if(perfect){
   s.parried=true;
   float left=e.getDamageContainer().getNewDamage()-e.getBlockedDamage();
   if(left>0)e.setBlockedDamage(e.getBlockedDamage()+left*(parry==1?.4f:.6f));
   Vec3 v=x.position().subtract(p.position()).multiply(1,0,1).normalize();
   if(!Crush.fixed(x))x.knockback(parry==1?.19:.27,-v.x,-v.z);
   Steel.show(p,12,parry,Steel.shield(p),v);
   Gear11.parry(p);Trials11.parry(p,x);
  }
  long old=x.getUUID().equals(s.marked)?s.mark:0;
  if(perfect)s.perfectUntil=t+40;else if(old==0)s.perfectUntil=0;
  s.marked=x.getUUID();s.readUntil=read==0?0:t+(read==1?30:50);
  s.mark=Math.max(old,Math.max(perfect?t+40:0,s.readUntil));
  Counter.mark(p,x,perfect);
 }
 static void endWard(ServerPlayer p,State s){
  s.raised=null;s.arrows=0;
  if(s.reflect!=0){s.reflect=0;Steel.show(p,24,0,p.position(),Vec3.ZERO);}
 }
 static void lower(ServerPlayer p,State s){
  s.parried=false;s.guard.plant(p,false);endWard(p,s);
 }
 @SubscribeEvent public static void release(LivingEntityUseItemEvent.Stop e){
  if(e.getEntity() instanceof ServerPlayer p){Guard.walk(p,0);lower(p,state(p));}
 }
 @SubscribeEvent public static void knock(LivingKnockBackEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p)||e.getStrength()<=0)return;
  State s=state(p);int a=rank(p,10),b=rank(p,18);
  boolean blade=s.wind>=now(p)&&s.windSlot==p.getInventory().selected&&s.windBlade==p.getMainHandItem()&&Shadow.blade(p)&&!p.isUsingItem();
  float grip=blade&&a>0?(a==1?.3f:.5f):0;
  float shield=b>0&&s.guard.matches(p,e)?(b==1?.35f:.6f):0;
  if(grip>0&&!s.braced){
   s.braced=true;
   Steel.show(p,10,a,p.position(),new Vec3(e.getRatioX(),0,e.getRatioZ()).normalize());
   p.playNotifySound(SoundEvents.ARMOR_EQUIP_IRON.value(),SoundSource.PLAYERS,.28f,.82f);
  }
  e.setStrength(e.getStrength()*(1-Math.max(Oaths.footing(p,e),Math.max(grip,shield))));
 }
 static void modifier(ServerPlayer p,net.minecraft.core.Holder<Attribute> attr,String name,double amount,AttributeModifier.Operation op){
  var a=p.getAttribute(attr);if(a==null)return;
  var id=ResourceLocation.fromNamespaceAndPath("frosteye",name);var old=a.getModifier(id);
  if(old!=null&&old.amount()==amount)return;
  if(old!=null)a.removeModifier(id);
  if(amount!=0)a.addTransientModifier(new AttributeModifier(id,amount,op));
 }
 static void clearPlayer(ServerPlayer p){
  State s=active.remove(p);if(s==null)return;
  modifier(p,Attributes.ATTACK_SPEED,"blade_speed",0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
  Guard.walk(p,0);modifier(p,Attributes.ENTITY_INTERACTION_RANGE,"lunge",0,AttributeModifier.Operation.ADD_VALUE);
 }
 @SubscribeEvent public static void leave(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){
  if(e.getEntity() instanceof ServerPlayer p)clearPlayer(p);
 }
 @SubscribeEvent public static void change(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e){
  if(e.getEntity() instanceof ServerPlayer p)clearPlayer(p);
 }
 @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  if(!p.isAlive()||p.isSpectator()){clearPlayer(p);return;}
  var s=state(p);long t=now(p);
  if(s.braced&&(t>s.wind+1||s.windBlade!=p.getMainHandItem()||p.isUsingItem()))s.braced=false;
  if(s.crush!=null)s.crush.tick(p,s);
  if(s.cross!=null)s.cross.tick(p,s);
  if(s.arc!=null)s.arc.tick(p,s);
  if(s.whirl!=null)s.whirl.tick(p,s);
  if(s.second==15)Duet.follow(p,s,t);
  if(s.stepOrigin!=null&&t>=s.stepEnd){
   var delta=p.position().subtract(s.stepOrigin);
   if(t>s.stepEnd+8||Math.abs(delta.y)>1.25||delta.horizontalDistance()>6.7||p.isPassenger()||p.isFallFlying()||p.isInWaterOrBubble()||
      Math.abs(delta.x*s.stepDir.z-delta.z*s.stepDir.x)>.50)s.stepOrigin=null;
   else if(delta.dot(s.stepDir)>=s.stepMinimum){
    s.stepBonus=t+20;s.stepOrigin=null;
    Steel.local(p,s.stepSkill,1);
   }
  }
  if(!p.getMainHandItem().is(Pierce.CLAYMORE.get()))s.heavy.finishUntil=0;
  Rhythm.tick(p,s,t);
  int stance=rank(p,18),lunge=rank(p,13);
  double speed=rank(p,9)*.05;
  if(s.bonus>t)speed=Math.max(speed,rank(p,16)==1?.25:.4);
  // Pay back 5% of the final half of recovery. No change to a fresh
  // wind-up, misses, alternating off-hand attacks or a weapon just drawn.
  if(s.engraved!=null){
   if(t>=s.engravedUntil||s.engraved!=p.getMainHandItem()||!Relics.cadence(s.engraved)||s.busy())s.engraved=null;
   else if(p.getAttackStrengthScale(0)>=.5f)speed=(1+speed)/.975-1;
  }
  modifier(p,Attributes.ATTACK_SPEED,"blade_speed",Shadow.blade(p)?speed:0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
  boolean guard=Guard.active(p);
  s.guard.plant(p,guard&&stance>0);
  Guard.walk(p,guard?stance:0);
  modifier(p,Attributes.ENTITY_INTERACTION_RANGE,"lunge",lunge>0&&Shadow.blade(p)&&Loadout.get(p,3)==13&&funded(p,13)?lunge==1?.3:.5:0,AttributeModifier.Operation.ADD_VALUE);
  if(s.mark>0){
   if(s.mark<=t||!(p.serverLevel().getEntity(s.marked) instanceof LivingEntity foe)||!foe.isAlive()||foe.level()!=p.level())Counter.clear(p);
   else if(s.markReady!=Counter.available(p))Counter.mark(p,foe,false);
  }
  if(!guard)lower(p,s);
  // A timed ward expiring doesn't lower the shield or spend the planted block.
  else if(s.raised!=null&&(s.raised!=p.getUseItem()||t>=s.reflect))endWard(p,s);
  Duet.sync(p,s);
  SteelTimers.sync(p,s);
  int forge=rank(p,27);
  if(s.forge!=forge){s.forge=forge;Steel.local(p,28,forge);}
 }
 @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
 public static void deflect(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event){
  if(!(event.getProjectile() instanceof Arrow a)||a.getType()!=EntityType.ARROW||!a.getPickupItemStackOrigin().is(Items.ARROW)||a.getPierceLevel()>0)return;
  if(!(event.getRayTraceResult() instanceof EntityHitResult hit)||!(hit.getEntity() instanceof ServerPlayer p)||!Guard.active(p))return;
  var s=state(p);
  if(s.reflect<=now(p)||s.arrows<=0||s.raised!=p.getUseItem()||a.getOwner()==p)return;
  Vec3 v=a.getDeltaMovement(),look=Steel.face(p);
  if(v.lengthSqr()<.001||v.normalize().dot(look)>-.60)return;
  Vec3 side=new Vec3(look.z,0,-look.x);
  var loc=hit.getLocation();
  double lateral=loc.subtract(p.position()).dot(side);
  int sign=Math.abs(lateral)>.035?(lateral>0?1:-1):((s.arrows&1)==0?1:-1);
  // One existing arrow, glancing out and away from the face of the shield.
  // Never teleport through a wall beside the player or turn into a homing shot.
  Vec3 outgoing=side.scale(sign).add(look.scale(.31)).add(0,.15,0).normalize();
  Vec3 contact=loc.add(look.scale(.37));
  if(!clear(p,loc,contact))return;
  event.setCanceled(true);s.arrows--;
  a.setPos(contact);a.setCritArrow(false);
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),14,48*201+100+sign*64));
  double speed=v.length()*.69;
  var stop=p.level().clip(new ClipContext(contact,contact.add(outgoing.scale(speed)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
  if(stop.getType()!=HitResult.Type.MISS)speed=Math.max(0,contact.distanceTo(stop.getLocation())-.03);
  a.setDeltaMovement(outgoing.scale(speed));a.hurtMarked=true;
  Steel.show(p,24,-1-s.arrows,contact,outgoing);
  p.level().playSound(null,p.blockPosition(),SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.55f,1.35f+.06f*s.arrows);
  p.level().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_HIT_GROUND,SoundSource.PLAYERS,.32f,1.76f);
  if(s.arrows==0)s.reflect=0;
 }
 public static int forgeRank(net.minecraft.world.entity.player.Player p,ItemStack left){
  if(p==null||left.isEmpty()||!sword(left))return 0;
  return Math.clamp(p instanceof ServerPlayer sp?rank(sp,27):p.getPersistentData().getInt("fwForge"),0,2);
 }
 public static void forged(net.minecraft.world.entity.player.Player user,net.minecraft.core.BlockPos where,int r){
  if(!(user instanceof ServerPlayer p))return;
  Steel.show(p,27,r,Vec3.atBottomCenterOf(where).add(0,1.025,0),Steel.face(p));
  p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.62f,.84f+.18f*r);
 }
}
