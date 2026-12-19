package fw.lynx;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import static net.minecraft.world.level.block.Blocks.*;

/**
 * Blue Watch. Only the caller chooses and approves a vacant plot.
 * Origin = NW inside corner, at foot height. Coordinates are local to the plot.
 * No tick rebuild: a damaged building is never silently replaced.
 */
public final class Tower {
    public static final int X_MIN=-3, X_MAX=21, Y_MIN=-5, Y_MAX=13, Z_MIN=-3, Z_MAX=22;
    private static final int W=X_MAX-X_MIN+1, D=Z_MAX-Z_MIN+1, H=Y_MAX-Y_MIN+1;
    private final BlockState[] design=new BlockState[W*D*H];

    private Tower() {
        Arrays.fill(design,AIR.defaultBlockState());
        foundation();
        floor();
        walls();
        porch();
        eastExit();
        roof();
        gallery();
        beams();
        details();
        checkDrawing();
    }

    /** Called once on the main server thread, only on the approved disposable map. */
    public static void build(ServerLevel world, BlockPos origin) {
        Tower t=new Tower();
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        if (world.isOutsideBuildHeight(origin.getY()+Y_MIN) || world.isOutsideBuildHeight(origin.getY()+Y_MAX))
            throw new IllegalArgumentException("Blue Watch outside build height");
        // Refuse to replace storage, signs, spawners etc. even if a caller skipped its site check.
        for(int z=Z_MIN;z<=Z_MAX;z++) for(int x=X_MIN;x<=X_MAX;x++) {
            pos.setWithOffset(origin,x,0,z);
            if(!world.getWorldBorder().isWithinBounds(pos)) throw new IllegalArgumentException("Blue Watch outside border");
            for(int y=Y_MIN;y<=Y_MAX;y++) {
                pos.setWithOffset(origin,x,y,z);
                if(world.getBlockEntity(pos)!=null)
                    throw new IllegalStateException("Blue Watch occupied at "+pos.toShortString());
            }
        }
        // Already resolved shapes, no falling materials, no dropped grass or floating logs.
        for(int y=Y_MIN;y<=Y_MAX;y++) for(int z=Z_MIN;z<=Z_MAX;z++) for(int x=X_MIN;x<=X_MAX;x++) {
            pos.setWithOffset(origin,x,y,z);
            BlockState b=t.get(x,y,z);
            if(world.getBlockState(pos)!=b && !world.setBlock(pos,b,
                    Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS)
                    && world.getBlockState(pos)!=b)
                throw new IllegalStateException("Blue Watch block failed at "+pos.toShortString());
        }
        TowerDetails.place(world,origin);
        verify(world,origin);
    }

    /** Optional idle animation of the beacon. No chunk loads, no block mutations. */
    public static void tickBeacon(ServerLevel world, BlockPos origin) {
        TowerDetails.tickBeacon(world,origin);
    }

