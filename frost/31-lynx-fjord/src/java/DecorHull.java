package trace;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.registries.DeferredRegister;

final class DecorHull extends Block {
 static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("bluetrace");
 static final java.util.function.Supplier<DecorHull> HULL=BLOCKS.register("decor_hull",()->new DecorHull());
 private static final Map<BlockPos,VoxelShape> cells=new HashMap<>();
 private DecorHull(){super(Properties.of().strength(-1,3600000).noLootTable().noOcclusion().dynamicShape());}
 private static void boxAt(int x,int y,int z,double a,double b,double c,double d,double e,double f){
  for(int i=-1;i<=1;i++)for(int j=0;j<6;j++)for(int k=-1;k<=1;k++){
   double l=Math.max(0,.5+a-i),r=Math.min(1,.5+d-i),u=Math.max(0,b-j),v=Math.min(1,e-j),s=Math.max(0,.5+c-k),t=Math.min(1,.5+f-k);
   if(l<r&&u<v&&s<t)cells.merge(new BlockPos(3856+x+i,y+j,z+k-96),Shapes.box(l,u,s,r,v,t),Shapes::or);
  }
 }
 static {
  for(int[] p:new int[][]{{-7,130,-21},{-22,152,-67},{110,112,-149}}){
   int x=p[0],y=p[1],z=p[2];
   boxAt(x,y,z,-.125,0,-.125,.125,1,.125);
   boxAt(x,y,z,-.34,1,-.24,.34,2.4,.24);
   boxAt(x,y,z,-.22,2.4,-.22,.22,3.22,.22);
  }
  for(int[] p:new int[][]{{-30,152,-68},{100,112,-141}}){
   boxAt(p[0],p[1],p[2],-.58,0,-.42,.58,.82,.42);
   boxAt(p[0],p[1],p[2],-.5,.82,-.4,.41,1.73,.4);
  }
  for(int x=44;x<=46;x++){
   boxAt(x,99,-137,-.5,1.20,-.73,.5,1.36,1.04);
   boxAt(x,99,-136,-.5,1.36,.1,.5,4,.46);
  }
  for(double x:new double[]{-1.12,1.12})boxAt(45,99,-136,x-.09,0,-.14,x+.09,1.21,.04);
  boxAt(245,72,-47,-.33,0,-.33,.33,.52,.33);
  boxAt(245,72,-47,-.5,.52,-.5,.5,1.25,.5);
  boxAt(-26,152,-78,-1,0,-1,1,3.1,1);
  for(int i:new int[]{-1,1})for(int j:new int[]{-1,1}){
   boxAt(-26,152,-78,.97*i-.21,0,.97*j-.21,.97*i+.21,1.7,.97*j+.21);
   boxAt(-26,152,-78,.9*i-.10,3,.9*j-.10,.9*i+.10,5.1,.9*j+.10);
  }
  boxAt(-26,152,-78,-1,5,-1,1,5.24,1);
 }
 static void install(ServerLevel l){
  if(!java.nio.file.Files.isRegularFile(l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("fjord.campaign")))return;
  int ok=0;
  for(var p:cells.keySet()){
   if(l.getBlockState(p).isAir())l.setBlock(p,HULL.get().defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
   if(l.getBlockState(p).is(HULL.get()))ok++;
  }
  System.out.println("DECOR HULL "+ok+"/"+cells.size());
 }
 @Override public boolean isLadder(BlockState s,net.minecraft.world.level.LevelReader l,BlockPos p,net.minecraft.world.entity.LivingEntity e){
  return p.getZ()==-232&&p.getX()>=3900&&p.getX()<=3902&&p.getY()>=100&&p.getY()<=102;
 }
 @Override public RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
 @Override public VoxelShape getShape(BlockState state,BlockGetter l,BlockPos p,CollisionContext ctx){return Shapes.empty();}
 @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter l,BlockPos p,CollisionContext ctx){return cells.getOrDefault(p,Shapes.empty());}
}
