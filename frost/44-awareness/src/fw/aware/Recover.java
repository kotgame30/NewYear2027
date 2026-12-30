package fw.aware;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Recover {
 static final String CD="fwRecoverUntil";
 static class Fight {
  long last;
  final Set<UUID> foes=new HashSet<>();
 }
 static final Map<ServerPlayer,Fight> fights=new WeakHashMap<>();
 static int rank(ServerPlayer p){return Stealth.effect(p,89);}
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostrecover").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");
   p.removeTag("fw_recover1");p.removeTag("fw_recover2");fights.remove(p);
   if(r>0)p.addTag("fw_recover"+r);
   Cloak.msg(p,"Второе дыхание · "+r);return 1;
  })));
 }
 static void contact(ServerPlayer p,Entity other,boolean incoming){
  if(rank(p)==0||p.isSpectator()||p==other||p.isAlliedTo(other)||other.isAlliedTo(p))return;
  if(other instanceof OwnableEntity pet&&pet.getOwner()==p)return;
  if(other instanceof ServerPlayer q){if(!p.canHarmPlayer(q))return;}
  else if(!(other instanceof Mob m)||(!incoming&&!Stealth.target(p,m)))return;
  var f=fights.computeIfAbsent(p,k->new Fight());
  f.last=p.level().getGameTime();
  if(other instanceof Mob)f.foes.add(other.getUUID());
 }
 @SubscribeEvent public static void damage(LivingDamageEvent.Post e){
  var src=e.getSource().getEntity();var target=e.getEntity();
  if(e.getNewDamage()<=0||target.level().isClientSide)return;
  if(src instanceof ServerPlayer p)contact(p,target,false);
  if(target instanceof ServerPlayer p){
   if(src instanceof LivingEntity)contact(p,src,true);
   else if(src==null&&fights.containsKey(p))fights.get(p).last=p.level().getGameTime();
  }
 }
 static void interrupt(ServerPlayer p){
  var f=fights.get(p);if(f!=null)f.last=p.level().getGameTime();
 }
 @SubscribeEvent public static void projectile(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
  if(e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile a&&a.getOwner() instanceof ServerPlayer p&&!e.loadedFromDisk())interrupt(p);
 }
 @SubscribeEvent public static void attack(AttackEntityEvent e){
  if(e.getEntity() instanceof ServerPlayer p&&fights.containsKey(p))contact(p,e.getTarget(),false);
 }
 @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  var f=fights.get(p);if(f==null)return;
  int r=rank(p);
  if(!p.isAlive()||p.isRemoved()||p.isSpectator()||r==0){fights.remove(p);return;}
  long now=p.level().getGameTime();
  if(now-f.last<200&&now%5!=0)return;
  for(var it=f.foes.iterator();it.hasNext();){
   if(!(p.serverLevel().getEntity(it.next()) instanceof Mob m)||!m.isAlive()){it.remove();continue;}
   if(m.getTarget()==p&&!m.isAlliedTo(p)&&Awareness.visible(m,p)){f.last=now;return;}
  }
  if(now-f.last<200)return;
  fights.remove(p);
  var d=p.getPersistentData();
  if(now<d.getLong(CD))return;
  int before=Smoke.energy(p,now),gain=Math.min(100-before,r==2?10:6);
  if(gain<=0)return;
  // Retain fractional progress towards the next natural regeneration tick.
  d.putLong("fwSmokeAt",now-Math.floorMod(now-d.getLong("fwSmokeAt"),10));
  d.putInt("fwSmokeEnergy",before+gain);d.putLong(CD,now+1800);
  Cloak.msg(p,"Второе дыхание · +"+gain+" выносливости · "+(before+gain)+"/100");
  p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.28f,.79f);
 }
 @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){fights.remove(e.getEntity());}
 @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){fights.remove(e.getEntity());}
 @SubscribeEvent public static void clone(PlayerEvent.Clone e){
  fights.remove(e.getOriginal());
  e.getEntity().getPersistentData().putLong(CD,e.getOriginal().getPersistentData().getLong(CD));
 }
}
