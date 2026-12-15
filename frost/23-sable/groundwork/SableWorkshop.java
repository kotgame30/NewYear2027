package groundwork;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class SableWorkshop {
 static final int X=1704,Y=80,Z=-1547;
 static final UUID ID=UUID.fromString("65bb8988-cbf3-4f35-b006-427da9a0a23c");
 private static final BlockPos MARKER=p(-5,-1,-5);
 private boolean announced,warned,interiorBlocked;
 SableWorkshop(){NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(SableGate::worldReady);}
 static boolean contains(BlockPos p){
  return Math.abs(p.getX()-X)<=5&&p.getY()>=Y-4&&p.getY()<=Y+5&&Math.abs(p.getZ()-Z)<=6;
 }
 private static BlockPos p(int x,int y,int z){return new BlockPos(X+x,Y+y,Z+z);}
 private void tick(ServerTickEvent.Post e){
  ServerLevel world=e.getServer().overworld();
  if(world.getGameTime()%40!=0||!ExpandedLuck.accepts(world)||Integrated.freezes(world))return;
  for(int x:new int[]{-5,5})for(int z:new int[]{-6,6})if(!world.hasChunkAt(p(x,0,z)))return;
  if(!world.getBlockState(MARKER).is(Blocks.CHISELED_STONE_BRICKS)&&!world.getBlockState(MARKER).is(Blocks.CHISELED_DEEPSLATE)&&!world.getBlockState(MARKER).is(Blocks.POLISHED_DEEPSLATE)){
   if(!canBuild(world)){
    if(!warned){warned=true;System.err.println("FROST SABLE: workshop plot was not natural, nothing was replaced");}
    return;
   }
   build(world);
  }
  if(world.getBlockState(MARKER).is(Blocks.CHISELED_STONE_BRICKS))upgradeInterior(world);
  if(world.getBlockState(MARKER).is(Blocks.CHISELED_DEEPSLATE))finishInterior(world);
  if(!(world.getEntity(ID) instanceof SableTailor)){
   if(world.getEntity(ID)!=null)return;
   var npc=SableTailor.TYPE.get().create(world);if(npc==null)return;
   npc.setUUID(ID);npc.moveTo(SableTailor.BENCH_X,Y,SableTailor.AISLE_Z,180,0);
   if(!world.addFreshEntity(npc))return;
  }
  NpcBuildGuard.enable(world,NpcBuildGuard.Site.SABLE);
  if(!announced){announced=true;System.out.println("FROST SABLE READY npc="+p(0,0,0)+" workshop="+MARKER);}
 }
 private static boolean canBuild(ServerLevel w){
  for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)for(int y=-4;y<=5;y++){
   BlockPos pos=p(x,y,z);var s=w.getBlockState(pos);
   if(Fortune.tier(s)>=0||w.getBlockEntity(pos)!=null)return false;
   if(s.isAir()||s.is(BlockTags.DIRT)||s.is(BlockTags.LOGS)||s.is(BlockTags.LEAVES)
      ||s.is(Blocks.SNOW)||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.STONE)
      ||s.is(Blocks.ANDESITE)||s.is(Blocks.SHORT_GRASS)||s.is(Blocks.TALL_GRASS)
      ||s.is(Blocks.FERN)||s.is(Blocks.LARGE_FERN)||s.is(Blocks.ROOTED_DIRT)||s.is(Blocks.MOSS_BLOCK))continue;
   String id=BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
   if(id.startsWith("windswept:")&&(id.endsWith("_log")||id.endsWith("_leaves")||id.endsWith("pinecone")))continue;
   return false;
  }
  return true;
 }
 private static void set(ServerLevel w,int x,int y,int z,BlockState b){w.setBlock(p(x,y,z),b,3);}
 private static void set(ServerLevel w,int x,int y,int z,Block b){set(w,x,y,z,b.defaultBlockState());}
 private static void change(ServerLevel w,int x,int y,int z,Block from,Block to){
  BlockPos pos=p(x,y,z);
  if(w.getBlockState(pos).is(from)&&w.getBlockEntity(pos)==null)set(w,x,y,z,to);
 }
 private static void upgradeInterior(ServerLevel w){
  // Legacy marker permits only an explicit, bounded interior diff. Existing barrels and their data stay untouched.
  change(w,2,0,0,Blocks.LOOM,Blocks.AIR);
  change(w,-2,0,0,Blocks.CRAFTING_TABLE,Blocks.AIR);
  for(int x=-3;x<=-1;x++)change(w,x,0,-3,Blocks.AIR,Blocks.BARRIER);
  for(int x=1;x<=2;x++)change(w,x,0,-3,Blocks.AIR,Blocks.BARRIER);
  change(w,3,0,2,Blocks.AIR,Blocks.BARRIER);
  // Newly built/v1 worlds skip the obsolete carpet and floor lantern placement.
  w.setBlock(MARKER,Blocks.CHISELED_DEEPSLATE.defaultBlockState(),3);
 }
 private void finishInterior(ServerLevel w){
  for(int z=1;z<=3;z++)for(int x=-1;x<=1;x++){
   Block carpet=Math.abs(x)==1||z==1||z==3?Blocks.BROWN_CARPET:Blocks.GREEN_CARPET;
   change(w,x,0,z,carpet,Blocks.AIR);
  }
  BlockState bracket=Blocks.SPRUCE_SLAB.defaultBlockState();
  BlockState lamp=Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true);
  // Wait rather than replacing an unexpected block or moving only one of the two lamps.
  for(int x:new int[]{-2,2}){
   BlockPos wood=p(x,3,3),light=p(x,2,3);
   if(!w.getBlockState(p(x,3,4)).is(Blocks.DARK_OAK_PLANKS)
      ||!emptyOrExact(w,wood,bracket)||!emptyOrExact(w,light,lamp)){
    if(!interiorBlocked){interiorBlocked=true;System.err.println("FROST SABLE: door lighting v3 is blocked; existing lanterns remain in place");}
    return;
   }
  }
  for(int x:new int[]{-2,2}){
   if(w.isEmptyBlock(p(x,3,3)))set(w,x,3,3,bracket);
   BlockPos light=p(x,2,3);
   if(!lamp.canSurvive(w,light))return;
   if(w.isEmptyBlock(light))set(w,x,2,3,lamp);
  }
  for(int x:new int[]{-2,2}){
   if(!w.getBlockState(p(x,2,3)).equals(lamp))return;
  }
  for(int x:new int[]{-2,2}){
   BlockPos old=p(x,0,2);
   if(w.getBlockEntity(old)==null&&w.getBlockState(old).equals(Blocks.LANTERN.defaultBlockState())){
    set(w,x,0,2,Blocks.AIR);
   }
  }
  w.setBlock(MARKER,Blocks.POLISHED_DEEPSLATE.defaultBlockState(),3);
  System.out.println("FROST SABLE: interior upgraded to v3");
 }
 private static boolean emptyOrExact(ServerLevel w,BlockPos pos,BlockState expected){
  return w.getBlockEntity(pos)==null&&(w.isEmptyBlock(pos)||w.getBlockState(pos).equals(expected));
 }
 private static void build(ServerLevel w){
  for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
   for(int y=0;y<=5;y++)set(w,x,y,z,Blocks.AIR);
   for(int y=-4;y<-1;y++)if(w.isEmptyBlock(p(x,y,z)))set(w,x,y,z,Blocks.COBBLESTONE);
   set(w,x,-1,z,Math.abs(x)==5||Math.abs(z)==5?Blocks.STONE_BRICKS:Blocks.SPRUCE_PLANKS);
  }
  for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=0;y<=2;y++){
   if(Math.abs(x)!=4&&Math.abs(z)!=4)continue;
   if(x==0&&z==4&&y<2)continue;
   Block b=Math.abs(x)==4&&Math.abs(z)==4?Blocks.STRIPPED_SPRUCE_LOG
      :y==1&&((Math.abs(x)==4&&Math.abs(z)==1)||(z==-4&&Math.abs(x)==2))?Blocks.GLASS:Blocks.DARK_OAK_PLANKS;
   set(w,x,y,z,b);
  }
  var door=Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH);
  set(w,0,0,4,door);set(w,0,1,4,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
  for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
   int height=3+Math.min(2,(5-Math.abs(x))/2);
   for(int y=3;y<height;y++)if(Math.abs(z)==4)set(w,x,y,z,Blocks.DARK_OAK_PLANKS);
   if(x==0)set(w,x,height,z,Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,net.minecraft.world.level.block.state.properties.SlabType.TOP));
   else set(w,x,height,z,Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,x<0?Direction.EAST:Direction.WEST));
  }
  for(int x:new int[]{-3,3}){set(w,x,0,-3,Blocks.BARREL);set(w,x,1,-3,Blocks.LANTERN);}
  set(w,2,0,0,Blocks.LOOM);set(w,-2,0,0,Blocks.CRAFTING_TABLE);
  for(int x:new int[]{-1,1}){set(w,x,0,5,Blocks.STRIPPED_SPRUCE_LOG);set(w,x,1,5,Blocks.LANTERN);}
  w.setBlock(MARKER,Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),3);
 }
}
