package fw.entracte;

import com.mojang.logging.LogUtils;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

@Mod("entracte")
public final class EntrActe {
 static final Logger LOG=LogUtils.getLogger();
 public static final BlockPos SITE=new BlockPos(1816,220,-1576);
 private static ServerLevel scene;
 static boolean active(ServerLevel level){
  if(scene==null||scene.getServer()!=level.getServer()||groundwork.Integrated.freezes(level))return false;
  return level==scene || level.dimension()==Level.NETHER || level.dimension()==Level.END;
 }
 public EntrActe(IEventBus mod){
  Tent.register(mod);
  IEventBus events=NeoForge.EVENT_BUS;
  events.addListener(this::start);events.addListener(this::stop);
  events.addListener(this::commands);events.addListener(this::welcome);
  events.addListener(this::fabricClick);events.addListener(this::respawn);
 }
 private void start(ServerStartedEvent e){
  var server=e.getServer();
  if(!fw.stitch.Stitch.campaign(server))return;
  scene=server.overworld();
  LOG.info("ENTRACTE CAMPAIGN READY");
 }

 private void stop(ServerStoppedEvent e){scene=null;}
 /** Called only by the theatre's verified victory or migration path, on the server thread. */
 public static boolean reward(ServerPlayer p){
  if(scene==null||p.getServer()!=scene.getServer()||!scene.getServer().isSameThread())return false;
  var ledger=CaseLedger.of(scene);
  boolean fresh=ledger.reward(p);
  if(fresh){
   p.sendSystemMessage(Component.literal(ledger.waiting(p.getUUID())
    ?"§6Антракт  §fНаграда за Сороку ждёт тебя. Освободи слот и введи §e/tent§f."
    :"§6Антракт  §fПалатка за победу! §eПКМ §fпо центру ровной поляны 3×3. §eShift + ПКМ §fснаружи — собрать."));
   LOG.info("ENTRACTE REWARD actor={} pending={}",p.getId(),ledger.waiting(p.getUUID()));
  }
  return fresh;
 }
 private void welcome(PlayerEvent.PlayerLoggedInEvent e){
  if(e.getEntity() instanceof ServerPlayer p&&active(p.serverLevel())){
   var ledger=CaseLedger.of(scene);
   if(ledger.waiting(p.getUUID())){
    ledger.remind(p);
    if(!ledger.waiting(p.getUUID()))p.sendSystemMessage(Component.literal("§6Антракт  §fЧехол в инвентаре. §eПКМ §fпо ровной земле 3×3."));
   }
  }
 }
 private void respawn(PlayerEvent.PlayerRespawnEvent e){
  if(e.getEntity() instanceof ServerPlayer p&&active(p.serverLevel()))CaseLedger.of(scene).remind(p);
 }
 private void fabricClick(PlayerInteractEvent.RightClickBlock e){
  // Vanilla sneak-use can bypass block handling with a nonempty hand.
  if(e.getEntity().isShiftKeyDown() && e.getUseBlock()!=TriState.FALSE &&
     e.getLevel().getBlockState(e.getPos()).getBlock() instanceof TentBlock){
   e.setUseBlock(TriState.TRUE);
   e.setUseItem(TriState.FALSE);
  }
 }
 private void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("tent").requires(c->c.isPlayer()&&scene!=null)
   .executes(c->claim(c.getSource().getPlayerOrException())));
 }
 private int claim(ServerPlayer p){
  if(!active(p.serverLevel())||!p.isAlive()||p.isSpectator())return 0;
  var ledger=CaseLedger.of(scene);
  if(ledger.waiting(p.getUUID()))ledger.remind(p);
  else if(ledger.pitched(p.getUUID())){
    // Reuse the read-only, dimension-aware deployed tent status from the prototype.
    return locate(p,ledger);
  }
  return 1;
 }
 private int locate(ServerPlayer p, CaseLedger ledger){
  p.sendSystemMessage(Component.literal("Палатка: "+ledger.location(p.getUUID())+". Чтобы сложить, нажми Shift + ПКМ снаружи."));
  return 1;
 }
}
