package trace;
import java.io.*;
import java.util.*;
import java.nio.file.Files;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;

final class Refit {
 private static final String VERSION="refit_walkways_1";
 private static BlockState state(String id){
  return switch(id){
   case "beam_x" -> Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X);
   case "beam_z" -> Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.Z);
   case "spruce_leaves" -> Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
   case "rails" -> Blocks.SPRUCE_FENCE.defaultBlockState().setValue(CrossCollisionBlock.NORTH,true).setValue(CrossCollisionBlock.SOUTH,true);
   case "shelf" -> Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,net.minecraft.world.level.block.state.properties.SlabType.TOP);
   case "steps_south" -> Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);
   case "steps_east" -> Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST);
   case "lantern_hang" -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true);
   default -> BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(id)).orElseThrow().defaultBlockState();
  };
 }
 record Edit(BlockPos pos,Block before,BlockState after){}
 static void install(ServerLevel l,Trace.Progress data){
  if(!Files.isRegularFile(l.getServer().getWorldPath(LevelResource.ROOT).resolve("fjord.campaign")))return;
  if(!data.flags.containsKey(VERSION))apply(l,data,VERSION,"/refit.txt",true);
  // A separate revision for existing Nightfall saves. Do not replay the basin or reset its timers.
  String corner="refit_b7_corner_1";
  if(!data.flags.containsKey(corner))apply(l,data,corner,"/b7.txt",false);
  if(!data.flags.containsKey("refit_steps_1"))apply(l,data,"refit_steps_1","/steps.txt",false);
  if(!data.flags.containsKey("refit_dock_1"))apply(l,data,"refit_dock_1","/dock.txt",false);
  if(!data.flags.containsKey("refit_rooms_1"))apply(l,data,"refit_rooms_1","/rooms.txt",false);
  if(!data.flags.containsKey("refit_crags_1"))apply(l,data,"refit_crags_1","/crags.txt",false);
  if(!data.flags.containsKey("refit_crown_1"))apply(l,data,"refit_crown_1","/crown.txt",false);
  if(!data.flags.containsKey("refit_keep_1"))apply(l,data,"refit_keep_1","/keep.txt",false);
  if(!data.flags.containsKey("refit_perches"))apply(l,data,"refit_perches","/perches.txt",false);
  // Both existing descents share A5's portcullis. Never close behind a party.
  if(data.flags.getOrDefault("upgate",0)==0)cellarBars(l,false);
 }
 static void cellarBars(ServerLevel l,boolean opening){
  if(!Files.isRegularFile(l.getServer().getWorldPath(LevelResource.ROOT).resolve("fjord.campaign")))return;
  for(int side=0;side<2;side++){
   boolean north=side==0;
   var bar=Blocks.IRON_BARS.defaultBlockState()
       .setValue(CrossCollisionBlock.EAST,north).setValue(CrossCollisionBlock.WEST,north)
       .setValue(CrossCollisionBlock.NORTH,!north).setValue(CrossCollisionBlock.SOUTH,!north);
   for(int a=-2;a<=2;a++){
    int height=north?4:(Math.abs(a)==2?4:6);
    for(int dy=0;dy<height;dy++){
     var pos=north?new BlockPos(3926+a,124+dy,-157):new BlockPos(3929,135+dy,-140+a);
     var prev=l.getBlockState(pos);
     if(opening?prev.is(Blocks.IRON_BARS):prev.isAir())
      l.setBlock(pos,opening?Blocks.AIR.defaultBlockState():bar,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
   }
  }
 }
 private static void apply(ServerLevel l,Trace.Progress data,String version,String file,boolean resetIce){
  var edits=new ArrayList<Edit>();
  try(var r=new BufferedReader(new InputStreamReader(Objects.requireNonNull(Refit.class.getResourceAsStream(file))))){
   for(String line:r.lines().toList()){
    if(line.isBlank())continue;
    String[] a=line.split(" ");
    edits.add(new Edit(new BlockPos(3856+Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2])-96),state(a[3]).getBlock(),state(a[4])));
   }
  }catch(IOException ex){throw new UncheckedIOException(ex);}
  edits.sort(Comparator.comparingLong(e->net.minecraft.world.level.ChunkPos.asLong(e.pos())));
  int done=0,skip=0;
  for(var edit:edits){
   var p=edit.pos();l.getChunkAt(p);
   var prev=l.getBlockState(p);
   if(prev.equals(edit.after()))continue;
   boolean basin=resetIce&&p.getX()>=3906&&p.getX()<=3914&&p.getZ()>=-246&&p.getZ()<=-238&&p.getY()>=96&&p.getY()<=98;
   if(prev.hasBlockEntity()||!(prev.is(edit.before())||prev.isAir()||(!resetIce&&prev.is(Blocks.SNOW))||basin&&(prev.is(Blocks.WATER)||prev.is(Blocks.ICE)||prev.is(Blocks.PACKED_ICE)))){
    if(skip++<12)System.out.println("REFIT preserved "+p+" "+prev);continue;
   }
   if(l.setBlock(p,edit.after(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))done++;else skip++;
  }
  var o=l.getScoreboard().getObjective("north");
  if(resetIce&&o!=null)for(int x=51;x<=57;x+=3)for(int z=143;z<=149;z+=3)
   l.getScoreboard().getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly("crack"+x+"_"+z),o).set(0);
  if(resetIce||skip==0){data.flags.put(version,1);data.setDirty();}
  System.out.println("REFIT "+version+" installed blocks="+done+" preserved="+skip);
 }
}