    private static int i(int x,int y,int z) {
        if(x<X_MIN||x>X_MAX||y<Y_MIN||y>Y_MAX||z<Z_MIN||z>Z_MAX)
            throw new IllegalArgumentException("Outside Blue Watch design "+x+","+y+","+z);
        return (y-Y_MIN)*W*D+(z-Z_MIN)*W+x-X_MIN;
    }
    private BlockState get(int x,int y,int z){return design[i(x,y,z)];}
    private void put(int x,int y,int z,BlockState b){design[i(x,y,z)]=b;}
    private void put(int x,int y,int z,Block b){put(x,y,z,b.defaultBlockState());}
    private void column(int x,int z,int lo,int hi,Block b){for(int y=lo;y<=hi;y++) put(x,y,z,b);}
    private static int hash(int x,int y,int z) {
        int a=x*1327217885+y*947011+z*6581807;
        a^=a>>>16; a*=0x45d9f3b; a^=a>>>16; return a&Integer.MAX_VALUE;
    }
    private static Block stone(int x,int y,int z){
        int pick=hash(x,y,z)%24;
        if(y<0) return pick<14?DEEPSLATE_BRICKS:pick<20?COBBLED_DEEPSLATE:POLISHED_DEEPSLATE;
        return pick<14?STONE_BRICKS:pick<17?CRACKED_STONE_BRICKS:pick<19?TUFF_BRICKS:
               pick<21?ANDESITE:pick<22?MOSSY_STONE_BRICKS:POLISHED_TUFF;
    }
    private void pier(int x,int z,int a,int b){
        for(int y=a;y<=b;y++) put(x,y,z,stone(x,y,z));
    }
    private void slab(int x,int y,int z,Block b,boolean high) {
        put(x,y,z,b.defaultBlockState().setValue(SlabBlock.TYPE,high?SlabType.TOP:SlabType.BOTTOM));
    }
    private void snow(int x,int y,int z,int layers){
        put(x,y,z,SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,layers));
    }
    private void timber(int x,int y,int z,Block b,Direction.Axis a){
        put(x,y,z,b.defaultBlockState().setValue(BlockStateProperties.AXIS,a));
    }

    private void foundation() {
        for(int x=X_MIN;x<=X_MAX;x++) for(int z=Z_MIN;z<=Z_MAX;z++) {
            int v=hash(x,4,z);
            boolean inside=x>=-1&&x<=17&&z>=-1&&z<=15;
            column(x,z,-5,-4,v%4==0?ANDESITE:STONE);
            if(inside) {pier(x,z,-3,-1);continue;}
            // Flush outer snowbank. Leave the 3-wide approach completely clear.
            boolean road=(z>=16&&x>=7&&x<=9)||(z>=10&&x>=18&&x<=20)
                    ||(x>=9&&x<=20&&z>=19&&z<=21);
            if(road){
                put(x,-3,z,switch(v%7){
                    case 0->COBBLESTONE;case 1->POLISHED_TUFF;case 2->GRAVEL;
                    case 3->ANDESITE;default->STONE_BRICKS;});
            } else {
                put(x,-3,z,SNOW_BLOCK);
                if(v%5!=0)snow(x,-2,z,1+(v%3));
            }
        }
    }
    private void floor() {
        for(int x=0;x<17;x++)for(int z=0;z<15;z++) {
            int n=hash(x,-1,z)%21;
            if((x>=3&&x<=5)||x>=14) {
                if(x==3||x==16) timber(x,-1,z,STRIPPED_SPRUCE_LOG,Direction.Axis.Z);
                else put(x,-1,z,SPRUCE_PLANKS);
            } else if (x<3&&z>=3&&z<=11) {
                if(z==3||z==11||z==7) timber(x,-1,z,STRIPPED_DARK_OAK_LOG,Direction.Axis.X);
                else put(x,-1,z,DARK_OAK_PLANKS);
            } else {
                put(x,-1,z,n<11?POLISHED_DEEPSLATE:n<17?DEEPSLATE_TILES:
                        n<20?DEEPSLATE_BRICKS:CRACKED_DEEPSLATE_TILES);
            }
        }
        for(int[] p:new int[][]{{8,4},{12,11}}) {
            for(int x=p[0]-1;x<=p[0];x++) for(int z=p[1]-1;z<=p[1];z++)
                put(x,-1,z,CHISELED_DEEPSLATE);
        }
    }
    private void walls() {
        for(int x=-1;x<=17;x++) {
            int crown=7+(10-Math.abs(x-8))/2;
            for(int z:new int[]{-1,15}) {
                int top=Math.min(11,crown);
                if(z==-1&&x>10&&x<15)top-=hash(x,10,z)%3;
                pier(x,z,-1,top);
                if(x==-1||x==17||x==6||x==10){
                    column(x,z,0,6,STRIPPED_DARK_OAK_LOG);
                    put(x,0,z,CHISELED_TUFF_BRICKS);
                    put(x,6,z,CHISELED_STONE_BRICKS);
                }
                if(top<11)snow(x,top+1,z,2);
            }
        }
        for(int x:new int[]{-1,17})for(int z=0;z<=14;z++){
            pier(x,z,-1,7);
            if(z==2||z==6||z==10||z==13) {
                column(x,z,1,6,SPRUCE_LOG);
                put(x,0,z,CHISELED_TUFF_BRICKS);
            }
            if(z==5||z==9) {
                put(x,4,z,CHISELED_TUFF_BRICKS);
                timber(x,5,z,STRIPPED_DARK_OAK_LOG,Direction.Axis.X);
            }
        }
        // Recessed slit windows. A two-block sill keeps every gap off the walking surface.
        for(int x:new int[]{2,5,11,14}){
            column(x,-1,2,x==5||x==11?5:4,AIR);
            put(x,1,-1,POLISHED_TUFF);
            slab(x,2,-1,STONE_BRICK_SLAB,false);
        }
        for(int z:new int[]{1,5,9,13})column(-1,z,2,3,AIR);
        for(int z:new int[]{1,8,12})column(17,z,2,4,AIR);
        for(int x:new int[]{2,4,12,14})column(x,15,2,4,AIR);
        // Asymmetric, stepped buttresses and old gate towers.
        for(int x:new int[]{-2,18})for(int z:new int[]{-2,15}){
            int high=(x==-2&&z==15)?10:(x==18&&z==-2)?9:8;
            // Eastern buttresses sit behind the wall line along the return route.
            int bx=(x==18&&z==15)?17:x;
            pier(bx,z,-3,high);
            pier(bx,z+1,-3,high-1);
            if(bx==17) {
                column(17,15,1,6,SPRUCE_LOG);
            }
            column(bx,z,2,4,POLISHED_TUFF);
            put(bx,high,z,CHISELED_TUFF_BRICKS);
            snow(bx,high+1,z,4);
            snow(bx,high,z+1,2);
        }
        for(int x:new int[]{1,6,10,15}) {
            pier(x,-2,-3,7);
            put(x,6,-2,CHISELED_STONE_BRICKS);
            snow(x,8,-2,2);
        }
        for(int z:new int[]{2,6,10,13}){
            pier(-2,z,-3,6);
            slab(-2,7,z,STONE_BRICK_SLAB,false);
        }
    }


    private void porch(){
        for(int x=7;x<=9;x++) {
            column(x,15,0,3,AIR);
            if(x==8)put(x,4,15,AIR);
            column(x,16,-3,-2,DEEPSLATE_BRICKS);
            slab(x,-1,16,STONE_BRICK_SLAB,false);
            column(x,17,-3,-2,STONE_BRICKS);
            slab(x,-2,18,STONE_BRICK_SLAB,false);
            put(x,-1,15,POLISHED_ANDESITE);
            timber(x,5,16,STRIPPED_DARK_OAK_LOG,Direction.Axis.X);
            put(x,6,16,STONE_BRICKS);
            snow(x,7,16,2);
        }
        for(int x:new int[]{6,10}){
            pier(x,16,-3,6);
            column(x,16,0,4,STRIPPED_SPRUCE_LOG);
            put(x,5,16,CHISELED_TUFF_BRICKS);
            snow(x,7,16,3);
            // Stone cheeks and a light on each side of the steps, inside and outside.
            for(int z=17;z<=18;z++){
                pier(x,z,-3,18-z);
                put(x,18-z,z,CHISELED_TUFF_BRICKS);
                if(z==18)put(x,1,z,LANTERN);
                else snow(x,19-z,z,2);
            }
            put(x,1,15,POLISHED_ANDESITE);
            put(x,2,15,LANTERN);
        }
        put(8,5,16,CHISELED_STONE_BRICKS);
        for(int x:new int[]{1,4,12,15}){
            pier(x,16,-3,1);
            column(x,16,2,6,SPRUCE_LOG);
            put(x,7,16,POLISHED_TUFF);
            snow(x,8,16,2);
        }
        // Cut-stone seats and fallen battlements, outside the two clear footpaths.
        for(int x:new int[]{0,2,3,13,14,16}) {
            pier(x,17,-3,-2);
            put(x,-1,17,hash(x,4,17)%2==0?MOSSY_STONE_BRICKS:COBBLESTONE);
            snow(x,0,17,2);
        }
        for(int x:new int[]{3,12,16}){
            put(x,-2,18,CRACKED_STONE_BRICKS);
            snow(x,-1,18,4);
        }
        // Two frost-covered spruces guide the first approach.
        fir(1,20,6); fir(-2,9,4);
    }
    private void fir(int x,int z,int height){
        column(x,z,-2,height-3,SPRUCE_LOG);
        BlockState leaf=SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int y=0;y<=height-1;y++){
            int rad=(y==height-1)?0:(y==0&&height>4?2:1);
            for(int a=-rad;a<=rad;a++)for(int b=-rad;b<=rad;b++){
                if(a==0&&b==0&&y<height-2)continue;
                if(Math.abs(a)+Math.abs(b)>rad+((y%2==0)?1:0))continue;
                if(!get(x+a,y,z+b).isAir())continue;
                put(x+a,y,z+b,leaf);
                if((hash(x+a,y,z+b)%2==0||rad==0)&&get(x+a,y+1,z+b).isAir())snow(x+a,y+1,z+b,2);
            }
        }
    }
    private void eastExit(){
        // Level, three-wide breach, shallow scalloped arch with broken outer stones.
        for(int z=3;z<=5;z++){
            column(17,z,0,z==4?5:3,AIR);
            put(17,-1,z,POLISHED_ANDESITE);
            if(z!=4)slab(17,4,z,STONE_BRICK_SLAB,true);
        }
        for(int x=18;x<=20;x++){
            for(int z=3;z<=6;z++) {
                pier(x,z,-3,-1);
                put(x,-1,z,hash(x,8,z)%3==0?STONE_BRICKS:POLISHED_TUFF);
            }
            pier(x,7,-3,-2);
            slab(x,-1,7,STONE_BRICK_SLAB,false);
            pier(x,8,-3,-2);
            put(x,-2,8,STONE_BRICKS);
            slab(x,-2,9,STONE_BRICK_SLAB,false);
            pier(x,2,-3,0);
            slab(x,1,2,TUFF_BRICK_SLAB,false);
        }
        for(int z=2;z<=10;z++){
            int high=z<=6?0:(z<=8?-1:-2);
            pier(21,z,-3,high);
            if(z==2||z==6||z==10){
                put(21,high+1,z,CHISELED_TUFF_BRICKS);
                if(z!=2)put(21,high+2,z,LANTERN);
                else snow(21,high+2,z,2);
            } else slab(21,high+1,z,TUFF_BRICK_SLAB,false);
        }
        // A blue lantern suspended clear of both approach and retreat.
        column(20,2,1,4,STRIPPED_DARK_OAK_LOG);
        timber(20,4,3,STRIPPED_SPRUCE_LOG,Direction.Axis.Z);
        timber(20,4,4,STRIPPED_SPRUCE_LOG,Direction.Axis.Z);
        put(20,3,3,CHAIN);
        put(20,2,3,LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,12));
        snow(20,5,3,2);
        snow(20,5,4,2);
    }

    private void roof(){
        // Snow-shedding eaves. Slender glass high in the broken skylight keeps falling
        // snow from covering the compass roses and the dodge strips.
        for(int z=-2;z<=16;z++){
            for(int a=0;a<8;a++){
                int y=8+a/2;
                for(int side:new int[]{-1,1}){
                    int x=side<0?-2+a:18-a;
                    if(a>=4&&z>0&&z<14&&a>3+hash(z,0,side)%4) continue;
                    if(!get(x,y,z).isAir()&&!get(x,y,z).is(SNOW))continue;
                    timber(x,y,z,(a%2==0)?DARK_OAK_LOG:STRIPPED_DARK_OAK_LOG,Direction.Axis.Z);
                    if(get(x,y+1,z).isAir())snow(x,y+1,z,1+hash(x,y,z)%4);
                }
            }
        }
        for(int z:new int[]{0,14}){
            for(int x=0;x<=16;x++){
                int y=8+Math.min(x,16-x)/2;
                timber(x,y,z,SPRUCE_LOG,Direction.Axis.X);
                if(get(x,y+1,z).isAir())snow(x,y+1,z,2);
            }
        }
        for(int x=0;x<=16;x++)for(int z=0;z<=14;z++){
            boolean covered=false;
            for(int y=7;y<=13;y++)
                if(!get(x,y,z).isAir()&&!get(x,y,z).is(SNOW)){covered=true;break;}
            if(!covered)put(x,11,z,GLASS);
        }
        // One broken ridge carries the weathered crest on the road side.
        for(int z=12;z<=16;z++){
            timber(8,12,z,STRIPPED_SPRUCE_LOG,Direction.Axis.Z);
            snow(8,13,z,2);
        }
        for(int y=7;y<=11;y++){
            int radius=11-y;
            for(int x=8-radius;x<=8+radius;x++){
                if(x==8&&y<=9) put(x,y,15,RED_TERRACOTTA);
                else if(x==8-radius||x==8+radius) put(x,y,15,STRIPPED_DARK_OAK_LOG);
                else put(x,y,15,TUFF_BRICKS);
            }
        }
    }

    private void gallery(){
        // Cantilevered. No rail, fence, light or post can snag a player on the floor.
        for(int z=3;z<=11;z++)for(int x=0;x<=2;x++) {
            boolean joist=z==3||z==7||z==11;
            slab(x,3,z,joist?DARK_OAK_SLAB:SPRUCE_SLAB,true);
            if(joist)timber(x,4,z,STRIPPED_DARK_OAK_LOG,Direction.Axis.X);
            else if(x==2)timber(x,4,z,STRIPPED_SPRUCE_LOG,Direction.Axis.Z);
            else put(x,4,z,SPRUCE_PLANKS);
        }
        for(int z:new int[]{3,7,11}){
            column(-1,z,0,5,STRIPPED_DARK_OAK_LOG);
            put(-1,0,z,CHISELED_TUFF_BRICKS);
            timber(0,5,z,SPRUCE_LOG,Direction.Axis.X);
            slab(1,5,z,DARK_OAK_SLAB,false);
        }
        for(int z:new int[]{4,10}){
            put(-1,1,z,POLISHED_ANDESITE);
            put(-1,2,z,LANTERN);
            put(-2,2,z,TUFF_BRICKS);
        }
    }

    private void beams(){
        for(int z:new int[]{5,9}){
            for(int x=3;x<=16;x++){
                slab(x,4,z,DARK_OAK_SLAB,true);
                slab(x,5,z,DARK_OAK_SLAB,false);
            }
            for(int x:new int[]{2,16}) {
                timber(x,5,z,STRIPPED_DARK_OAK_LOG,Direction.Axis.X);
                column(x,z,6,7,SPRUCE_LOG);
            }
            // Upper braces transmit their load to the walls, leaving both side lanes clear.
            for(int x:new int[]{3,15})put(x,6,z,STRIPPED_SPRUCE_LOG);
        }
    }

    private void details(){
        for(int x:new int[]{3,13}){
            put(x,1,-1,POLISHED_ANDESITE);put(x,2,-1,LANTERN);put(x,2,-2,TUFF_BRICKS);
        }
        for(int z:new int[]{2,6}){
            put(17,1,z,POLISHED_ANDESITE); put(17,2,z,LANTERN);
        }
        // Gold compass and faded red pennant inlaid into the north gable.
        for(int x=7;x<=9;x++){
            for(int y=3;y<=7;y++)put(x,y,-1,RED_TERRACOTTA);
            put(x,2+(x==8?0:1),-1,RED_TERRACOTTA);
        }
        for(int x=6;x<=10;x++)timber(x,8,-1,STRIPPED_SPRUCE_LOG,Direction.Axis.X);
        for(int z:new int[]{1,13}){
            for(int x:new int[]{2,14}){
                put(x,6,z,CHAIN);
                put(x,5,z,LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
                if(get(x,7,z).isAir())timber(x,7,z,STRIPPED_SPRUCE_LOG,Direction.Axis.X);
            }
        }
    }


    private static double floorHeight(int x,int z){
        if(x>=0&&x<=16&&z>=0&&z<=14)return 0;
        if(x>=7&&x<=9&&z>=15&&z<=22)return Math.max(-2,(15-z)*.5);
        if(x>=17&&x<=20&&z>=3&&z<=5)return 0;
        if(x>=18&&x<=20&&z>=6&&z<=21)return Math.max(-2,(6-z)*.5);
        if(x>=10&&x<=17&&z>=19&&z<=21)return -2;
        return Double.NaN;
    }
    private void checkDrawing(){
        for(int x=X_MIN;x<=X_MAX;x++) for(int z=Z_MIN;z<=Z_MAX;z++) {
            double foot=floorHeight(x,z);
            if(!Double.isFinite(foot))continue;
            int base=(int)Math.ceil(foot)-1;
            BlockState ground=get(x,base,z);
            if(ground.isAir() || (foot%1!=0 && (!ground.hasProperty(SlabBlock.TYPE)
                    ||ground.getValue(SlabBlock.TYPE)!=SlabType.BOTTOM)))
                throw new IllegalStateException("Blue Watch floor "+x+","+z);
            for(int y=base+1;y<base+4;y++)
                if(!get(x,y,z).isAir()&&!get(x,y,z).is(LIGHT))
                    throw new IllegalStateException("Blue Watch route blocked "+x+","+y+","+z);
        }
    }

    /** Inspect actual block shapes after placement, not just the blueprint.
     * Checks every interior column, all three approach lanes and both egress routes. */
    public static void verify(ServerLevel world, BlockPos o){
        int count=0;
        for(int x=X_MIN;x<=X_MAX;x++) for(int z=Z_MIN;z<=Z_MAX;z++) {
            double foot=floorHeight(x,z);
            if(!Double.isFinite(foot))continue;
            int base=(int)Math.ceil(foot)-1;
            BlockPos p=o.offset(x,base,z);
            var shape=world.getBlockState(p).getCollisionShape(world,p);
            if(shape.isEmpty()||Math.abs(base+shape.max(Direction.Axis.Y)-foot)>.0001)
                throw new IllegalStateException("Blue Watch ground missing at "+p.toShortString());
            double ceiling=(x>=0&&x<=16&&z>=0&&z<=14)?(x<3&&z>=3&&z<=11?3.5:4.5):foot+3;
            for(int y=base+1;y<ceiling;y++){
                p=o.offset(x,y,z);
                shape=world.getBlockState(p).getCollisionShape(world,p);
                if(!shape.isEmpty()&&y+shape.min(Direction.Axis.Y)<ceiling-.0001)
                    throw new IllegalStateException("Blue Watch collision at "+p.toShortString());
            }
            count++;
        }
        System.out.println("BLUE WATCH floor and clearance PASS: "+count+" columns (hall 255, two exits and courtyard)");
    }
}
