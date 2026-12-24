package fw.ll;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.*;

final class ArenaRails {
 static final double CX=2168.5,CZ=-2831.5,R=25.9;
 static final int GRID=8;
 static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,Nocturne.ID);
 static final DeferredHolder<Block,Block> RAIL=BLOCKS.register("arena_rail_collision",()->new RailBlock());
 static final Map<BlockPos,VoxelShape> SHAPES=makeShapes();
 static final Map<Long,List<BlockPos>> CHUNKS=makeChunks();
 static final Set<LevelChunk> INSTALLED=Collections.newSetFromMap(new WeakHashMap<>());
 static void register(IEventBus bus){
  BLOCKS.register(bus);
  NeoForge.EVENT_BUS.addListener(ArenaRails::tick);
 }
 // rail_open is 2.8 x .216 x 1.287 at scale 1.13, and rail_end posts
 // close the joints. Rasterize the rotated rails in 1/8-block increments.
 static boolean covers(double x,double z){
  double dx=x-CX,dz=z-CZ,rad=Math.hypot(dx,dz);
  if(rad<25.35||rad>26.55)return false;
  double a=Math.atan2(dx,-dz),step=Math.PI/24;
  double center=(Math.floor(a/step)+.5)*step,delta=a-center;
  // Placement CSV has two deliberate gaps at the north and west axes.
  int segment=Math.floorMod((int)Math.floor(a/step),48);
  boolean rail=segment!=0&&segment!=47&&segment!=35&&segment!=36;
  if(rail&&Math.abs(rad*Math.cos(delta)-R)<=.205&&Math.abs(rad*Math.sin(delta))<=1.67)return true;
  double post=Math.rint(a/step)*step;
  int postIndex=Math.floorMod((int)Math.rint(a/step),48);
  return postIndex!=0&&postIndex!=36&&Math.hypot(dx-25.96*Math.sin(post),dz+25.96*Math.cos(post))<=.35;
 }
 static Map<BlockPos,VoxelShape> makeShapes(){
  Map<BlockPos,VoxelShape> out=new HashMap<>();
  for(int x=2141;x<=2195;x++)for(int z=-2859;z<=-2805;z++){
   boolean[][] cells=new boolean[GRID][GRID];boolean any=false;
   for(int a=0;a<GRID;a++)for(int b=0;b<GRID;b++)if(covers(x+(a+.5)/GRID,z+(b+.5)/GRID)){cells[a][b]=true;any=true;}
   if(!any)continue;
   for(int layer=0;layer<2;layer++){
    VoxelShape shape=Shapes.empty();double height=layer==0?1:.57;
    for(int b=0;b<GRID;b++)for(int a=0;a<GRID;){
     if(!cells[a][b]){a++;continue;}
     int end=a+1;while(end<GRID&&cells[end][b])end++;
     shape=Shapes.or(shape,Shapes.box(a/(double)GRID,0,b/(double)GRID,end/(double)GRID,height,(b+1)/(double)GRID));a=end;
    }
    shape=shape.optimize();
    out.put(new BlockPos(x,74+layer,z),shape);out.put(new BlockPos(x,82+layer,z),shape);
   }
  }
  return Map.copyOf(out);
 }
 static Map<Long,List<BlockPos>> makeChunks(){
  Map<Long,List<BlockPos>> out=new HashMap<>();
  for(BlockPos b:SHAPES.keySet())out.computeIfAbsent(ChunkPos.asLong(b.getX()>>4,b.getZ()>>4),k->new ArrayList<>()).add(b);
  return out;
 }
 static void tick(LevelTickEvent.Post e){
  if(!(e.getLevel() instanceof ServerLevel w)||w.dimension()!=Level.OVERWORLD||Nocturne.get(w,"llglass","nocturne")!=1)return;
  if(w.players().stream().noneMatch(p->Math.hypot(p.getX()-CX,p.getZ()-CZ)<80))return;
  for(var entry:CHUNKS.entrySet()){
   long key=entry.getKey();
   LevelChunk chunk=w.getChunkSource().getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
   if(chunk==null||!INSTALLED.add(chunk))continue;
   for(BlockPos b:entry.getValue()){
    var state=w.getBlockState(b);
    // Never replace a solid or a decorative light from the original world.
    if(state.isAir())w.setBlock(b,RAIL.get().defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
   }
  }
 }
 static final class RailBlock extends Block {
  RailBlock(){super(BlockBehaviour.Properties.of().strength(-1,3600000).noLootTable().noOcclusion().dynamicShape()
    .pushReaction(PushReaction.BLOCK).isSuffocating((s,l,p)->false).isViewBlocking((s,l,p)->false));}
  @Override protected RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
  @Override protected VoxelShape getShape(BlockState s,BlockGetter world,BlockPos pos,CollisionContext ctx){return Shapes.empty();}
  @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter world,BlockPos pos,CollisionContext ctx){return SHAPES.getOrDefault(pos,Shapes.empty());}
  @Override protected int getLightBlock(BlockState s,BlockGetter w,BlockPos p){return 0;}
 }
}
