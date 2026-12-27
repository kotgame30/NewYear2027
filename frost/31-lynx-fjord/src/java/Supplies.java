package trace;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.*;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

// Only active in the Fjord campaign, with a matching registry.
public final class Supplies {
 record Spot(String key, BlockPos pos, int tier){}
 private final Map<BlockPos,Spot> stocks=new HashMap<>();
 private final List<Spot> floes=new ArrayList<>();
 private final Set<Spot> open=new HashSet<>();
 private ServerLevel active;
 public Supplies(){
  var ev=NeoForge.EVENT_BUS;
  ev.addListener(this::setup);ev.addListener(this::click);ev.addListener(this::tick);

  ev.addListener((ServerStoppedEvent e)->{active=null;open.clear();stocks.clear();floes.clear();});
 }
 void setup(ServerStartedEvent e){
  Path file=e.getServer().getServerDirectory().resolve("hooks.csv");
  if(!Files.isRegularFile(file))return;
  active=e.getServer().overworld();
  try{
   for(String line:Files.readAllLines(file)){
    if(line.isBlank())continue;
    var a=line.split(",",-1);
    var b=new BlockPos(Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]));
    if(a[4].equals("chest"))stocks.put(b,new Spot(a[0],b,Integer.parseInt(a[5])));
    if(a[4].equals("ice"))floes.add(new Spot(a[0],b,0));
   }
  }catch(Exception x){throw new IllegalStateException(x);}
  if(Files.isRegularFile(e.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("fjord.campaign"))){
   var hatch=new Spot("hatch",new BlockPos(3930,124,-150),-1);
   stocks.put(hatch.pos.below(),hatch);
   stocks.put(hatch.pos.below().east(),hatch);
   stocks.put(hatch.pos.below().west(),hatch);
  }
  for(var h:stocks.values())if(score(h).get()!=0)flag(h,false);
 }
 void plan(FreshSnow route,Set<ChunkPos> work){
  for(Spot s:stocks.values())if(s.tier>=0)route.include(work,s.pos,0);
  for(Spot s:floes)route.include(work,s.pos,1);
 }
 void rearm(int next){
  open.clear();
  for(Spot s:stocks.values()){
   if(s.tier<0)continue; // the B7 personal compartment is never resupplied
   flag(s,false);
   if(active.getBlockEntity(s.pos.below(2)) instanceof BarrelBlockEntity c)
    fw.trials.Restock.fill(c,s.pos,fw.trials.Dungeon.LYNX,next,s.tier+1);
  }
  for(Spot s:floes){
   flag(s,false);
   for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
    BlockPos b=s.pos.offset(x,0,z);
    var old=active.getBlockState(b);
    if(b.equals(Thaw.tile(5))&&active.getBlockEntity(b) instanceof ChestBlockEntity cache){
     fw.trials.Restock.stow(active,b,cache);
     active.setBlock(b,Blocks.PACKED_ICE.defaultBlockState(),18);
    }else if(old.isAir()||old.is(Blocks.OCHRE_FROGLIGHT))active.setBlock(b,Blocks.PACKED_ICE.defaultBlockState(),18);
   }
  }
 }
 void fill(BarrelBlockEntity c,Spot h){
  int round=fw.trials.Returns.round(active,fw.trials.Dungeon.LYNX);
  if(round>1){
   fw.trials.Restock.fill(c,h.pos,fw.trials.Dungeon.LYNX,round,h.tier+1);return;
  }
  c.setItem(10,new ItemStack(Items.BAKED_POTATO,5+2*h.tier));
  c.setItem(16,new ItemStack(Items.ARROW,12+h.tier*4));
  c.setItem(12,new ItemStack(h.tier==2?Items.DIAMOND_SWORD:h.key.equals("closet")?Items.CROSSBOW:h.tier==1?Items.SHIELD:Items.HONEY_BOTTLE));
  c.setItem(14,new ItemStack(h.tier==2?Items.GOLDEN_APPLE:h.key.equals("closet")?Items.SPECTRAL_ARROW:Items.COOKED_SALMON,h.tier==2?2:6));
  c.setChanged();
 }
 void click(PlayerInteractEvent.RightClickBlock e){
  if(active==null||e.getLevel()!=active||!(e.getEntity() instanceof ServerPlayer p))return;
  var at=e.getPos();var h=stocks.get(at);if(h==null)return;
  if(h.tier<0){
   var point=e.getHitVec().getLocation();
   if(e.getFace()!=Direction.UP||Math.abs(point.x-(h.pos.getX()+.5))>.96||Math.abs(point.z-(h.pos.getZ()+.5))>.5)return;
  }else if(!active.getBlockState(at).is(Blocks.BARRIER))return;
  e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
  if(e.getHand()!=InteractionHand.MAIN_HAND||!p.isAlive()||p.isSpectator()||!p.canInteractWithBlock(at,0))return;
  var ray=active.clip(new ClipContext(p.getEyePosition(),e.getHitVec().getLocation().lerp(Vec3.atCenterOf(at),.01),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  if(ray.getType()!=HitResult.Type.BLOCK||!at.equals(ray.getBlockPos()))return;
  // Actual inventory under the plinth. The block and its inventory persist together.
  var floor=h.pos.below(2);
  if(!active.getBlockState(floor).is(Blocks.BARREL)){
   if(!active.getBlockState(floor).is(Blocks.DEEPSLATE_TILES))return;
   active.setBlockAndUpdate(floor,Blocks.BARREL.defaultBlockState());
   if(h.tier>=0&&active.getBlockEntity(floor) instanceof BarrelBlockEntity c)fill(c,h);
  }
  if(active.getBlockEntity(floor) instanceof BarrelBlockEntity c){
   p.openMenu(new SimpleMenuProvider((id,inv,user)->ChestMenu.threeRows(id,inv,c),Component.literal(switch(h.key){
    case "hatch"->"Подпольный отсек";case "closet"->"Запас разведчика";case "arsenal"->"Оружейная";case "relic"->"Тайник машиниста";default->"Рундук караула";})));
   if(!(p.containerMenu instanceof ChestMenu menu)||menu.getContainer()!=c||!open.add(h))return;
   flag(h,true);
   active.playSound(null,at,SoundEvents.CHEST_OPEN,SoundSource.BLOCKS,.65f,.92f);
  }
 }
 ScoreAccess score(Spot h){
  var s=active.getServer().getScoreboard();return s.getOrCreatePlayerScore(ScoreHolder.forNameOnly(h.key),Objects.requireNonNull(s.getObjective("north")));
 }
 void flag(Spot h,boolean state){var sc=score(h);if(state&&sc.get()==0)sc.set((int)Math.max(1,active.getGameTime()));else if(!state)sc.set(0);}
 void tick(ServerTickEvent.Post e){
  if(active==null)return;
  // Only live menus count. No player references survive a disconnect or a world change.
  open.removeIf(h->{
   var pos=h.pos.below(2);
   if(active.hasChunkAt(pos)&&active.getBlockEntity(pos) instanceof BarrelBlockEntity c){
    for(var p:active.players())if(p.isAlive()&&!p.isRemoved()&&p.containerMenu instanceof ChestMenu menu&&menu.getContainer()==c)return false;
    active.playSound(null,h.pos,SoundEvents.CHEST_CLOSE,SoundSource.BLOCKS,.65f,.92f);
   }
   flag(h,false);
   return true;
  });
  if(active.getGameTime()%2!=0||active.players().isEmpty())return;
  for(Spot h:floes){
   var pos=h.pos;if(!active.hasChunkAt(pos))continue;
   if(Trace.openWater(pos)){
    if(score(h).get()!=0)flag(h,false);
    continue;
   }
   var timer=score(h);long t=active.getGameTime()-timer.get();
   boolean occupied=false;
   for(var p:active.players())if(!p.isSpectator()&&!p.isCreative()&&p.isAlive()&&p.getBoundingBox().intersects(new AABB(pos).inflate(1.0,0,1.0).expandTowards(0,.23,0))&&p.getY()>=97){
    occupied=true;break;}
   if(timer.get()==0){
    if(occupied){flag(h,true);active.playSound(null,pos,SoundEvents.GLASS_HIT,SoundSource.BLOCKS,1,.6f);}
   }else if(t>=22&&(active.getBlockState(pos).is(Blocks.PACKED_ICE)||active.getBlockState(pos).is(Blocks.OCHRE_FROGLIGHT))){
    for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
      var cell=pos.offset(i,0,j);if(active.getBlockState(cell).is(Blocks.PACKED_ICE)||active.getBlockState(cell).is(Blocks.OCHRE_FROGLIGHT))active.removeBlock(cell,false);}
    active.playSound(null,pos,SoundEvents.GLASS_BREAK,SoundSource.BLOCKS,.55f,.5f);
   }else if(t>=118&&!occupied){
    // Include bodies straddling a seam, and jumping players above a still-open hole.
    AABB repair=new AABB(pos).inflate(1,0,1).expandTowards(0,1.46,0);
    if(!active.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,repair,a->a.isAlive()&&!a.isSpectator()).isEmpty())continue;
    for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){var cell=pos.offset(i,0,j);if(active.isEmptyBlock(cell))active.setBlockAndUpdate(cell,Blocks.PACKED_ICE.defaultBlockState());}
    flag(h,false);
   }
  }
 }
}
