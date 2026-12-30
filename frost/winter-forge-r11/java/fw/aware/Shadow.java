package fw.aware;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import io.netty.buffer.ByteBuf;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Shadow {
 record Fx(int id,int kind,int ticks) implements CustomPacketPayload{
  static final Type<Fx> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","shadow"));
  public Type<Fx> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Fx> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Fx v){b.writeInt(v.id).writeInt(v.kind).writeInt(v.ticks);}
   public Fx decode(ByteBuf b){return new Fx(b.readInt(),b.readInt(),b.readInt());}
  };
 }
 static class Prep {long since,until;Prep(long t){since=t;}}
 static class State {
  Map<UUID,Prep> hiding=new HashMap<>();
  Set<UUID> eligible=new HashSet<>();
  long deadline,started=-100;boolean any,ready;int rank,slot;
  net.minecraft.world.item.ItemStack weapon;LivingEntity victim,impact;int impactRank;long impactTime;
 }
 static final Map<ServerPlayer,State> states=new WeakHashMap<>();
 static int rank(Player p){return p instanceof ServerPlayer sp&&Loadout.get(sp,3)==81?Stealth.effect(sp,81):0;}
 public static boolean blade(Player p){return p.getMainHandItem().is(ItemTags.SWORDS)||p.getMainHandItem().getItem() instanceof net.minecraft.world.item.SwordItem;}
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostshadow").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");
   clear(p);p.removeTag("fw_shadow1");p.removeTag("fw_shadow2");if(r>0){Pierce.reset(p);p.addTag("fw_shadow"+r);}
   Cloak.msg(p,"Удар из тени · "+(r==0?"снят":"слот атаки · "+r));return 1;
  })));
 }
 static void clear(ServerPlayer p){if(states.remove(p)!=null)PacketDistributor.sendToPlayer(p,new Fx(p.getId(),0,0));}
 @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)states.remove(p);}
 @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
 public static boolean enemy(LivingEntity x){
  return x instanceof Enemy||x instanceof Player||x instanceof Mob&&switch(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()).getNamespace()){
   case "fwnocturne","frostlynxlab","frosttheatre","rimewild"->true;default->false;};
 }
 static boolean hidden(ServerPlayer p,LivingEntity x){
  if(!p.isShiftKeyDown())return false;
  if(Smoke.blocked(p,x)||!x.hasLineOfSight(p))return true;
  if(x instanceof Mob m&&(m.getTarget()==p||Awareness.watches.containsKey(m)&&Awareness.watches.get(m).p==p))return false;
  return x.getLookAngle().dot(p.getEyePosition().subtract(x.getEyePosition()).normalize())<0;
 }
 static boolean ready(Prep prep,long now){return prep.until>0?now<prep.until:now-prep.since>=40;}
 @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  if(rank(p)==0||!p.isAlive()||p.isSpectator()){if(states.containsKey(p))clear(p);return;}
  long now=p.level().getGameTime();
  State s=states.computeIfAbsent(p,k->new State());
  if(s.impactTime!=now)s.impact=null;
  if(s.rank!=0&&(now>s.deadline||!blade(p)||s.slot!=p.getInventory().selected||s.weapon!=p.getMainHandItem())){s.rank=0;s.eligible.clear();s.victim=null;}
  if(!blade(p)||p.getPersistentData().getLong("fwShadowUntil")>now||Smoke.energy(p,now)<14){
   s.hiding.clear();show(p,s,false);return;
  }
  if(now%2!=0)return;
  boolean any=Cloak.active.containsKey(p);
  if(p.isShiftKeyDown()||!s.hiding.isEmpty()){
   Set<UUID> nearby=new HashSet<>();
   for(var x:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(12),x->x!=p&&x.isAlive()&&!x.isSpectator()&&Stealth.target(p,x)&&p.distanceToSqr(x)<=144)){
    UUID id=x.getUUID();nearby.add(id);Prep prep=s.hiding.get(id);
    if(prep!=null&&prep.until>0&&now>=prep.until){s.hiding.remove(id);prep=null;}
    if(prep==null||prep.until==0){
     if(hidden(p,x)){if(prep==null){prep=new Prep(now);s.hiding.put(id,prep);}}
     else if(prep!=null){if(ready(prep,now))prep.until=now+60;else{s.hiding.remove(id);prep=null;}}
    }
    if(prep!=null&&ready(prep,now))any=true;
   }
   s.hiding.keySet().retainAll(nearby);
  }
  show(p,s,any);
 }
 static void show(ServerPlayer p,State s,boolean yes){
  if(s.ready==yes)return;s.ready=yes;
  PacketDistributor.sendToPlayer(p,new Fx(p.getId(),yes?1:0,0));
 }
 // Off-hand swings end concealment, but can't consume a main-hand attack.
 public static void swing(ServerPlayer p,int delay,boolean offhand){
  Recover.interrupt(p);
  if(offhand){Cloak.stop(p);if(states.containsKey(p))clear(p);return;}
  start(p,delay);
 }
 public static void start(ServerPlayer p,int delay){
  long t=p.level().getGameTime();int r=rank(p);
  boolean cloak=Cloak.active.containsKey(p);
  ForgeMelee.prime(p,delay,false);
  Cloak.stop(p);
  if(r==0||!p.isAlive()||p.isSpectator())return;
  State s=states.computeIfAbsent(p,k->new State());
  if(s.started==t)return;
  s.started=t;s.rank=0;s.victim=null;s.eligible.clear();
  s.hiding.forEach((id,prep)->{if(ready(prep,t))s.eligible.add(id);});
  s.hiding.clear();show(p,s,false);
  var d=p.getPersistentData();int energy=Smoke.energy(p,t);
  if(!blade(p)||energy<14||d.getLong("fwShadowUntil")>t||(!cloak&&s.eligible.isEmpty()))return;
  Melee.state(p).clockChanged=true;d.putLong("fwShadowUntil",t+160);d.putInt("fwSmokeEnergy",energy-14);d.putLong("fwSmokeAt",t);
  s.any=cloak;s.weapon=p.getMainHandItem();s.rank=r;s.slot=p.getInventory().selected;s.deadline=t+Math.clamp(delay,1,12)+3;
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Fx(p.getId(),2,Math.clamp(delay,1,12)));
  p.level().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.42f,.69f);
 }
 public static void cancel(ServerPlayer p){State s=states.get(p);if(s!=null){s.rank=0;s.victim=null;}}
 @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(AttackEntityEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p)||rank(p)==0)return;
  State s=states.get(p);if(s==null||s.rank==0||s.deadline<p.level().getGameTime()){start(p,1);s=states.get(p);}
  if(s!=null&&s.rank>0&&s.victim==null&&e.getTarget() instanceof LivingEntity x)s.victim=x;
 }
 @SubscribeEvent public static void hit(LivingIncomingDamageEvent e){
  if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||!e.getSource().is(DamageTypes.PLAYER_ATTACK)||e.getAmount()<=0)return;
  State s=states.get(p);if(s==null||s.rank==0||s.deadline<p.level().getGameTime()||s.victim!=null&&s.victim!=e.getEntity())return;
  int r=s.rank;s.rank=0;s.victim=null;
  var x=e.getEntity();
  if(!blade(p)||s.weapon!=p.getMainHandItem()||s.slot!=p.getInventory().selected||(!s.any&&!s.eligible.contains(x.getUUID()))||!Stealth.target(p,x)||Loadout.get(p,3)!=81||!p.hasLineOfSight(x))return;
  e.setAmount(e.getAmount()*(r==1?1.15f:1.25f));
  s.impact=x;s.impactRank=r;s.impactTime=p.level().getGameTime();
 }
 @SubscribeEvent public static void confirm(LivingDamageEvent.Post e){
  if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||!e.getSource().is(DamageTypes.PLAYER_ATTACK))return;
  State s=states.get(p);var x=e.getEntity();
  if(s==null||s.impact!=x||s.impactTime!=p.level().getGameTime())return;
  s.impact=null;if(e.getNewDamage()<=0)return;
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(x,new Fx(x.getId(),3,s.impactRank));
  x.level().playSound(null,x.blockPosition(),SoundEvents.AMETHYST_BLOCK_BREAK,SoundSource.PLAYERS,.52f,.72f);
 }
}
