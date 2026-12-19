package fw.lynx;

import java.util.*;
import java.nio.file.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("frostlynx")
public final class Watch {
 static BlockPos base;
 static Record journal;
 static boolean debug=Boolean.getBoolean("frostlynx.trace");
 static final org.slf4j.Logger LOG=LogUtils.getLogger();
 static final String TITLE="Рысь-фонарщица";
 public Watch(IEventBus mod){
  Lynx.register(mod);Stash.register(mod);
  var events=NeoForge.EVENT_BUS;
  events.addListener(this::start);events.addListener(this::end);events.addListener(this::tick);
  events.addListener(this::breakBlock);events.addListener(this::place);events.addListener(this::blast);
 }
 static class Record extends SavedData{
  BlockPos origin; boolean cleared, testedV2; UUID owed;
  // 'won' permanently accounts for the prize. Only a previous win is
  // eligible for a single, reward-free rematch. Never reopen a pending payout.
  boolean finished(){return cleared && (testedV2 || owed!=null);}
  boolean rematch(){return cleared && !finished();}
  static Record open(CompoundTag n,HolderLookup.Provider p){
   Record r=new Record();r.origin=BlockPos.of(n.getLong("nw"));r.cleared=n.getBoolean("won");r.testedV2=n.getBoolean("testedV2");
   if(n.hasUUID("owed"))r.owed=n.getUUID("owed");
   return r;
  }
  public CompoundTag save(CompoundTag n,HolderLookup.Provider p){
   if(origin!=null)n.putLong("nw",origin.asLong());n.putBoolean("won",cleared);n.putBoolean("testedV2",testedV2);
   if(owed!=null)n.putUUID("owed",owed);return n;
  }
 }
 static final Set<String> NATURAL=Set.of("minecraft:dirt","minecraft:grass_block","minecraft:snow","minecraft:short_grass","minecraft:fern","minecraft:large_fern","minecraft:birch_log","minecraft:birch_leaves","minecraft:mossy_cobblestone","windswept:chestnut_log","windswept:chestnut_leaves");
 static Vec3 point(double x,double z){return new Vec3(base.getX()+x,base.getY(),base.getZ()+z);}
 static boolean inHall(Vec3 p){
  if(base==null)return false;
  double x=p.x-base.getX(),z=p.z-base.getZ(),y=p.y-base.getY();
  return x>.01&&x<16.99&&z>.01&&z<14.99&&y>=-.25&&y<3.6;
 }
 static boolean overlaps(BlockPos p){
  if(base==null)return false;
  int x=p.getX()-base.getX(),z=p.getZ()-base.getZ();
  return x>=Tower.X_MIN&&x<=Tower.X_MAX&&z>=Tower.Z_MIN&&z<=Tower.Z_MAX;
 }
 public static boolean reserved(BlockPos p){
  return overlaps(p)||(Math.abs(p.getX()-1680)<=13 && Math.abs(p.getZ()+1576)<=13);
 }
 static boolean protect(BlockPos p){
  return overlaps(p)&&p.getY()>=base.getY()-5&&p.getY()<=base.getY()+13;
 }
 private void breakBlock(BlockEvent.BreakEvent e){
  if(e.getLevel() instanceof ServerLevel l && l.dimension()==Level.OVERWORLD&&protect(e.getPos()))e.setCanceled(true);
 }
 private void place(BlockEvent.EntityPlaceEvent e){
  if(e.getLevel() instanceof ServerLevel l && l.dimension()==Level.OVERWORLD&&protect(e.getPos()))e.setCanceled(true);
 }
 private void blast(ExplosionEvent.Detonate e){
  if(e.getLevel().dimension()==Level.OVERWORLD&&base!=null)e.getAffectedBlocks().removeIf(Watch::protect);
 }
 private void start(ServerStartedEvent e){
  base=null;journal=null;
  var server=e.getServer();
  if(!server.isDedicatedServer())return;
  ServerLevel l=server.overworld();
  Path file=server.getServerDirectory().resolve("blue-watch.properties");
  var data=l.getDataStorage().get(new SavedData.Factory<>(Record::new,Record::open,null),"frostlynx_watch");
  boolean existing=data!=null && data.origin!=null;
  Properties p=new Properties();
  if(Files.isRegularFile(file)){
   try(var f=Files.newInputStream(file)){p.load(f);}catch(Exception bad){throw new IllegalStateException("Cannot read Blue Watch settings",bad);}
  }
  boolean enabled="true".equalsIgnoreCase(p.getProperty("enabled","false"));
  if(!enabled&&!existing){LOG.info("BLUE WATCH inactive: no arena requested");return;}
  BlockPos o=enabled?new BlockPos(Integer.parseInt(p.getProperty("x")),Integer.parseInt(p.getProperty("y")),Integer.parseInt(p.getProperty("z"))):data.origin;
  if(existing&&!o.equals(data.origin))throw new IllegalStateException("Arena already anchored elsewhere; use a separate clean map");
  if(data==null){
   data=new Record();
   l.getDataStorage().set("frostlynx_watch",data);
  }
  if(data.origin==null){
   if(!l.getSharedSpawnPos().closerThan(new BlockPos(1680,66,-1571),4.0))throw new IllegalStateException("Unexpected spawn");
   for(int a=-3;a<=21;a++)for(int b=-3;b<=22;b++){
    BlockPos floor=o.offset(a,0,b);
    if(reserved(floor)||!l.getWorldBorder().isWithinBounds(floor))throw new IllegalStateException("Reserved");
    for(int u=-5;u<=13;u++){
     BlockPos at=floor.above(u);var state=l.getBlockState(at);
     if(!state.isAir()&&(!NATURAL.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())||l.getBlockEntity(at)!=null))
      throw new IllegalStateException("Plot occupied at "+at.toShortString()+" by "+state);
    }
   }
   Tower.build(l,o);data.origin=o;data.setDirty();
   LOG.info("BLUE WATCH assembled once at {}",o.toShortString());
  }else LOG.info("BLUE WATCH restored at {} cleared={}",o.toShortString(),data.cleared);
  base=o;journal=data;
  LOG.info("BLUE WATCH fight={} prizeAlreadyCounted={} pending={}",data.finished()?"finished":data.rematch()?"rematch":"first",data.cleared,data.owed!=null);
  for(double[] c:new double[][]{{8,7.25,-1},{12,7.75,1}})for(int i=0;i<=100;i++){
   Vec3 v=Lynx.vaultOffset(i*.025);Vec3 pos=point(c[0],c[1]+c[2]*v.z).add(0,v.y,0);
   if(!l.noCollision(new AABB(pos.x-.47,pos.y+.005,pos.z-.47,pos.x+.47,pos.y+2.76,pos.z+.47)))
    throw new IllegalStateException("Blocked flight at "+pos);
  }
  LOG.info("BLUE WATCH READY flights=202");
 }
 private void end(ServerStoppedEvent e){base=null;journal=null;}
 static void win(UUID winner){
  if(journal==null||journal.finished())return;
  journal.testedV2=true;
  if(journal.cleared){
   journal.setDirty();
   LOG.info("BLUE WATCH rematch complete, no second prize");
   return;
  }
  journal.cleared=true;journal.owed=winner;journal.setDirty();
  LOG.info("BLUE WATCH cleared, one prize reserved");
 }
 private void tick(ServerTickEvent.Post event){
  if(base==null)return;
  ServerLevel l=event.getServer().overworld();
  if(groundwork.Integrated.freezes(l))return;
  if(journal.owed!=null){
   ServerPlayer player=event.getServer().getPlayerList().getPlayer(journal.owed);
   if(player!=null&&(player.level()!=l||!player.isAlive()||player.isSpectator()||player.isCreative()
      ||!groundwork.Integrated.questAvailable(player)))return;
   if(player!=null&&player.getInventory().getFreeSlot()>=0){
    var bag=Stash.reward();
    if(player.getInventory().add(bag)){
     journal.owed=null;journal.setDirty();
     player.displayClientMessage(Component.literal("§bРысья заначка §f· ПКМ по снегу вне башни. Внутри три места."),false);
     LOG.info("BLUE WATCH reward delivered once");
    }
   }else if(player!=null&&l.getGameTime()%100==0)player.displayClientMessage(Component.literal("Освободи одно место для заначки"),true);
  }
  Tower.tickBeacon(l,base);
  if(l.getGameTime()%20!=0||journal.finished()||l.players().stream().noneMatch(p->p.distanceToSqr(point(10,7.5))<96*96))return;
  if(!l.hasChunkAt(base)||!l.hasChunkAt(base.offset(16,0,14)))return;
  if(l.getEntitiesOfClass(Lynx.class,new AABB(Vec3.atLowerCornerOf(base),Vec3.atLowerCornerOf(base.offset(17,5,15))).inflate(2)).isEmpty()){
   var beast=new Lynx(Lynx.TYPE.get(),l);
   beast.moveTo(base.getX()+10,base.getY(),base.getZ()+7.5,0,0);
   if(l.addFreshEntity(beast))LOG.info("BLUE WATCH sentinel ready");
  }
 }
}
