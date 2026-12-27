package fw.theatre;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.GameRules;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("frosttheatre")
public final class Theatre {
 static final org.slf4j.Logger LOG=LogUtils.getLogger();
 static final BlockPos SITE=SnowPlay.at(103,-31,64);
 static final Vec3 ORIGIN=Vec3.atBottomCenterOf(SITE);
 static ServerLevel world;
 static Fight fight;
 static boolean waitEmpty;
 static final boolean TRACE=Boolean.getBoolean("theatre.trace");
 static final Set<UUID> members=new HashSet<>();
 static final Map<UUID,Vec3> previous=new HashMap<>();
 private boolean newCampaign;
 public Theatre(IEventBus mod){
  SnowDecor.register(mod);
  Foley.register(mod);
  Performer.register(mod);
  Ragling.register(mod);
  Threader.register(mod);
  StageMob.register(mod);
  AttackFx.register(mod);
  mod.addListener(StageCues::register);
  var bus=NeoForge.EVENT_BUS;
  bus.addListener(this::start);
  bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,this::flushCampaign);
  bus.addListener(this::end);bus.addListener(this::tick);
  bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e)->{
   if(world!=null&&e.getEntity() instanceof ServerPlayer p){
    Trophies.of(world).grant(p);
   }
  });
  bus.addListener(this::attack);bus.addListener(this::commands);
  bus.addListener(SnowPlay::click);bus.addListener(SnowWild::check);
  bus.addListener(this::dig);bus.addListener(this::place);bus.addListener(this::blast);
  HouseRules.register(bus);
 }
 private boolean protectedAt(BlockPos p){
  return SnowPlay.inside(p);
 }
 private void dig(BlockEvent.BreakEvent e){if(e.getLevel()==world&&protectedAt(e.getPos()))e.setCanceled(true);}
 private void place(BlockEvent.EntityPlaceEvent e){if(e.getLevel()==world&&protectedAt(e.getPos()))e.setCanceled(true);}
 private void blast(ExplosionEvent.Detonate e){if(e.getLevel()==world)e.getAffectedBlocks().removeIf(this::protectedAt);}
 private void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("theatre").requires(c->world!=null&&c.isPlayer())
   .executes(c->{
     var p=c.getSource().getPlayerOrException();
     if(!groundwork.Integrated.freezes(p.serverLevel()))Trophies.of(world).grant(p);
     SnowPlay.guide(p);
     return 1;
   }));
 }
 private void start(ServerStartedEvent e){
  var s=e.getServer();
  if(!fw.stitch.Stitch.campaign(s))return;
  var w=s.overworld();
  if(!w.getSharedSpawnPos().closerThan(new BlockPos(1680,66,-1571),4.0))
   throw new IllegalStateException("The Magpie Theatre requires the FROST WAR campaign map");
  if(!Boolean.getBoolean("frost.snowTheatre") || !s.usesAuthentication() || !s.enforceSecureProfile())
   throw new IllegalStateException("Snow Theatre requires its dedicated launch mode with online-mode=true and enforce-secure-profile=true");
  world=w;waitEmpty=false;
  newCampaign=SnowPlay.open(w);SnowWild.prepare();
  LOG.info("THEATRE CAMPAIGN READY origin={}",SITE.toShortString());
 }
 // One checkpoint after *all* campaign builders and the theatre preflight.
 // Avoid racing a stop issued on first login with thousands of dirty chunks.
 private void flushCampaign(ServerStartedEvent e){
  if(!newCampaign||world!=e.getServer().overworld())return;
  newCampaign=false;
  e.getServer().saveEverything(true,true,false);
  LOG.info("FIRST CAMPAIGN SAVE finished");
 }
 private void end(ServerStoppedEvent e){newCampaign=false;reset("stop");SnowPlay.shutdown();StageCues.clear();world=null;waitEmpty=false;previous.clear();players.clear();}
 static void reset(String why){
  if(fight!=null){fight.clear();fight=null;LOG.info("THEATRE CLEAR {}",why);}
  members.clear();
 }
 static boolean inHall(ServerPlayer p){
  return world!=null&&SnowPlay.allowed()&&p.level()==world&&p.isAlive()
   &&!p.isSpectator()&&!p.isCreative()&&!groundwork.Integrated.freezes(world)&&inBossBounds(p);
 }
 static boolean inBossBounds(ServerPlayer p){
  Vec3 v=p.position();
  return Amphitheatre.inside(v.x-ORIGIN.x,v.y-ORIGIN.y,v.z-ORIGIN.z);
 }
 static boolean accepts(Performer actor,ServerPlayer p){
  return fight!=null&&actor==fight.bird&&inHall(p)&&fight.low()&&p.canInteractWithEntity(actor,0)&&p.hasLineOfSight(actor);
 }
 static ServerPlayer projectileOwner(DamageSource source){
  if(source.getEntity() instanceof ServerPlayer p &&
    source.getDirectEntity() instanceof Projectile shot && shot.getOwner()==p)return p;
  return null;
 }
 static ServerPlayer attacker(Performer actor,DamageSource source){
  if(fight==null||fight.ending()||actor!=fight.bird)return null;
  if(source.getDirectEntity() instanceof ServerPlayer p && accepts(actor,p))return p;
  var p=projectileOwner(source);
  return p!=null && inHall(p) && fight.low() &&
    p.hasLineOfSight(actor) ? p : null;
 }
 private void attack(AttackEntityEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getTarget() instanceof Performer target)||fight==null)return;
  if(target.roomElite())return;
  if(fight.ending()){e.setCanceled(true);return;}
  if(accepts(target,p))return;
  if(target==fight.bird&&inHall(p)&&p.canInteractWithEntity(target,0)){
   if(fight.ai.time()%5==0) sound(target.position(),SoundEvents.SHIELD_BLOCK,1.22f);
   if(TRACE&&fight.ai.time()%10==0) LOG.info("ENCORE GUARD tick={} actor={} clip={}",fight.ai.time(),p.getId(),target.clip());
  }
  e.setCanceled(true);
  if(!inHall(p)||!p.canInteractWithEntity(target,0)||!p.hasLineOfSight(target))return;
  cut(target,p);
 }
 // Any player attack can cut an exposed knot. Range/line for melee are checked by attack().
 // Projectile impact was resolved by vanilla; the shooter still has to be inside the arena.
 static boolean cut(Performer target,ServerPlayer p){
  if(fight==null||fight.ending()||fight.returning()||!inHall(p)||!p.hasLineOfSight(target))return false;
  for(int i=0;i<2;i++){
   if(fight.doll[i]!=target&&fight.knot[i]!=target)continue;
   if(!fight.ai.cut(i))return false;
   fight.severed(i,p);
   Vec3 impact=Rig.knot(fight.doll[i]);
   if(fight.knot[i]!=null){fight.knot[i].discard();fight.knot[i]=null;}
   Foley.STRAND.at(world,BlockPos.containing(impact),.94f,i==0?1.12f:.91f);
   world.sendParticles(ParticleTypes.ELECTRIC_SPARK,impact.x,impact.y,impact.z,14,.15,.2,.15,.05);
   LOG.info("THEATRE CUT doll={} actor={} tick={} via={} both={}",i,p.getId(),fight.ai.time()+1,target.part(),fight.ai.exposed());
   return true;
  }
  return false;
 }
 static void sound(Vec3 p,SoundEvent s,float tone){
  world.playSound(null,p.x,p.y,p.z,s,SoundSource.HOSTILE,.82f,tone);
 }
 private final Amphitheatre.Departure grace=new Amphitheatre.Departure();
 private final List<ServerPlayer> players=new ArrayList<>(4);
 private void tick(ServerTickEvent.Post e){
  if(world==null||groundwork.Integrated.freezes(world))return;
  SnowPlay.tick(world);
  players.clear();
  if(world.getGameTime()%60==0){
   var book=Trophies.of(world);
   for(var p:world.players())if(book.waiting(p)&&p.getInventory().getFreeSlot()>=0)book.grant(p);
  }
  if(SnowPlay.done("victory")&&(fight==null||!fight.ending())){
   if(fight!=null)reset("victory-saved");
   previous.clear();
   StageCues.refresh(false);
   return;
  }
  for(var p:world.players())if(inHall(p))players.add(p);
  boolean gone=grace.emptyForLongEnough(!players.isEmpty());
  if(players.isEmpty()){
   if(fight!=null&&fight.ending()){
    if(fight.finalBow(players)){reset("victory");waitEmpty=true;}
   }else if(gone){reset("empty");waitEmpty=false;}
   else if(fight!=null)fight.emptySeats();
   previous.clear();members.clear();
   StageCues.refresh(fight==null&&!waitEmpty);return;
  }
  if(waitEmpty)return;
  if(fight!=null&&fight.ending()){
   if(fight.finalBow(players)){reset("victory");waitEmpty=true;}
   return;
  }
  if(fight!=null&&(!fight.bird.isAlive()||fight.doll[0].isRemoved()||fight.doll[1].isRemoved())){
   reset("missing");waitEmpty=true;return;
  }
  if(fight==null){previous.clear();fight=new Fight();}
  fight.step(players);
  StageCues.refresh(false);
 }
}
