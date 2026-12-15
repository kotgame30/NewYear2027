
package groundwork;

import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.*;

final class NpcBuildGuard {
 enum Site { BANYA, CROW, WALRUS }
 private static final Map<ServerLevel,EnumSet<Site>> ACTIVE=new WeakHashMap<>();
 static void enable(ServerLevel level,Site site){
  if(level.dimension().equals(Level.OVERWORLD))
   ACTIVE.computeIfAbsent(level,l->EnumSet.noneOf(Site.class)).add(site);
 }
 NpcBuildGuard(){
  NeoForge.EVENT_BUS.addListener(this::breaking);
  NeoForge.EVENT_BUS.addListener(this::placing);
  NeoForge.EVENT_BUS.addListener(this::use);
  NeoForge.EVENT_BUS.addListener(this::explosion);
  NeoForge.EVENT_BUS.addListener(this::piston);
 }
 private static boolean box(BlockPos p,int x0,int y0,int z0,int x1,int y1,int z1){
  return p.getX()>=x0&&p.getX()<=x1&&p.getY()>=y0&&p.getY()<=y1&&p.getZ()>=z0&&p.getZ()<=z1;
 }
 static boolean contains(Site s,BlockPos p){
  return switch(s){
   case BANYA -> box(p,1652,63,-1573,1661,70,-1565)
      ||box(p,1651,69,-1574,1661,72,-1564)
      ||box(p,1652,69,-1572,1654,74,-1570)
      ||box(p,1662,64,-1570,1662,66,-1568);
   case CROW -> box(p,1676,65,-1603,1682,80,-1597)
      ||box(p,1675,81,-1604,1683,84,-1596);
   case WALRUS -> box(p,1734,62,-1501,1737,65,-1499)
      ||box(p,1734,59,-1498,1736,64,-1497);
  };
 }
 private static Site site(Object level,BlockPos p){
  if(!(level instanceof ServerLevel s))return null;
  var set=ACTIVE.get(s);if(set==null)return null;
  for(var f:set)if(contains(f,p))return f;return null;
 }
 private static boolean guarded(Object l,BlockPos p){return site(l,p)!=null;}
 private static void trace(Site s,String op,BlockPos p){
  if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST NPC GUARD "+op+" "+s+" "+p);
 }
 private void breaking(BlockEvent.BreakEvent e){
  var s=site(e.getLevel(),e.getPos());if(s==null)return;
  e.setCanceled(true);trace(s,"break",e.getPos());
 }
 private void placing(BlockEvent.EntityPlaceEvent e){
  var s=site(e.getLevel(),e.getPos());
  if(s!=null){e.setCanceled(true);trace(s,"place",e.getPos());return;}
  if(e instanceof BlockEvent.EntityMultiPlaceEvent multi){
   for(var snapshot:multi.getReplacedBlockSnapshots()){
    var p=snapshot.getPos();s=site(e.getLevel(),p);
    if(s!=null){e.setCanceled(true);trace(s,"multi-place",p);return;}
   }
  }
 }
 private void use(PlayerInteractEvent.RightClickBlock e){
  // Let the block interaction itself run (door, bench, chest, NPC); only suppress placing via held item.
  var item=e.getItemStack().getItem();
  if(!(item instanceof BlockItem)&&!(item instanceof BucketItem))return;
  var p=e.getPos();var face=e.getFace();
  var target=face==null?p:p.relative(face);
  var s=site(e.getLevel(),target);
  if(s==null&&(e.getLevel().getBlockState(p).canBeReplaced()||item instanceof BucketItem))s=site(e.getLevel(),p);
  if(s!=null){e.setUseItem(TriState.FALSE);trace(s,"item",target);}
 }
 private void explosion(ExplosionEvent.Detonate e){e.getAffectedBlocks().removeIf(p->guarded(e.getLevel(),p));}
 private void piston(PistonEvent.Pre e){
  var l=e.getLevel();
  if(!(l instanceof ServerLevel level)||!ACTIVE.containsKey(level))return;
  if(guarded(l,e.getPos())||guarded(l,e.getPos().relative(e.getDirection()))){e.setCanceled(true);return;}
  var r=e.getStructureHelper();
  if(r!=null&&r.resolve()&&(r.getToDestroy().stream().anyMatch(p->guarded(l,p))
     ||r.getToPush().stream().anyMatch(p->guarded(l,p)||guarded(l,p.relative(r.getPushDirection())))))e.setCanceled(true);
 }
}
