package fw.lynx;

import java.util.UUID;
import com.mojang.logging.LogUtils;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("frostlynx")
public final class Watch {
 static final BlockPos base=new BlockPos(Arena.X,Arena.Y,Arena.Z);
 static final boolean debug=Boolean.getBoolean("frostlynx.trace");
 static final org.slf4j.Logger LOG=LogUtils.getLogger();
 static final String TITLE="Рысь-фонарщица";
 static Record journal;
 static Lynx active;
 public Watch(IEventBus mod){
  Lynx.register(mod);Stash.register(mod);Court.register();
  var events=NeoForge.EVENT_BUS;
  events.addListener(this::start);events.addListener(this::end);events.addListener(this::tick);
 }
 static final class Record extends SavedData{
  UUID winner;
  boolean paid;
  boolean finished(){return winner!=null;}
  static Record open(CompoundTag n,HolderLookup.Provider p){
   var r=new Record();
   if(n.hasUUID("winner"))r.winner=n.getUUID("winner");
   r.paid=n.getBoolean("paid");
   return r;
  }
  public CompoundTag save(CompoundTag n,HolderLookup.Provider p){
   if(winner!=null)n.putUUID("winner",winner);
   n.putBoolean("paid",paid);return n;
  }
 }
 static Vec3 home(){return Vec3.atBottomCenterOf(base);}
 public static boolean reserved(BlockPos p){
  return Arena.floor(p.getX(),p.getZ())&&p.getY()>=Arena.Y-2&&p.getY()<=Arena.Y+8;
 }
 static boolean eligible(ServerPlayer p){
  return Arena.eligible(p.getTags().contains("trace_admit"),p.isAlive()&&!p.isRemoved(),
    !p.isSpectator()&&!p.isCreative()&&!p.getAbilities().flying&&!p.isFallFlying(),
    p.level().dimension()==Level.OVERWORLD,p.getX(),p.getY(),p.getZ());
 }
 public static void importPrevious(ServerLevel w){
  if(journal==null||!journal.finished())return;
  fw.trials.Returns.legacy(w,fw.trials.Dungeon.LYNX,journal.winner,
    journal.paid?net.minecraft.world.item.ItemStack.EMPTY:Stash.reward());
  journal.paid=true;journal.setDirty();
 }
 public static void restart(){
  if(active!=null){active.discard();active=null;}
  journal.winner=null;journal.paid=false;journal.setDirty();
 }
 static void win(ServerPlayer p,fw.trials.Participation shares){
  if(journal==null||journal.finished()||!eligible(p))return;
  journal.winner=p.getUUID();
  journal.paid=fw.trials.Returns.active(p.serverLevel());
  journal.setDirty();
  if(journal.paid)fw.trials.Returns.victory(fw.trials.Dungeon.LYNX,p,shares,Watch::eligible);
  p.addTag("trace_lynx_won");
  LOG.info("BLUE TRACE E2 victory recorded");
 }
 private void start(ServerStartedEvent e){
  active=null;lastId=lastAge=-1;stalled=0;
  journal=e.getServer().overworld().getDataStorage().computeIfAbsent(
   new SavedData.Factory<>(Record::new,Record::open,null),"frostlynx_trace");
  LOG.info("BLUE TRACE E2 ready. Victory={}, paid={}",journal.finished(),journal.paid);
 }
 private void end(ServerStoppedEvent e){active=null;journal=null;}
 private void tick(ServerTickEvent.Post e){
  if(journal==null)return;
  if(journal.finished()){
   // Defer if full or disconnected. Never drop a prize into a crowd.
   if(journal.paid)return;
   ServerPlayer p=e.getServer().getPlayerList().getPlayer(journal.winner);
   if(p==null||!p.isAlive()||p.isRemoved()||p.isSpectator()||p.isCreative())return;
   if(!p.getTags().contains("trace_lynx_paid")){
    if(p.getInventory().getFreeSlot()<0||!p.getInventory().add(Stash.reward()))return;
    p.addTag("trace_lynx_paid");
    p.inventoryMenu.broadcastChanges();
   }
   journal.paid=true;journal.setDirty();
   LOG.info("BLUE TRACE E2 prize delivered");
   return;
  }
  ServerLevel l=e.getServer().overworld();
  if(active!=null&&!active.isRemoved()){followJump(l);Court.clearLane(l,false);return;}
  if(l.players().stream().noneMatch(Watch::eligible)||!l.hasChunkAt(base))return;
  var lynx=new Lynx(Lynx.TYPE.get(),l);
  lynx.setPos(home());
  if(!l.noCollision(lynx,lynx.getBoundingBox())||!l.addFreshEntity(lynx))return;
  active=lynx;
  Court.clearLane(l,true);
  LOG.info("BLUE TRACE E2 active");
 }
 // A long leap can briefly outrun a server's simulation distance.
 // The ticket expires even on a crash, dimension change or party disconnect.
 private static final TicketType<Integer> LANDING=TicketType.create("frostlynx_landing",Integer::compare,40);
 private int lastId=-1,lastAge=-1,stalled;
 private void followJump(ServerLevel w){
  if(lastId==active.getId()&&lastAge==active.tickCount){
   if(++stalled==4||stalled%25==0){
    if(w.players().stream().noneMatch(Watch::eligible)){active.discard();return;}
    w.getChunkSource().addRegionTicket(LANDING,active.chunkPosition(),2,active.getId());
    if(debug)LOG.info("LYNX resume landing {} age={} clip={} stalled={}",active.chunkPosition(),lastAge,active.clip(),stalled);
   }
  }else{
   if(stalled>=4&&debug)LOG.info("LYNX landing resumed after {} ticks",stalled);
   lastId=active.getId();lastAge=active.tickCount;stalled=0;
  }
 }
}
