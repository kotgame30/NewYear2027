package fw.market;

import java.util.Set;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.core.Direction.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;

/** Optional first edition of the winter settlement. The stakes, tables and
 * sight lines are in the same local coordinates as the original quest hooks.
 * No biome scans, terrain sculpting outside the declared volume or entity loot. */
final class NorthHouses {
    static final String VERSION="north1";
    static Set<String> ids(){return Set.of("beaver","sable","crow","yeti","walrus","grinch");}
    static SitePlan make(SitePlan plan){
        var b=new NorthHouses(plan);
        switch(plan.id){
            case "beaver" -> b.windingHouse();
            case "sable" -> b.attic();
            case "crow" -> b.archive();
            case "yeti" -> b.boiler();
            case "walrus" -> b.dock(false);
            case "grinch" -> b.post();
            default -> throw new IllegalArgumentException(plan.id);
        }
        for(var pos:plan.cells.keySet())if(!plan.bounds.has(pos))
            throw new IllegalStateException(plan.id+" outside model: "+pos);
        return plan;
    }
    private final SitePlan h;
    private static final Block PINE=STRIPPED_SPRUCE_LOG,DARK=STRIPPED_DARK_OAK_LOG,
        IRON=POLISHED_DEEPSLATE,SLATE=DEEPSLATE_TILES,BRICK=DEEPSLATE_BRICKS,
        GREEN=WAXED_WEATHERED_CUT_COPPER,RUST=WAXED_EXPOSED_CUT_COPPER;
    private NorthHouses(SitePlan model){h=model;}
    // Offsets are measured in the room's own axes, before turning the house.
    // Leave the native encounter tags and the original v1 sites untouched.
    private void chair(double x,double y,double z){
        var actor=h.actors.getFirst();
        h.actors.set(0,new SitePlan.Socket(actor.type(),actor.uuid(),actor.name(),x,y,z,actor.yaw()));
    }
    private void b(int x,int y,int z,Block block){h.put(x,y,z,block);}
    private void s(int x,int y,int z,BlockState value){h.put(x,y,z,value);}
    private void top(int x,int y,int z,Block slab){
        s(x,y,z,slab.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP));
    }
    private void stair(int x,int y,int z,Block kind,Direction d,boolean inverted){
        s(x,y,z,kind.defaultBlockState().setValue(StairBlock.FACING,d)
            .setValue(StairBlock.HALF,inverted?Half.TOP:Half.BOTTOM));
    }
    private void pillar(int x,int y,int z,int end,Block kind){
        for(int i=y;i<=end;i++)b(x,i,z,kind);
    }
    private void across(int x,int last,int y,int z,Block kind){
        var q=kind.defaultBlockState();if(kind instanceof RotatedPillarBlock)q=q.setValue(RotatedPillarBlock.AXIS,Axis.X);
        for(int i=x;i<=last;i++)s(i,y,z,q);
    }
    private void along(int x,int y,int z,int end,Block kind){
        var q=kind.defaultBlockState();if(kind instanceof RotatedPillarBlock)q=q.setValue(RotatedPillarBlock.AXIS,Axis.Z);
        for(int j=z;j<=end;j++)s(x,y,j,q);
    }
    private void span(int x,int z,int last,int end,int y,Block kind){
        for(int i=x;i<=last;i++)for(int j=z;j<=end;j++)b(i,y,j,kind);
    }
    private void snow(int x,int y,int z,int depth){
        s(x,y,z,SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,depth));
    }
    private void hanging(int x,int y,int z,int links){
        for(int i=1;i<=links;i++)b(x,y-i,z,CHAIN);
        s(x,y-1-links,z,LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
    }
    private void doubleDoor(int x,int y,int z,Block door,Direction facing){
        int dl=facing==NORTH?-1:1;
        for(int i=0;i<2;i++){
            int u=x+dl*i;
            var state=door.defaultBlockState().setValue(DoorBlock.FACING,facing)
                .setValue(DoorBlock.HINGE,i==0?DoorHingeSide.RIGHT:DoorHingeSide.LEFT);
            s(u,y,z,state);
            s(u,y+1,z,state.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
            h.key(u,y,z);h.key(u,y+1,z);
        }
    }
    private void beam(int x,int y,int z,int top){
        b(x,y,z,BRICK);
        pillar(x,y+1,z,top-1,PINE);
        b(x,top,z,DARK);
    }
    private void bollard(int x,int y,int z){
        b(x,y,z,BRICK);b(x,y+1,z,LANTERN);
    }
    private static int n(int x,int z){return Math.floorMod(x*37+z*13+z*x*11,17);}
    /** North-facing forwarding shed. A low dray may pass straight through
     * the loading arch. The covered stair and the side door stay clear even
     * when another visitor is standing at the hatch. */
    private void post(){
        h.area(-10,-1,-10,10,16,10);h.access.clear();
        // Keep the original cart and both real light anchors.
        Block REDWOOD=STRIPPED_MANGROVE_LOG,MAROON=RED_TERRACOTTA;
        for(int x=-8;x<=8;x++)for(int z=-7;z<=7;z++){
            int r=n(x,z);
            boolean dock=z< -4||z==7||Math.abs(x)==8;
            b(x,-1,z,dock?((Math.abs(x)==8||z==-7||z==7)?DARK_OAK_PLANKS:r<3?POLISHED_ANDESITE:STONE_BRICKS):
                (x==-3||x==4||z==-4||z==5?DARK_OAK_PLANKS:r==1?STRIPPED_OAK_WOOD:SPRUCE_PLANKS));
        }
        for(int x=-2;x<=2;x++){
            h.step(x,-1,-8,SOUTH);h.approach(x,-1,-9);
        }
        for(int x:new int[]{-7,-6,5,6})h.step(x,-1,-8,SOUTH);
        for(int x:new int[]{-6,-5})h.step(x,-1,8,NORTH);
        h.approach(-5,-1,9);
        for(int u:new int[]{-7,-3,3,7})for(int z:new int[]{-5,6}){
            beam(u,0,z,6);
            b(u,1,z,IRON);b(u,5,z,REDWOOD);
        }
        // Tall double-height posts, red ceramic infills, copper shutters.
        for(int x=-6;x<=6;x++){
            if(x!=-3&&x!=3){
                int y=Math.abs(x)<=2?4:0;
                for(int j=y;j<=5;j++){
                    boolean pane=y==0&&j>=1&&j<=3;
                    b(x,j,-5,pane?BARRIER:(j==0?BRICK:j==4?GREEN:MAROON));
                }
                for(int j=0;j<=5;j++){
                    boolean pane=j>=2&&j<=4&&x>=-2&&x<=2;
                    b(x,j,6,pane?GLASS:j==0?BRICK:j==1?REDWOOD:MAROON);
                }
            }
        }
        // 5 m wide passage, with the shoulders of an arch.
        across(-3,3,4,-5,DARK);across(-3,3,5,-5,GREEN);
        stair(-2,3,-5,DARK_OAK_STAIRS,WEST,true);
        stair(2,3,-5,DARK_OAK_STAIRS,EAST,true);
        for(int x:new int[]{-7,7}){
            for(int z=-4;z<=5;z++){
                if(z==-2||z==2)beam(x,0,z,6);
                else for(int y=0;y<6;y++){
                    boolean pane=y>=2&&y<=4&&z<2;
                    b(x,y,z,pane?GLASS:y==0?BRICK:y==1?REDWOOD:MAROON);
                }
            }
            along(x,5,-5,6,DARK);
        }
        b(-5,2,6,DARK);b(-6,2,6,DARK);
        doubleDoor(-6,0,6,SPRUCE_DOOR,SOUTH);
        for(int z:new int[]{-5,6})across(-7,7,6,z,DARK);
        // Hipped workshop roof with a long raised glass lantern on the ridge.
        // Stepped returns and a heavy snow cap on the north cornice.
        for(int x=-8;x<=8;x++)for(int z=-6;z<=7;z++){
            int lane=Math.min(8-Math.abs(x),Math.min(z+6,7-z));
            if(lane>=4)continue;
            int y=lane==0?6:lane==1?7:lane==2?9:10;
            if(lane==2)b(x,y-1,z,GREEN);
            if(lane==1)b(x,y-1,z,DARK);
            boolean eave=lane==0;
            b(x,y,z,eave?DARK:lane==2?GREEN:z%3==0?DEEPSLATE_TILES:DEEPSLATE_BRICKS);
            snow(x,y+1,z,n(x,z)%4+1);
            if(eave&&Math.abs(z)>=6&&x%3==0)b(x,y-1,z,REDWOOD);
        }
        for(int x=-4;x<=4;x++)for(int z=-2;z<=3;z++){
            boolean shell=Math.abs(x)==4||z==-2||z==3;
            if(shell){
                b(x,10,z,DARK);
                for(int y=11;y<=12;y++)b(x,y,z,x%4==0||z==1?REDWOOD:OCHRE_FROGLIGHT);
            }
            int top=13+Math.min(1,Math.min(4-Math.abs(x),Math.min(z+2,3-z)));
            b(x,top,z,top==13?GREEN:WAXED_OXIDIZED_CUT_COPPER);
            snow(x,top+1,z,2+n(x,z)%3);
        }
        for(int z:new int[]{-4,0,4}){
            across(-6,6,6,z,PINE);
            for(int x:new int[]{-6,6})stair(x,5,z,SPRUCE_STAIRS,x<0?WEST:EAST,true);
        }
        // A book of numbered bins, padded parcel runners and a desk hatch.
        for(int z=2;z<=4;z++)for(int x:new int[]{-6,6}){
            b(x,0,z,DARK_OAK_PLANKS);pillar(x,1,z,4,BARRIER);b(x,5,z,PINE);
        }
        for(int x=-2;x<=4;x++){
            b(x,0,5,DARK_OAK_PLANKS);b(x,1,5,BARRIER);
            if(x>=0)b(x,2,5,BARRIER);
        }
        for(int x=2;x<=3;x++){
            b(x,0,0,DARK_OAK_PLANKS);b(x,1,0,BARRIER);
            h.key(x,-1,-2);h.key(x,0,0);h.key(x,1,0);
        }
        pillar(4,0,0,4,REDWOOD);
        across(2,4,3,0,DARK);h.lamp(3,2,0);
        // No real containers for freight props. The upper gallery carries
        // a swinging overhead runner, visible from the entrance and the rear.
        for(int z=-2;z<=0;z++){
            b(-6,0,z,DARK_OAK_PLANKS);b(-5,0,z,DARK_OAK_PLANKS);
            if(z<0)b(-6,1,z,BARRIER);
        }
        for(int x:new int[]{-6,-5,5,6}){
            b(x,0,-4,DARK_OAK_PLANKS);
            b(x,1,-4,BARRIER);
        }
        // Side office. A projecting window and a lower roof make one end
        // asymmetrical. There is a dedicated walk around the high counter.
        for(int z=-4;z<=2;z++){
            for(int x=8;x<=9;x++){
                b(x,-1,z,BRICK);b(x,0,z,REDWOOD);
                for(int y=1;y<=3;y++)b(x,y,z,z==-4||z==2?(x==9?DARK:GLASS):x==9?GLASS:BARRIER);
                b(x,4,z,GREEN);snow(x,5,z,n(x,z)%3+1);
            }
            b(8,5,z,GREEN);snow(8,6,z,2);
            if(z>-4&&z<2){
                b(7,0,z,DARK_OAK_PLANKS);
                for(int y=1;y<=3;y++)b(7,y,z,BARRIER);
            }
        }
        // Heavy cantilevered awning, lit by suspended iron lamps.
        for(int x=-3;x<=3;x++){
            along(x,4,-8,-6,DARK_OAK_PLANKS);
            b(x,4,-8,Math.abs(x)%2==0?MAROON:WHITE_TERRACOTTA);
            for(int z=-8;z<=-7;z++)snow(x,5,z,1+n(x,z)%3);
        }
        for(int x:new int[]{-3,3}){
            beam(x,0,-7,4);b(x,3,-7,REDWOOD);
            b(x,1,-7,IRON);hanging(x,4,-8,0);
        }
        for(int x:new int[]{-7,7}){
            bollard(x,0,-6);
            for(int z:new int[]{-3,3})hanging(x/2,6,z,1);
        }
        hanging(0,6,4,1);hanging(0,6,-3,1);
        h.lamp(1,3,-7);h.lamp(-5,3,-4);h.lamp(5,3,-4);h.lamp(8,2,0);
        h.key(0,-1,-2);h.key(1,-1,-2);
        // Parcel sled on the west, counterweight cabinet on the east.
        for(int x:new int[]{-6,-5,-4,4,5,6})b(x,0,-6,BARRIER);
        for(int z=-1;z<=3;z++)for(int x:new int[]{-8,-9}){
            b(x,-1,z,ANDESITE);b(x,0,z,BARRIER);
        }
    }
    // A separate revision keeps existing north1 builds verifiable in place.
    // Older towers retain their exact undo fingerprint. New landings are joined
    // in the template, before rotation, even when placed with neighbour updates off.
    static final String ARCHIVE="north-archive";
    static SitePlan tower(SitePlan base){
        make(base);
        for(int x=-1;x<=1;x++){
            base.put(x,4,-1,DARK_OAK_FENCE.defaultBlockState()
                .setValue(FenceBlock.WEST,x>-1).setValue(FenceBlock.EAST,x<1));
        }
        // Tall newels sit on the inside of the flights. Leave both stair lanes free.
        for(int i=0;i<3;i++){
            int z=2-i;
            for(int y=0;y<=i;y++)base.put(1,y,z,DARK);
        }
        base.put(-1,4,0,DARK);
        base.put(-1,5,0,DARK_OAK_FENCE);
        base.put(-1,5,1,DARK);
        base.put(-1,6,1,DARK_OAK_FENCE);
        base.put(-1,6,2,DARK);
        for(int z=-3;z<=1;z++)if(z!=-2)
            base.put(-1,8,z,DARK_OAK_FENCE.defaultBlockState()
                .setValue(FenceBlock.NORTH,true).setValue(FenceBlock.SOUTH,z<1));
        for(int x=-3;x<=-2;x++)
            base.put(x,8,-4,DARK_OAK_FENCE.defaultBlockState()
                .setValue(FenceBlock.WEST,true).setValue(FenceBlock.EAST,true));
        return base;
    }
    static final String LOOM="north-loom";
    static SitePlan seamstress(SitePlan base){
        make(base);
        base.put(-4,1,-1,BARRIER);base.put(-4,1,0,BARRIER);
        return base;
    }
    static final String HOIST="north-hoist";
    static SitePlan hoist(SitePlan base){
        var b=new NorthHouses(make(base));
        b.revetment();
        for(var p:base.cells.keySet())if(!base.bounds.has(p))
            throw new IllegalStateException("Bank outside beaver template "+p);
        return base;
    }
    private void revetment(){
        // The original three quest lanes, the spider sockets and the keyed
        // chests end at |x|=9 and z=-15. Never cut into their full outer wall.
        for(int side:new int[]{-1,1}){
            int x=11*side,stanchion=12*side,toe=13*side;
            Direction face=side<0?EAST:WEST;
            for(int z=-18;z<=0;z++){
                int bay=Math.floorMod(z+17,4);
                boolean strut=z>=-17&&z<=-1&&bay==0;
                boolean turbine=z>=-12&&z<=-10;
                boolean stove=z>=-8&&z<=-6;
                pillar(x,-3,z,5,z==-18||z==0?BRICK:strut?DARK:SPRUCE_PLANKS);
                b(x,-3,z,IRON);b(x,-2,z,BRICK);b(x,4,z,PINE);
                if(!strut&&z>-17&&z< -1){
                    b(x,3,z,BRICK);
                    if(turbine)pillar(x,0,z,2,SLATE);
                    else if(stove){
                        b(x,0,z,RUST);b(x,1,z,OCHRE_FROGLIGHT);b(x,2,z,DARK);
                    }else{
                        b(x,0,z,BRICK);b(x,1,z,bay==2?OCHRE_FROGLIGHT:RUST);
                        b(x,2,z,DARK);
                    }
                }
                // The sloping shoes stay within the foundations. A horse and
                // a pedestrian can pass outside the cleared edge of the bay.
                if(strut){
                    pillar(stanchion,-3,z,-2,IRON);
                    pillar(stanchion,-1,z,4,DARK);
                    b(stanchion,0,z,RUST);b(stanchion,3,z,GREEN);
                    b(toe,-3,z,BRICK);
                    stair(toe,-2,z,DEEPSLATE_BRICK_STAIRS,face,false);
                    stair(toe,3,z,SPRUCE_STAIRS,face,true);
                }else if(z==-18||z==0){
                    pillar(stanchion,-3,z,4,SLATE);b(stanchion,1,z,GREEN);
                }else{
                    b(stanchion,-3,z,IRON);
                    b(stanchion,-2,z,stove?DARK:BRICK);
                    if(stove)along(stanchion,-1,z,z,SPRUCE_LOG);
                    snow(stanchion,stove?0:-1,z,1+n(z,x)%4);
                }
                along(stanchion,4,z,z,DARK);
                b(toe,4,z,GREEN);
                snow(toe,5,z,1+n(x,z)%5);
                b(stanchion,5,z,n(x,z)%5==0?TUFF:ANDESITE);
                if(strut||n(z,side)>8)b(stanchion,6,z,SNOW_BLOCK);
                else snow(stanchion,6,z,3+n(x,z)%5);
            }
            // A short apron turns the corner from the stone bank to the hall.
            along(12*side,-2,1,6,BRICK);
            along(12*side,-3,1,6,IRON);
            along(11*side,-2,1,6,BRICK);
        }
        // Lake side. Two stepped retaining piers and a gallery of narrow
        // illuminated slits make the back legible from a boat on the ice.
        for(int x=-11;x<=11;x++){
            int u=Math.abs(x);
            boolean end=u==11, col=u%5==0;
            pillar(x,-3,-18,6,end||col?BRICK:POLISHED_ANDESITE);
            b(x,-3,-18,SLATE);b(x,-1,-18,BRICK);
            if(!col&&!end){
                b(x,1,-18,DARK);
                b(x,2,-18,u%5==2||u%5==3?OCHRE_FROGLIGHT:TINTED_GLASS);
                b(x,3,-18,DARK);
                if(u%5==1||u%5==4){
                    b(x,0,-18,STONE_BRICKS);
                    b(x,4,-18,STONE_BRICKS);
                }
            }else{
                b(x,0,-18,RUST);b(x,3,-18,RUST);
                b(x,5,-18,POLISHED_DEEPSLATE);
            }
            b(x,6,-18,GREEN);snow(x,7,-18,1+n(x,-18)%4);
        }
        // Two frost-bitten outcrops behind the hoist. Shape both ridges at
        // once so the snow sits on a continuous mass, never on a hidden slab.
        for(int x=-11;x<=11;x++)for(int z=-17;z<=-5;z++){
            double west=6.9-Math.hypot((x+4.8)*.72,(z+10.2)*.94);
            double east=4.4-Math.hypot((x-5.7)*.78,(z+7.5)*.81);
            int k=n(x-17,z),high=6+Math.max(0,(int)Math.floor(Math.max(west,east)+k*.084-.65));
            high=Math.min(high,11);
            if(z>=-8&&x>=-2&&x<=8)high=Math.min(high,8);
            if(z== -5)high=Math.min(high,8);
            if(Math.abs(x)==11)high=Math.min(high,7);
            for(int y=6;y<=high;y++){
                int f=n(x+y*3,z-y);
                b(x,y,z,f==3?DEEPSLATE:f<=6?TUFF:f<13?ANDESITE:STONE);
            }
            if(k!=3&&k!=13&&high>=7)b(x,high,z,SNOW_BLOCK);
            snow(x,high+1,z,1+n(z,x)%7);
        }
        // Unmanned cable terminal. The running ropes are drawn from the
        // winding-house shaft into the open throat of the return tower.
        for(int x=2;x<=8;x++)for(int z=-15;z<=-9;z++){
            for(int y=6;y<=14;y++)b(x,y,z,AIR);
            pillar(x,6,z,7,BRICK);b(x,8,z,DARK);
            if(x==2||x==8||z==-15||z==-9){
                boolean corner=(x==2||x==8)&&(z==-15||z==-9);
                pillar(x,9,z,10,corner?PINE:SPRUCE_PLANKS);
                if(!corner){
                    b(x,9,z,z==-9?SLATE:OCHRE_FROGLIGHT);
                    b(x,10,z,z==-9?SLATE:GRAY_STAINED_GLASS);
                }
                b(x,11,z,DARK);
            }
        }
        for(int z=-16;z<=-8;z++){
            int y=11+Math.max(0,3-Math.abs(z+12));
            if(y==14)y=13;
            for(int x=1;x<=9;x++){
                if(z<=-9&&z>=-15&&(x==2||x==8))pillar(x,11,z,y-1,PINE);
                b(x,y,z,z==-12||z==-16||z==-8?GREEN:SLATE);
                if(z==-12||y==13)snow(x,y+1,z,3+n(x,z)%5);
                else stair(x,y+1,z,QUARTZ_STAIRS,z<-12?SOUTH:NORTH,false);
            }
        }
        for(int x:new int[]{1,9}){
            b(x,10,-10,DARK);
            b(x,10,-14,DARK);
            for(int z:new int[]{-10,-14})hanging(x,10,z,0);
        }
        for(int x:new int[]{2,8})b(x,9,-9,GREEN);
        h.lamp(5,10,-8);
    }

    private void windingHouse(){
        h.area(-13,-3,-18,13,14,13);
        h.access.clear();
        // Keep the entire tunnel puzzle including the keyed chests and doors.
        // Widen the landing in front of it. One extra block beside the operator
        // is the difference between a normal talk distance and a step down.
        for(int x=-12;x<=12;x++){
            for(int z=1;z<=9;z++){
                pillar(x,-3,z,-2,STONE);
                int r=n(x,z);
                boolean rim=Math.abs(x)>=11||z>=8;
                b(x,-1,z,rim?(r<3?POLISHED_ANDESITE:STONE_BRICKS):
                    Math.abs(x-3)<=2&&z>=3&&z<=7?SPRUCE_PLANKS:r<3?GRAVEL:r>13?POLISHED_ANDESITE:ANDESITE);
            }
            for(int z=10;z<=12;z++){
                int y=9-z;
                pillar(x,-3,z,y-1,STONE);
                boolean steps=x>=-9&&x<=-5||x>=-1&&x<=1||x>=3&&x<=7;
                if(steps){
                    stair(x,y,z,Math.abs(x)<=1?SPRUCE_STAIRS:STONE_BRICK_STAIRS,NORTH,false);
                }else{
                    int top=y+(x==-3||x==2||x==8||x==-10?1:0);
                    b(x,y,z,BRICK);
                    if(top==y+1)b(x,top,z,z==10?PINE:IRON);
                    else if(z==10&&Math.abs(x)>8)b(x,y+1,z,PINE);
                    else snow(x,y+1,z,n(x,z)%4+2);
                }
            }
        }
        for(int x:new int[]{-10,-3,2,8}){
            b(x,-1,12,LANTERN);b(x,1,10,GREEN);
        }
        // Curbs and buffers at the lower end of each narrow-gauge track.
        for(int x:new int[]{-7,0,7}){
            for(int i=-2;i<=2;i++)b(x+i,4,1,i==0?PINE:DARK);
            for(int d:new int[]{-1,1})b(x+2*d,3,1,DARK);
        }
        for(int x:new int[]{-7,0,5,7})h.approach(x,-3,13);
        for(int x:new int[]{-10,10}){
            b(x,0,5,AIR);b(x,1,5,AIR);
            for(int z=1;z<=7;z++){
                pillar(x,0,z,2,z==1||z==7?DARK:z==4?PINE:z%2==0?GLASS:SPRUCE_PLANKS);
                if(z!=1&&z!=4&&z!=7)b(x,0,z,BRICK);
                b(x,3,z,SPRUCE_PLANKS);
            }
            along(x,4,0,8,DARK);
            for(int z:new int[]{1,4,8})beam(x,0,z,4);
        }
        for(int x:new int[]{-10,-3,9}){
            if(x!=-10)beam(x,0,8,4);
            for(int d:new int[]{-1,1})
                stair(x+d,3,8,DARK_OAK_STAIRS,d<0?EAST:WEST,true);
        }
        for(int z:new int[]{2,5,8}){
            across(-11,11,4,z,DARK);
            for(int x:new int[]{-10,-3,3,10})b(x,4,z,PINE);
        }
        // Glazed skylights in the south slope, copper flashing and snow cornices.
        for(int z=-1;z<=9;z++){
            int y=5+Math.floorDiv(9-z,4);
            for(int x=-11;x<=11;x++){
                int u=n(x,z);
                Block roof=z==9||Math.abs(x)==11?GREEN:z==5||z==1?DARK:u==7?SPRUCE_PLANKS:DARK_OAK_PLANKS;
                if(z==4&&Math.abs(x)%7<2)roof=LIGHT_BLUE_STAINED_GLASS;
                b(x,y,z,roof);
                if(z!=1&&z!=4&&z!=5&&z!=9&&Math.abs(x)<11)snow(x,y+1,z,u%4+1);
                if(z==9)snow(x,y+1,z,2+u%3);
            }
            if(y>5)for(int x:new int[]{-10,10})pillar(x,5,z,y-1,DARK_OAK_PLANKS);
            if(z==5||z==1)across(-11,11,y+1,z,GREEN);
        }
        for(int x:new int[]{-7,0,7})hanging(x,4,8,0);
        h.lamp(4,3,7);
        // Pulley tower set back under a broken ridge, seen from the road.
        for(int x=-6;x<=0;x++){
            int ridge=9+(3-Math.abs(x+3));
            for(int z=-3;z<=3;z++){
                if(z==-3||z==3||x==-6||x==0){
                    pillar(x,7,z,ridge,SPRUCE_PLANKS);
                    if(z==3&&x>=-5&&x<=-1){
                        b(x,8,z,x==-3?DARK:GRAY_STAINED_GLASS);
                        b(x,9,z,x==-3?DARK:GRAY_STAINED_GLASS);
                    }
                }
            }
        }
        for(int x:new int[]{-6,0})for(int z:new int[]{-3,3})pillar(x,6,z,9,DARK);
        for(int x=-7;x<=1;x++){
            int y=13-Math.abs(x+3);
            for(int z=-4;z<=4;z++){
                b(x,y,z,x==-3?GREEN:SLATE);
                if(x==-3)snow(x,y+1,z,5);
                else stair(x,y+1,z,QUARTZ_STAIRS,x<-3?EAST:WEST,false);
            }
            b(x,y-1,4,PINE);
        }
        for(int x=5;x<=6;x++){
            pillar(x,7,-2,10,BRICK);b(x,11,-2,WAXED_EXPOSED_CUT_COPPER_SLAB);
            b(x,9,-2,GREEN);
        }
        // Protected display casing. No native Create mechanism exists to pick up.
        span(-5,4,-3,4,0,IRON);b(-3,0,3,AIR);
        for(int i=-5;i<=-3;i++){pillar(i,1,4,2,BARRIER);top(i,3,4,DARK_OAK_SLAB);}
        h.lamp(-4,2,5);
        for(int x:new int[]{-11,11}){
            b(x,-1,10,PINE);b(x,0,10,SPRUCE_SLAB);
            for(int z=1;z<=9;z++)if(z!=3&&z!=7)snow(x+(x<0?-1:1),0,z,n(x,z)%5+2);
        }
        // A shallow coal bin and timber rack face the two outer flights.
        for(int x=9;x<=11;x++){
            b(x,0,9,DARK);b(x,0,10,PINE);
            if(x!=9){b(x,1,9,COAL_BLOCK);snow(x,2,9,1);}
            b(x,0,10,PINE);
            if(x==9)b(x,1,10,SPRUCE_SLAB);
        }
        for(int z=6;z<=9;z++){b(-11,0,z,BRICK);b(-12,0,z,BRICK);}
        for(int x:new int[]{-12,-11}){
            along(x,1,6,9,SPRUCE_LOG);
            if(x==-11)along(x,2,6,9,PINE);
            for(int z=6;z<=9;z++)snow(x,x==-11?3:2,z,n(x,z)%4+1);
        }
        // A pair of lit hoist chains brings the upper wheel into the twilight.
        h.lamp(-3,9,4);h.lamp(-3,9,5);h.lamp(1,4,10);
        for(int x:new int[]{-3,-2,-1})b(x,8,3,OCHRE_FROGLIGHT);
        // A shelf and two wood cribs keep the original three paths distinct.
        for(int x:new int[]{-9,9}){
            for(int z:new int[]{2,3,4}){
                b(x,0,z,z==2?PINE:SPRUCE_PLANKS);
                if(x==-9)b(x,1,z,z==3?BARRIER:DARK_OAK_SLAB);
            }
        }
    }

    private void attic(){
        h.cells.clear();h.access.clear();h.core.clear();
        h.area(-7,-1,-7,7,12,9);
        h.key(-5,-1,-5);h.approach(0,-1,9);h.approach(1,-1,9);
        final Block RED=STRIPPED_MANGROVE_LOG,LAPIS=BLUE_TERRACOTTA;
        // A slightly wider skirt on the tailor's side leaves a clear aisle
        // down either side of the cutting table and the shelf walk.
        span(-5,-5,5,4,-1,SPRUCE_PLANKS);
        across(-5,5,-1,-5,BRICK);across(-5,5,-1,4,BRICK);
        for(int x:new int[]{-5,5}){
            along(x,-1,-5,4,BRICK);
            for(int z=-5;z<=4;z++){
                pillar(x,0,z,3,z==-5||z==4||z==0?DARK:MANGROVE_PLANKS);
                if(z==-3||z==-2||z==1||z==2){
                    pillar(x,1,z,2,GLASS);b(x,0,z,RED);b(x,3,z,SPRUCE_PLANKS);
                    top(x+Integer.signum(x),0,z,DARK_OAK_SLAB);
                }
            }
            along(x,4,-6,5,DARK);
        }
        b(-5,-1,-5,IRON);
        for(int z:new int[]{-5,4}){
            for(int x=-4;x<=4;x++){
                pillar(x,0,z,3,x==-1||x==2?DARK:MANGROVE_PLANKS);
                if(z==-5?(x<=-2||x>=2):x<=-2||x>=3){
                    pillar(x,1,z,2,GLASS);
                    b(x,3,z,RED);
                }
            }
            across(-5,5,4,z,DARK);
        }
        doubleDoor(0,0,4,SPRUCE_DOOR,SOUTH);
        across(0,1,2,4,OCHRE_FROGLIGHT);
        across(0,1,3,4,RED);
        // Embroidery bay. Under the faceted glass, forms and spools are meshes.
        for(int x=-4;x<=-2;x++){
            b(x,-1,5,BRICK);
            pillar(x,0,4,2,AIR);
            pillar(x,0,5,2,BARRIER);
            b(x,3,5,MANGROVE_PLANKS);
            b(x,-1,6,BRICK);
            stair(x,3,6,DEEPSLATE_TILE_STAIRS,NORTH,false);
            top(x,4,5,WAXED_EXPOSED_CUT_COPPER_SLAB);
        }
        for(int x:new int[]{-5,-1})pillar(x,0,5,3,DARK);
        for(int x:new int[]{-4,-3,-2})b(x,0,4,BARRIER);
        for(int x:new int[]{-1,2})beam(x,0,6,3);
        span(-1,5,2,7,-1,DARK_OAK_PLANKS);
        for(int x=-1;x<=2;x++)stair(x,-1,8,SPRUCE_STAIRS,NORTH,false);
        for(int x=0;x<=1;x++){
            b(x,-1,6,SPRUCE_PLANKS);b(x,-1,7,SPRUCE_PLANKS);
        }
        for(int x:new int[]{-1,2})bollard(x,0,7);
        for(int x=0;x<=2;x++){top(x,3,5,DARK_OAK_SLAB);top(x,3,6,DARK_OAK_SLAB);}
        hanging(1,3,5,0);
        // Two pitches of a mansard meet at a ridge with a red cap.
        for(int d=-6;d<=6;d++){
            int y=switch(Math.abs(d)){case 6->4;case 5->5;case 4->7;case 3->8;case 2,1->9;default->10;};
            for(int z=-6;z<=5;z++){
                boolean verge=z==-6||z==5;
                if(Math.abs(d)==5)b(d,6,z,verge?DARK:SLATE);
                b(d,y,z,d==0?RUST:verge?DARK:SLATE);
                if(Math.abs(d)==5)continue;
                if(Math.abs(d)==6||Math.abs(d)==2||Math.abs(d)==4)
                    stair(d,y+1,z,QUARTZ_STAIRS,d<0?EAST:WEST,false);
                else snow(d,y+1,z,3+n(d,z)%3);
            }
            if(Math.abs(d)<=4){
                for(int front:new int[]{-5,4}){
                    pillar(d,5,front,y-1,d==-4||d==4||d==0?PINE:LAPIS);
                    if(Math.abs(d)==2)pillar(d,6,front,7,YELLOW_STAINED_GLASS);
                }
            }
        }
        // Overhanging cross-gable around a circular, lit button window.
        for(int x=0;x<=4;x++){
            int y=9-Math.abs(x-2);
            for(int z=3;z<=6;z++){
                if(z==5)pillar(x,5,z,y-1,x==0||x==4?DARK:RED);
                if(z<5&&x>=1&&x<=3)pillar(x,5,z,y-1,AIR);
                b(x,y,z,SLATE);
                if(x==2)snow(x,y+1,z,5);else stair(x,y+1,z,QUARTZ_STAIRS,x<2?EAST:WEST,false);
            }
            if(x>0&&x<4){
                pillar(x,6,5,7,YELLOW_STAINED_GLASS);
                b(x,6,4,OCHRE_FROGLIGHT);
            }
            if(x==0||x==4)b(x,y-1,6,DARK);
        }
        across(0,4,4,5,PINE);
        pillar(3,3,2,11,BRICKS);b(3,3,2,IRON);b(3,8,2,BRICK);b(3,11,2,RUST);
        b(3,12,2,DEEPSLATE_TILE_WALL);
        for(int z:new int[]{-3,1}){
            across(-4,4,4,z,DARK);
            for(int x:new int[]{-3,3})hanging(x,4,z,0);
        }
        // The native bench, seat, stove and shelf are kept at their authored sockets.
        for(int x:new int[]{-2,-1,1,2})b(x,0,-3,BARRIER);
        for(int x:new int[]{-2,-1})pillar(x,1,-5,2,SPRUCE_PLANKS);
        b(3,0,2,BARRIER);b(-4,0,-1,BARRIER);b(-4,0,0,BARRIER);
        for(int z=-3;z<=0;z++)b(4,0,z,DARK_OAK_PLANKS);
        h.lamp(-2,2,-1);h.lamp(-3,2,4);h.lamp(-4,2,0);h.lamp(4,2,-1);h.lamp(3,2,-2);
        for(int x:new int[]{-7,7})for(int z=-4;z<=5;z++)snow(x,-1,z,1+n(x,z)%4);
        for(int x=3;x<=5;x++){
            b(x,-1,5,BRICK);top(x,0,5,DARK_OAK_SLAB);snow(x,1,5,2);
        }
        for(int z=-5;z<=4;z++){
            for(int x:new int[]{-6,6}){
                if(z==-5||z==0||z==4){
                    b(x,-1,z,BRICK);pillar(x,0,z,2,DARK);stair(x,3,z,DARK_OAK_STAIRS,x<0?EAST:WEST,true);
                }else if(z==-4||z==3)snow(x,-1,z,3);
                else if(z==-3||z==-2||z==1||z==2)snow(x,1,z,1+n(x,z)%2);
            }
        }
        for(int i:new int[]{-5,-1,2,5}){
            b(i,-1,-6,BRICK);pillar(i,0,-6,3,DARK);
            b(i,4,-6,RUST);
        }
        across(-5,5,4,-6,DARK);
        for(int i:new int[]{-4,-3,3,4}){
            top(i,0,-6,DARK_OAK_SLAB);snow(i,1,-6,2);
        }
        bollard(5,-1,7);bollard(-5,-1,7);
    }
    // The stone sweating room still has the original four bath seats and
    // quest hearth. Its long east loggia now serves both arrivals from the
    // road and the stoker; the test damper takes up a separate side pocket.
    private void boiler(){
        chair(4.90,0,2.50); // The left heel clears the edge of the bench.
        h.cells.clear();h.access.clear();h.core.clear();
        h.area(-8,-1,-7,13,16,9);
        for(int z=-1;z<=1;z++){
            h.approach(13,-1,z);h.step(12,-1,z,WEST);
        }
        for(int x=5;x<=8;x++){
            h.approach(x,-1,9);h.step(x,-1,8,NORTH);
        }
        for(int z=-5;z<=6;z++)for(int x=-5;x<=10;x++){
            if(x<=-4&&Math.abs(z)>=5||x>=9&&z<=-4)continue;
            int k=n(x,z);
            boolean oak=x<=2&&x>=-3&&z>=-3&&z<=3||x>3&&x<10&&z>-4&&z<5;
            b(x,-1,z,oak?k<3?DARK_OAK_PLANKS:SPRUCE_PLANKS:k<4?IRON:k<9?STONE_BRICKS:TUFF_BRICKS);
        }
        span(3,6,9,7,-1,STONE_BRICKS);
        span(10,-2,11,2,-1,POLISHED_ANDESITE);
        span(6,5,7,7,-1,RUST);
        across(4,11,-1,0,PINE);
        for(int x=-4;x<=3;x++)for(int z=-4;z<=4;z++){
            if(x>-4&&x<3&&z>-4&&z<4)continue;
            int r=n(x,z);
            for(int y=0;y<5;y++){
                boolean corner=(x==-4||x==3)&&(z==-4||z==4);
                Block material=y==0?BRICK:y==4?DARK:corner?POLISHED_TUFF:
                    x==3?SPRUCE_PLANKS:(r+y*5)%11<4?TUFF_BRICKS:STONE_BRICKS;
                b(x,y,z,material);
            }
            if((x==0||x==1||x==-1)&&Math.abs(z)==4){
                pillar(x,2,z,3,GLASS);b(x,1,z,PINE);
            }
            if(x==-4&&z>=0&&z<=2)pillar(x,2,z,3,YELLOW_STAINED_GLASS);
        }
        for(int z=-1;z<=0;z++){
            var gate=SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,EAST)
                .setValue(DoorBlock.HINGE,z==0?DoorHingeSide.RIGHT:DoorHingeSide.LEFT);
            s(3,0,z,gate);s(3,1,z,gate.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
            h.key(3,0,z);h.key(3,1,z);
            b(3,2,z,STRIPPED_DARK_OAK_LOG);b(3,3,z,YELLOW_STAINED_GLASS);
        }
        for(int z:new int[]{-2,1})pillar(3,0,z,4,DARK);
        for(int x=-2;x<=1;x++){b(x,0,3,SPRUCE_SLAB);h.key(x,0,3);}
        for(int z=1;z<=3;z++)b(4,0,z,SPRUCE_SLAB);
        b(-3,0,3,DARK_OAK_PLANKS);b(-3,1,3,LANTERN);
        b(2,0,3,DARK_OAK_PLANKS);b(2,1,3,BARRIER);
        b(-3,0,1,BARRIER);b(-3,0,0,BARRIER);
        h.lamp(1,2,-2);h.lamp(4,3,2);
        // Long, segmental iron arch with a coat of snow, turned down at
        // the eaves. Both ends are closed with heat-stained masonry.
        for(int z=-5;z<=5;z++){
            for(int x=-5;x<=4;x++){
                int k=Math.min(x+5,4-x);
                int y=k==0?4:k==1?5:k==2?6:7;
                if(Math.abs(z)==4&&x>=-4&&x<=3)pillar(x,5,z,y,x==-3||x==-2?BRICK:POLISHED_TUFF);
                if(k<3)b(x,y+1,z,k==0?RUST:BRICK);
                b(x,y,z,Math.abs(z)%4==0||z==5?GREEN:k==0?RUST:SLATE);
                int roof=k<3?y+1:y;
                if(n(x,z)>1||x>0)snow(x,roof+1,z,2+n(x,z)%5);
            }
        }
        for(int x:new int[]{-4,2})along(x,4,-5,5,DARK);
        hanging(0,7,1,2);
        for(int i=0;i<2;i++)for(int z:new int[]{-5,5}){
            int x=-4+i*6;
            pillar(x,0,z,3,TUFF_BRICKS);b(x,4,z,RUST);
            stair(x,0,z+Integer.signum(z),STONE_BRICK_STAIRS,z>0?NORTH:SOUTH,false);
            b(x,-1,z+Integer.signum(z),STONE_BRICKS);
        }
        // Real smoke up a clear flue. Leave an opening towards the aisle
        // including both head and hand clearance at the quest hearth.
        b(-2,-1,-2,HAY_BLOCK);b(-2,0,-2,CAMPFIRE);h.key(-2,0,-2);
        for(int y=0;y<=14;y++){
            if(y>0)b(-2,y,-2,AIR);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                if(dx==0&&dz==0||y<2&&dx>=0&&dz>=0)continue;
                if(y>9&&y<13&&dx!=0&&dz!=0){b(-2+dx,y,-2,AIR);continue;}
                boolean soot=(n(dx+y,dz-y)+y)%7<=2;
                Block material=y==0?IRON:y==2||y==9||y==13?RUST:y==14?BLACKSTONE:y>10||y>6&&soot?POLISHED_BLACKSTONE_BRICKS:
                    soot?DEEPSLATE_TILES:DEEPSLATE_BRICKS;
                b(-2+dx,y,-2+dz,material);
            }
        }
        for(int z:new int[]{-4,4}){
            across(3,10,4,z,DARK);
            for(int x:new int[]{5,9}){
                if(z==-4&&x==9)b(x,-1,z,BRICK);
                if(x==5&&z==4)continue;
                beam(x,0,z,4);
            }
        }
        along(9,4,-4,4,PINE);
        for(int x=4;x<=10;x++)for(int z=-5;z<=5;z++){
            if(x==10&&Math.abs(z)>4)continue;
            int y=x<=6?6:5;
            b(x,y,z,x==10||Math.abs(z)==5?RUST:x==6||x==9?GREEN:SPRUCE_PLANKS);
            if(x==6)b(x,y-1,z,DARK);
            snow(x,y+1,z,1+n(x,z)%5);
        }
        hanging(8,5,2,1);hanging(9,5,-2,1);
        // Northern retaining wall, pile of split billets, mechanical dial.
        for(int x=4;x<=8;x++){
            pillar(x,0,-4,3,x==4||x==8?DARK:x==5?TUFF_BRICKS:BRICK);
            if(x>5)b(x,3,-4,YELLOW_STAINED_GLASS);
        }
        for(int x=4;x<=7;x++)for(int z=-3;z<=-2;z++){
            b(x,0,z,x==4||x==7?BRICK:POLISHED_DEEPSLATE);
            if(x==5||x==6){
                b(x,1,z,BARRIER);
                if(z==-2)h.key(x,1,z);
            }
        }
        b(4,1,-2,BARRIER);b(7,1,-2,LANTERN);h.lamp(5,2,-3);
        b(9,0,-3,BARRIER);b(9,0,-2,BARRIER);b(9,-1,-3,IRON);
        for(int x=4;x<=8;x++)b(x,5,-4,x==6?RUST:DARK);
        for(int x=5;x<=8;x++)b(x,4,5,DARK);
        h.lamp(0,2,0);
        h.lamp(5,3,3);
        // A public hot water drum and the fire door face the south road.
        for(int x=-3;x<=1;x++){
            b(x,-1,5,BRICK);b(x,0,5,BARRIER);
            b(x,1,5,BARRIER);
            if(x<=-2)b(x,2,5,BARRIER);
        }
        h.lamp(-1,2,5);
        for(int x:new int[]{-3,-2,0,1})h.lamp(x,3,5);
        for(int x:new int[]{-4,-3,1,2,3}){
            b(x,-1,7,TUFF_BRICKS);snow(x,0,7,1+n(x,7)%3);
        }
        for(int z:new int[]{-5,-3,-1,2,4,5}){
            b(-6,-1,z,TUFF_BRICKS);snow(-6,0,z,2+n(-6,z)%3);
        }
        for(int x=-2;x<=2;x++)if(x!=0){
            b(x,-1,6,STONE_BRICKS);snow(x,0,6,2+n(x,6)%3);
        }
        for(int z=-3;z<=2;z++){
            b(-5,0,z,STONE_BRICKS);
            b(-5,1,z,z==2?LANTERN:z==-3?RUST:BARRIER);
        }
        for(int z:new int[]{-2,2}){
            bollard(11,0,z);b(11,-1,z,BRICK);
        }
        bollard(4,0,7);bollard(9,0,7);
        h.lamp(6,3,5);
    }
    static final String DRY="north-dry";
    static boolean street(String design){return Grove.DESIGN.equals(design)||VERSION.equals(design)||DRY.equals(design)||HOIST.equals(design)||LOOM.equals(design)||ARCHIVE.equals(design);}
    static SitePlan dryStore(SitePlan base){
        if(!"walrus".equals(base.id))throw new IllegalArgumentException(base.id);
        new NorthHouses(base).dock(true);
        for(var pos:base.cells.keySet())if(!base.bounds.has(pos))throw new IllegalStateException("dry pier: "+pos);
        return base;
    }

    /** The waterline is always one block below the deck. Landlocked sites
     * use a sealed live-well on a raised stone slipway; the shop and pier
     * callbacks, keyed chest and six fishing cells are identical. */
    private void dock(boolean dry){
        chair(.50,0,.69); // The boot heels sit on the deck ahead of the low stool.
        final var chest=h.cells.get(new BlockPos(-1,-3,3));
        if(chest==null||!chest.is(CHEST))throw new IllegalStateException("FishingPier.CHEST");
        h.cells.clear();h.access.clear();h.core.clear();
        h.area(-9,-4,-11,11,13,9);
        if(dry){
            // Closed on all five sides before the water sources are set.
            span(-3,1,1,4,-4,BRICK);
            for(int y=-3;y<=-1;y++){
                across(-3,1,y,1,POLISHED_TUFF);across(-3,1,y,4,POLISHED_TUFF);
                along(-3,y,2,3,TUFF_BRICKS);along(1,y,2,3,TUFF_BRICKS);
            }
            for(int i=0;i<4;i++)for(int z=-3;z<=-1;z++){
                int x=7+i;
                pillar(x,-4,z,-2-i,BRICK);
                h.step(x,-1-i,z,WEST);
                if(i==3)h.approach(11,-4,z);
            }
            // The dinghy, reel nets and their cradles occupy only the low bays.
            for(int x=-3;x<=1;x++)pillar(x,-4,5,-3,BARRIER);
            for(int z=-1;z<=3;z++)pillar(5,-4,z,-2,BARRIER);
            // Cross-braced storage under the jetty.
            for(int x:new int[]{-6,-3,2,5})for(int z:new int[]{-8,-2,4}){
                b(x,-4,z,BRICK);pillar(x,-3,z,-2,DARK);
                for(int d:new int[]{-1,1})if(x+d>=-6&&x+d<=5&&!(z>0&&x+d<=0&&x+d>=-2))
                    stair(x+d,-2,z,SPRUCE_STAIRS,d==-1?EAST:WEST,true);
            }
            for(int z:new int[]{-7,-6,-5,-4})for(int x=3;x<=5;x++){
                b(x,-4,z,BRICK);b(x,-3,z,PINE);
                if(n(x,z)%2==1)b(x,-2,z,DARK);
            }
        }else{
            // The dry end of the landing needs just two solid footholds.
            for(int x:new int[]{-6,-3,1,5})for(int z:new int[]{-8,-3,4}){

                pillar(x,-3,z,-2,DARK);
            }
            h.approach(10,0,-2);h.approach(9,0,-2);
        }
        // Split-level landing. All customer routes are on the top surface.
        for(int x=-6;x<=5;x++)for(int z=-9;z<=5;z++){
            if(z>=2&&z<=3&&x>=-2&&x<=0||x==-6&&z>=3||x<=0&&z==5)continue;
            boolean rim=x==-6||x==5||z==4||z==5||z==-9||z==-3||z==1;
            b(x,-1,z,rim?PINE:n(x,z)%5==0?DARK_OAK_PLANKS:SPRUCE_PLANKS);
        }
        if(dry){
            along(6,-1,-4,0,DARK);
            across(6,7,-1,-4,PINE);across(6,7,-1,0,PINE);
            for(int z:new int[]{-4,0}){b(7,0,z,BRICK);b(7,1,z,LANTERN);}
            for(int x=-2;x<=0;x++)for(int z=2;z<=3;z++)
                for(int y=-3;y<-1;y++)b(x,y,z,WATER);
        }else{
            for(int x=6;x<=10;x++)for(int z=-3;z<=-1;z++)b(x,-1,z,PINE);
        }
        for(int x=-2;x<=0;x++)for(int z=2;z<=3;z++){
            b(x,-1,z,WATER);h.key(x,-1,z);
        }
        s(-1,-3,3,chest);h.key(-1,-3,3);
        // Keep the fisher on his own low dock stool and restore the old seat.
        b(-2,0,0,SPRUCE_SLAB);h.key(-2,0,0);
        b(0,0,0,SPRUCE_SLAB);
        b(1,0,-1,LANTERN);
        for(int z=-8;z<=-4;z++)for(int x=-5;x<=4;x++){
            if(x!=-5&&x!=4&&z!=-8&&z!=-4)continue;
            boolean frame=x==-5||x==4||x==-1;
            pillar(x,0,z,4,frame?DARK:yarn(x,z));
            if(!frame&&z<=-4&&x<3&&x!=-2){
                pillar(x,1,z,2,GLASS);b(x,0,z,SPRUCE_PLANKS);
            }
        }
        for(int x:new int[]{-5,4})for(int z=-7;z<-4;z++){
            pillar(x,0,z,4,DARK_OAK_PLANKS);
            if(z!=-6)pillar(x,1,z,2,LIGHT_BLUE_STAINED_GLASS);
        }
        doubleDoor(1,0,-4,SPRUCE_DOOR,SOUTH);
        across(-5,4,4,-4,PINE);across(-5,4,4,-8,PINE);
        for(int x=-6;x<=5;x++)for(int z=-10;z<=-2;z++){
            int y=9-Math.abs(z+6);
            b(x,y,z,z==-10||z==-2?GREEN:z==-6?DARK:SLATE);
            if(Math.abs(z+6)<4)stair(x,y-1,z,DARK_OAK_STAIRS,z<-6?SOUTH:NORTH,true);
            if((x==-5||x==4)&&z>=-8&&z<=-4)pillar(x,5,z,y-1,z==-6?PINE:SPRUCE_PLANKS);
            if(z!=-6||x<3)snow(x,y+1,z,n(x,z)%5+2);
        }
        // Windward lean-to with a lower, striped canvas sail over the workbench.
        for(int x=-5;x<=5;x++){
            b(x,4,-3,DARK);
            if(x>=-3&&x<=0)continue;
            for(int z=-2;z<=2;z++){
                int y=z<=0?4:3;
                b(x,y,z,x%3==0?RED_TERRACOTTA:WHITE_TERRACOTTA);
                if(z==1||z==-1)snow(x,y+1,z,n(x,z)%4+1);
            }
        }
        // Mast, outriggers and landing beacons frame the open fishing hole.
        pillar(-5,0,1,11,PINE);b(-5,12,1,RUST);
        across(-6,1,7,1,DARK);
        for(int x:new int[]{-5,4})for(int z:new int[]{-3,1}){
            if(x==-5&&z==1)continue;
            beam(x,0,z,z==-3?4:3);
        }
        for(int x:new int[]{-3,2}){b(x,0,4,DARK);b(x,1,4,LANTERN);}
        for(int i=0;i<2;i++)b(2+i,0,1,SPRUCE_SLAB);
        b(3,0,0,DARK_OAK_PLANKS);b(3,1,0,BARRIER);
        b(2,0,0,DARK_OAK_PLANKS);b(2,1,0,BARRIER);
        for(int x=2;x<=3;x++){h.key(x,0,0);h.key(x,1,0);}
        b(-4,0,0,DARK_OAK_PLANKS);b(-4,1,0,BARRIER);
        // Boarding ladder remains clear of the cache and of the casting lane.
        if(!dry)for(int y=-3;y<=0;y++){
            b(5,y,3,DARK);
            s(6,y,3,LADDER.defaultBlockState().setValue(LadderBlock.FACING,EAST).setValue(LadderBlock.WATERLOGGED,y<0));
        }
        // Smokehouse, dry stock and an indoor net-mending table.
        for(int x=-4;x<=-2;x++){
            pillar(x,0,-7,2,BARRIER);b(x,3,-7,BRICK);
        }
        pillar(-3,4,-7,10,BRICK);b(-3,11,-7,RUST);
        for(int x=0;x<=3;x++){
            b(x,0,-7,DARK_OAK_PLANKS);b(x,1,-7,BARRIER);
            b(x,3,-7,SPRUCE_SLAB);
        }
        b(-4,0,-5,BARRIER);
        hanging(-1,8,-6,4);h.lamp(1,2,-5);h.lamp(1,2,1);
        h.lamp(-1,2,3);h.lamp(-3,2,-6);
        h.lamp(5,5,-6);h.lamp(-1,5,2);
        h.lamp(1,2,-2);
        if(dry){h.lamp(5,-2,-3);h.lamp(0,-2,5);}
    }
    private static Block yarn(int x,int z){return n(x,z)%4==1?STRIPPED_MANGROVE_LOG:SPRUCE_PLANKS;}

    private void archive(){
        chair(.67,8.50,-1.60); // Clear the newel at the head of the stairs.
        h.cells.clear();h.access.clear();h.core.clear();
        h.area(-6,-1,-7,6,20,9);
        h.approach(0,-1,9);h.approach(1,-1,9);
        final Block BLUE=CYAN_TERRACOTTA,INK=BLUE_TERRACOTTA,GLAZE=LIGHT_BLUE_STAINED_GLASS;
        // A tall clipped-octagon file tower with a public lower hall. Two
        // opposing full-width flights meet on a mezzanine under the reading room.
        for(int z=-5;z<=5;z++)for(int x=-4;x<=4;x++){
            int u=Math.abs(x),v=Math.abs(z);
            if(u+v>8)continue;
            boolean corner=u+v==8;
            boolean wall=u==4||v==5||corner;
            boolean pier=corner||u==4&&v==0||v==5&&u==2;
            b(x,-1,z,wall?BRICK:x==0||x==1?DARK_OAK_PLANKS:SPRUCE_PLANKS);
            if(wall){
                pillar(x,0,z,12,pier?DARK:u==4?BLUE:INK);
                if(!pier){
                    b(x,0,z,IRON);b(x,1,z,SPRUCE_PLANKS);b(x,8,z,SPRUCE_PLANKS);
                    if(u==4){
                        if(v==2||v==1)pillar(x,2,z,5,z<0?GLAZE:GLASS);
                        if(v==2||v==1)pillar(x,9,z,10,GLASS);
                        if(v==2)b(x,11,z,YELLOW_STAINED_GLASS);
                    }else if(z==-5){
                        pillar(x,3,z,5,GLAZE);
                        if(u==1)pillar(x,9,z,11,YELLOW_STAINED_GLASS);
                    }else if(z==5){
                        pillar(x,9,z,11,GLASS);
                        b(x,11,z,YELLOW_STAINED_GLASS);
                    }
                }
                b(x,6,z,pier?RUST:DARK);
                b(x,7,z,pier?DARK:PINE);b(x,12,z,DARK);
            }else if(!(x>=-3&&x<=-2&&z>=-3&&z<=1)){
                b(x,7,z,z==4||x==0?DARK_OAK_PLANKS:SPRUCE_PLANKS);
            }
            if(u+v<8&&((x>=-3&&x<=3&&z>=-3&&z<=-2)||z==-4)){
                b(x,3,z,z==-2?DARK:SPRUCE_PLANKS);
            }
            if(u+v==7&&v==4)pillar(x,0,z,12,DARK);
        }
        // Clearance through the landing remains three blocks even at the turn.
        for(int i=0;i<4;i++)for(int x=2;x<=3;x++){
            pillar(x,0,2-i,i-1,SPRUCE_PLANKS);
            stair(x,i,2-i,SPRUCE_STAIRS,NORTH,false);
            stair(-x,i+4,-1+i,SPRUCE_STAIRS,SOUTH,false);
            if(i<3)stair(-x,i+3,-1+i,DARK_OAK_STAIRS,NORTH,true);
            h.key(x,i,2-i);h.key(-x,i+4,-1+i);
        }
        for(int x:new int[]{-3,-2})b(x,7,3,SPRUCE_PLANKS);
        for(int x:new int[]{-3,-2})b(x,8,-4,DARK_OAK_FENCE);
        for(int z=-3;z<=1;z++)b(-1,8,z,z==-2?DARK:DARK_OAK_FENCE);
        for(int x=-1;x<=1;x++){
            b(x,3,-1,DARK);b(x,4,-1,DARK_OAK_FENCE);
        }
        for(int z=-1;z<=2;z++){
            if(z!=-1)b(1,3-z,z,DARK_OAK_FENCE);
            if(z!=-1)b(-1,4+z,z,z<1?DARK_OAK_PLANKS:DARK_OAK_FENCE);
        }
        for(int z:new int[]{-3,3}){
            across(-3,3,12,z,DARK);hanging(0,12,z,0);
        }
        h.lamp(1,10,-1);h.lamp(3,10,2);h.lamp(-2,10,2);
        // Fitted drawers and a warm letter bay behind the seat.
        for(int x=-1;x<=2;x++)pillar(x,8,-4,10,BARRIER);
        for(int x:new int[]{-1,1})pillar(x,9,-5,10,OCHRE_FROGLIGHT);
        b(0,8,-2,DARK_OAK_SLAB);
        for(int z=-2;z<=1;z++)b(3,8,z,DARK_OAK_PLANKS);
        for(int z=-2;z<=1;z++)b(3,9,z,BARRIER);
        // A second narrow wall cabinet at the bend in the stairs.
        for(int x=-1;x<=1;x++)pillar(x,4,-4,5,BARRIER);
        h.lamp(0,6,-3);h.lamp(2,5,-2);h.lamp(2,4,2);
        for(int z=-2;z<=1;z++)pillar(-3,0,z,2,BARRIER);
        for(int x:new int[]{-2,2}){
            hanging(x,7,3,2);
            hanging(x,3,-3,0);
        }
        doubleDoor(0,0,5,DARK_OAK_DOOR,SOUTH);
        across(0,1,2,5,OCHRE_FROGLIGHT);across(-1,1,3,5,PINE);
        h.key(0,8,-2);h.key(0,7,0);
        span(-2,6,3,7,-1,DARK_OAK_PLANKS);
        for(int i=-1;i<=2;i++)stair(i,-1,8,STONE_BRICK_STAIRS,NORTH,false);
        for(int x:new int[]{-2,3}){
            beam(x,0,7,3);bollard(x,-1,8);
            for(int z=6;z<=7;z++)top(x,3,z,DARK_OAK_SLAB);
            b(x,0,6,IRON);
        }
        for(int x=-3;x<=4;x++){
            for(int z=6;z<=7;z++){top(x,3,z,DARK_OAK_SLAB);snow(x,4,z,n(x,z)%2+1);}
            stair(x,3,8,DEEPSLATE_TILE_STAIRS,NORTH,false);
        }
        hanging(-1,3,6,0);hanging(2,3,6,0);
        for(int x:new int[]{-5,5}){
            int d=Integer.signum(x);
            for(int z=-3;z<=3;z++){
                if(z==0||Math.abs(z)==3){
                    pillar(x,-1,z,1,BRICK);pillar(x,2,z,6,DARK);b(x,7,z,GREEN);
                    b(x,8,z,DARK);stair(x,9,z,SPRUCE_STAIRS,d<0?EAST:WEST,false);
                    stair(x+d,0,z,DEEPSLATE_BRICK_STAIRS,d<0?EAST:WEST,false);
                    b(x+d,-1,z,BRICK);
                }else{
                    b(x,1,z,PINE);snow(x,2,z,n(x,z)%4+1);
                    top(x,8,z,DARK_OAK_SLAB);snow(x,9,z,n(x,z)%3+1);
                }
            }
        }
        // A fine-grained spire above a square lantern. Each line is a
        // continuous heated copper ring, capped at the eaves with deep snow.
        for(int z=-6;z<=6;z++)for(int x=-5;x<=5;x++){
            int u=Math.abs(x),v=Math.max(0,Math.abs(z)-1);
            int k=u+v<=1?0:Math.max(Math.max(u,v),(u+v+2)/2);
            if(k>5)continue;
            int y=switch(k){case 5->13;case 4->14;case 3->15;case 2->17;case 1->18;default->19;};
            if(k==3)pillar(x,15,z,16,u==0||v==0?GREEN:SLATE);
            else b(x,y,z,k==5||k==2?GREEN:k==0?RUST:SLATE);
            if(k!=3)snow(x,y+1,z,2+n(x,z)%5);
            if(k==3&&u==3&&v<=1)b(x,16,z,YELLOW_STAINED_GLASS);
        }
        across(-2,2,12,6,GREEN);across(-2,2,7,6,DARK);
        for(int x:new int[]{-2,2}){
            pillar(x,8,6,11,PINE);b(x,8,6,RUST);
            b(x,6,6,DARK_OAK_SLAB);
        }
        // The clock is lit through the real windows of the counting hall.
        for(int x=-1;x<=1;x++)pillar(x,4,5,6,OCHRE_FROGLIGHT);
        h.lamp(0,6,6);h.lamp(1,2,3);h.lamp(-1,2,-1);
        h.lamp(0,7,8);h.lamp(0,13,7);
        // Light the casement from inside the room rather than losing part
        // of a pane of glass to an invisible light block.
        h.lamp(0,10,4);
        for(int x:new int[]{-3,3})for(int z:new int[]{-5,5}){
            pillar(x,0,z,7,DARK);b(x,-1,z,BRICK);b(x,8,z,GREEN);snow(x,9,z,3);
        }
        for(int x:new int[]{-5,5})for(int z:new int[]{-5,5,6}){
            b(x,-1,z,BRICK);
            if(z==5)b(x,0,z,STONE_BRICK_WALL);else snow(x,0,z,n(x,z)%5+2);
        }
    }
}
