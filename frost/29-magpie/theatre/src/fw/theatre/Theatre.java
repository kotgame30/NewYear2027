package fw.theatre;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.ItemTags;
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
 static final BlockPos SITE=new BlockPos(1627,66,-1627);
 static final Vec3 ORIGIN=Vec3.atBottomCenterOf(SITE);
 static ServerLevel world;
 static Fight fight;
 static boolean waitEmpty;
 static final boolean TRACE=Boolean.getBoolean("theatre.trace");
 static final Set<UUID> members=new HashSet<>();
 static final Map<UUID,Vec3> previous=new HashMap<>();
 public Theatre(IEventBus mod){
  Performer.register(mod);
  mod.addListener(StageCues::register);
  var bus=NeoForge.EVENT_BUS;
  bus.addListener(this::start);bus.addListener(this::end);bus.addListener(this::tick);
  bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e)->{
   if(world!=null&&e.getEntity() instanceof ServerPlayer p)Trophies.of(world).grant(p);
  });
  bus.addListener(this::sword);bus.addListener(this::commands);
  bus.addListener(this::dig);bus.addListener(this::place);bus.addListener(this::blast);
 }
 private boolean protectedAt(BlockPos p){
  int x=p.getX()-SITE.getX(), y=p.getY()-SITE.getY(), z=p.getZ()-SITE.getZ();
  return Math.abs(x)<=13&&y>=-2&&y<=14&&z>=-11&&z<=17;
 }
 private void dig(BlockEvent.BreakEvent e){if(e.getLevel()==world&&protectedAt(e.getPos()))e.setCanceled(true);}
 private void place(BlockEvent.EntityPlaceEvent e){if(e.getLevel()==world&&protectedAt(e.getPos()))e.setCanceled(true);}
 private void blast(ExplosionEvent.Detonate e){if(e.getLevel()==world)e.getAffectedBlocks().removeIf(this::protectedAt);}
 private void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("theatre").requires(c->world!=null&&c.isPlayer())
   .executes(c->{
     var p=c.getSource().getPlayerOrException();
     if(!groundwork.Integrated.freezes(p.serverLevel()))Trophies.of(world).grant(p);
     p.sendSystemMessage(Component.literal("The Magpie Theatre: 1627, 66, -1627. Entrance from the south."));
     return 1;
   }));
 }
 private void start(ServerStartedEvent e){
  var s=e.getServer();
  if(!fw.stitch.Stitch.campaign(s))return;
  var w=s.overworld();
  if(!w.getSharedSpawnPos().closerThan(new BlockPos(1680,66,-1571),4.0))
   throw new IllegalStateException("The Magpie Theatre requires the FROST WAR campaign map");
  if(w.getBlockState(SITE.below()).is(net.minecraft.world.level.block.Blocks.STRIPPED_BAMBOO_BLOCK))TheatreHall.verify(w,SITE);
  else TheatreHall.build(w,SITE);
  world=w;waitEmpty=false;
  LOG.info("THEATRE CAMPAIGN READY origin={}",SITE.toShortString());
 }
 private void end(ServerStoppedEvent e){reset("stop");StageCues.clear();world=null;waitEmpty=false;previous.clear();players.clear();}
 static void reset(String why){
  if(fight!=null){fight.clear();fight=null;LOG.info("THEATRE CLEAR {}",why);}
  members.clear();
 }
 static boolean inHall(ServerPlayer p){
  Vec3 v=p.position();
  return world!=null&&p.level()==world&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&!groundwork.Integrated.freezes(world)
   &&Math.abs(v.x-ORIGIN.x)<=11.25&&Math.abs(v.z-ORIGIN.z)<=9.25&&v.y-ORIGIN.y>=-.2&&v.y-ORIGIN.y<3;
 }
 static boolean accepts(Performer actor,ServerPlayer p){
  return fight!=null&&actor==fight.bird&&inHall(p)&&fight.low()&&p.canInteractWithEntity(actor,0)&&p.hasLineOfSight(actor);
 }
 private void sword(AttackEntityEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getTarget() instanceof Performer target)||fight==null)return;
  if(fight.ending()){e.setCanceled(true);return;}
  if(accepts(target,p))return;
  if(target==fight.bird&&inHall(p)&&p.canInteractWithEntity(target,0)){
   if(fight.ai.time()%5==0) sound(target.position(),SoundEvents.SHIELD_BLOCK,1.22f);
   if(TRACE&&fight.ai.time()%10==0) LOG.info("ENCORE GUARD tick={} actor={} clip={}",fight.ai.time(),p.getId(),target.clip());
  }
  e.setCanceled(true);
  if(!inHall(p)||!p.canInteractWithEntity(target,0)||!p.hasLineOfSight(target))return;
  if(!p.getMainHandItem().is(ItemTags.SWORDS)&&!net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString().equals("stitch:scissors")){p.displayClientMessage(Component.literal("§eВозьми меч или Последний стежок"),true);return;}
  for(int i=0;i<2;i++){
   if(fight.doll[i]!=target&&fight.knot[i]!=target)continue;
   if(!fight.ai.cut(i)){p.displayClientMessage(Component.literal("§7Жди золотого узла над куклой"),true);return;}
   fight.severed(i,p);
   Vec3 impact=Rig.knot(fight.doll[i]);
   if(fight.knot[i]!=null){fight.knot[i].discard();fight.knot[i]=null;}
   sound(impact,SoundEvents.CHAIN_BREAK,1.3f);
   world.sendParticles(ParticleTypes.ELECTRIC_SPARK,impact.x,impact.y,impact.z,14,.15,.2,.15,.05);
   LOG.info("THEATRE CUT doll={} actor={} tick={} via={} both={}",i,p.getId(),fight.ai.time()+1,target.part(),fight.ai.exposed());
   return;
  }
 }
 static void sound(Vec3 p,SoundEvent s,float tone){
  world.playSound(null,p.x,p.y,p.z,s,SoundSource.HOSTILE,.82f,tone);
 }
 private final List<ServerPlayer> players=new ArrayList<>(4);
 private void tick(ServerTickEvent.Post e){
  if(world==null||groundwork.Integrated.freezes(world))return;
  players.clear();
  if(world.getGameTime()%60==0){
   var book=Trophies.of(world);
   for(var p:world.players())if(book.waiting(p)&&p.getInventory().getFreeSlot()>=0)book.grant(p);
  }
  for(var p:world.players())if(inHall(p))players.add(p);
  if(players.isEmpty()){
   reset("empty");waitEmpty=false;previous.clear();StageCues.refresh(true);return;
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
