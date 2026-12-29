package fw.market;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;

/** Templates contain plain block states and local sockets. No entity snapshots, loot,
 * container tags, ownership, finance or campaign data. All scene coordinates are relative. */
final class SitePlan {
    record Socket(String type,UUID uuid,String name,double x,double y,double z,float yaw) {}
    record Box(BlockPos low,BlockPos high){
        static Box between(BlockPos a,BlockPos b){
            return new Box(new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ())),
                new BlockPos(Math.max(a.getX(),b.getX()),Math.max(a.getY(),b.getY()),Math.max(a.getZ(),b.getZ())));
        }
        AABB area(){return AABB.encapsulatingFullBlocks(low,high);}
        boolean has(BlockPos p){return p.getX()>=low.getX()&&p.getX()<=high.getX()&&p.getY()>=low.getY()&&
            p.getY()<=high.getY()&&p.getZ()>=low.getZ()&&p.getZ()<=high.getZ();}
        String line(){return (low.toShortString()+" "+high.toShortString()).replace(",","");}
        Box include(BlockPos p){
            return new Box(new BlockPos(Math.min(low.getX(),p.getX()),Math.min(low.getY(),p.getY()),Math.min(low.getZ(),p.getZ())),
                new BlockPos(Math.max(high.getX(),p.getX()),Math.max(high.getY(),p.getY()),Math.max(high.getZ(),p.getZ())));
        }
    }
    static final List<String> HOMES=List.of("grinch","yeti","crow","walrus","beaver","sable","board");
    static final List<String> ROUTES=List.of("route","north","east","meadow");
    static final BlockPos HOME_MINE=new BlockPos(1600,66,-1614);
    static final UUID COUNTER=UUID.fromString("288d123c-6967-408c-a74b-49440333e64c");
    static final String VERSION="v1";
    final String id;
    final BlockPos origin;
    final Map<BlockPos,BlockState> cells=new LinkedHashMap<>();
    final List<Socket> actors=new ArrayList<>();
    final Set<BlockPos> access=new LinkedHashSet<>();
    final Set<BlockPos> core=new HashSet<>();
    Box bounds;
    SitePlan(String id,BlockPos home){this.id=id;origin=home;}
    private void actor(String id,double x,double y,double z,float angle){
        var role=ShopRole.values().stream().filter(r->r.face.equals(id)).findFirst().orElseThrow();
        actors.add(new Socket(role.type,role.uuid,role.name,x,y,z,angle));
    }
    void put(int x,int y,int z,BlockState state){cells.put(new BlockPos(x,y,z),state);}
    void put(int x,int y,int z,Block block){put(x,y,z,block.defaultBlockState());}
    void lamp(int x,int y,int z){put(x,y,z,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,13));}
    void key(int x,int y,int z){core.add(new BlockPos(x,y,z));}
    void approach(int x,int y,int z){access.add(new BlockPos(x,y,z));}
    void step(int x,int y,int z,Direction slope){
        put(x,y,z,Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,slope));
    }
    void area(int x,int y,int z,int x2,int y2,int z2){bounds=Box.between(new BlockPos(x,y,z),new BlockPos(x2,y2,z2));}
    private void from(String original,String builder)throws IOException{
        // Invoke the same side-effect-free plans as the installed Groundwork layer.
        // Never call a world builder or clone a region, even on a brand new map.
        try{
            Method method=Class.forName("groundwork."+original).getDeclaredMethod(builder);
            method.setAccessible(true);
            var map=(Map<?,?>)method.invoke(null);
            if(map.size()>9500||map.isEmpty())throw new IOException("Unexpected template size "+id);
            for(var e:map.entrySet()){
                BlockPos p=((BlockPos)e.getKey()).subtract(origin);
                if(!bounds.has(p))throw new IOException("За границей шаблона "+id+" · "+p.toShortString());
                cells.put(p,(BlockState)e.getValue());
            }
        }catch(ReflectiveOperationException|RuntimeException e){throw new IOException("Не удалось прочитать постановку "+id,e);}
    }
    Box box(SiteFrame a){
        return Box.between(a.anchor().offset(bounds.low.rotate(a.spin())),a.anchor().offset(bounds.high.rotate(a.spin())));
    }
    BlockState turn(BlockState state,SiteFrame f){
        if(state.is(Market.BOARD.get()))return state.setValue(NoticeBlock.FACING,f.spin().rotate(state.getValue(NoticeBlock.FACING)));
        return state.rotate(f.spin());
    }
    SiteFrame home(String mode){return new SiteFrame(id,origin,origin,0,0,mode,VERSION);}
    static SitePlan house(String id,BlockPos board)throws IOException{
        var h=new SitePlan(id,switch(id){
            case "grinch"->new BlockPos(1685,66,-1570);
            case "yeti"->new BlockPos(1655,65,-1569);
            case "crow"->new BlockPos(1679,69,-1600);
            case "beaver"->HOME_MINE;
            case "walrus"->new BlockPos(1736,63,-1500);
            case "sable"->new BlockPos(1704,80,-1547);
            case "board"->board;
            default->throw new IOException("Unknown location "+id);
        });
        switch(id){
            case "grinch"->{
                h.area(-2,0,-2,2,4,2);h.lamp(-2,3,-1);h.lamp(2,3,-1);
                h.actor(id,.5,0,.9,180);h.approach(0,0,-2);
            }
            case "yeti"->{
                h.area(-4,-2,-5,9,9,5);h.from("BathHouse","plan");
                h.actor(id,4.76,0,2.5f,-90);
                for(int z=-1;z<=1;z++)h.step(8,-2,z,Direction.WEST);
                h.key(-2,0,-2);h.key(3,0,0);h.key(3,1,0);
                for(int x=-2;x<=1;x++)h.key(x,0,3);
                h.approach(9,-2,0);
            }
            case "crow"->{
                h.area(-4,-4,-4,4,15,8);h.from("CrowTower","build");
                h.actor(id,.5,8.49,-1.60,0);
                h.actors.add(new Socket("luckygroundwork:crow_counter",COUNTER,"Прилавок",.5,8,.27,0));
                for(int i=0;i<4;i++){
                    h.step(1,-1-i,4+i,Direction.NORTH);
                    for(int y=-4;y< -1-i;y++)h.put(1,y,4+i,Blocks.COBBLESTONE);
                }
                for(int y=0;y<=8;y++)h.key(1,y,2);
                h.key(0,8,-2);h.key(0,7,0);h.approach(1,-4,8);
            }
            case "walrus"->{
                h.area(-2,-4,-2,1,3,3);h.from("FishingPier","layout");
                h.actor(id,.55,0,.28,0);h.key(-1,-3,3);h.key(-2,0,0);h.approach(-1,0,-2);
                for(int x=-2;x<=0;x++)for(int z=2;z<=3;z++)h.key(x,-1,z);
            }
            case "beaver"->{
                h.area(-11,-3,-18,11,8,10);h.from("BeaverMine","make");
                h.actor(id,3.45,0,4.4,0);h.key(5,0,5);
                // The three lanes and the stump must all have a supported approach.
                // Keep the apron in the template. Never excavate terrain beside the footprint.
                for(int i=0;i<3;i++)for(int x=-9;x<=9;x++){
                    h.step(x,-1-i,7+i,Direction.NORTH);
                    for(int y=-3;y< -1-i;y++)h.put(x,y,7+i,Blocks.STONE);
                }
                for(int x:new int[]{-7,0,7}){
                    h.key(x,0,-14);h.key(x,0,1);h.key(x,3,1);h.key(x,0,-1);
                    for(int lane=x-1;lane<=x+1;lane++)for(int y=0;y<4;y++)h.key(lane,y,0);
                }
                for(int x:new int[]{-7,0,5,7})h.approach(x,-3,10);
            }
            case "sable"->{
                h.area(-5,-1,-5,5,5,7);h.workshop();h.step(0,-1,6,Direction.NORTH);
                h.actor(id,-1.5,0,-.5,180);
                h.key(0,0,4);h.key(0,1,4);h.key(-5,-1,-5);h.approach(0,-1,7);
            }
            case "board"->{
                h.area(-1,0,0,1,3,1);
                var state=Market.BOARD.get().defaultBlockState().setValue(NoticeBlock.FACING,Direction.SOUTH);
                h.put(0,0,0,state);h.put(0,1,0,NoticeBlock.upper(state));
                h.key(0,0,0);h.key(0,1,0);h.approach(0,0,1);
            }
        }
        return h;
    }
    // Same v3 silhouette and prop sockets as the Sable overlay. The original workshop
    // writes to ServerLevel directly. This description removes its terrain-writing step.
    private void workshop(){
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
            put(x,-1,z,Math.abs(x)==5||Math.abs(z)==5?Blocks.STONE_BRICKS:Blocks.SPRUCE_PLANKS);
            if(Math.abs(x)<=4&&Math.abs(z)<=4&&(Math.abs(x)==4||Math.abs(z)==4)){
                for(int y=0;y<=2;y++)put(x,y,z,Math.abs(x)==4&&Math.abs(z)==4?Blocks.STRIPPED_SPRUCE_LOG:
                    y==1&&(Math.abs(x)==4&&Math.abs(z)==1||z==-4&&Math.abs(x)==2)?Blocks.GLASS:Blocks.DARK_OAK_PLANKS);
            }
            int top=3+Math.min(2,(5-Math.abs(x))/2);
            for(int y=3;y<top;y++)if(Math.abs(z)==4)put(x,y,z,Blocks.DARK_OAK_PLANKS);
            put(x,top,z,x==0?Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP):
                Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,x<0?Direction.EAST:Direction.WEST));
        }
        var door=Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH);
        put(0,0,4,door);put(0,1,4,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        for(int k:new int[]{-1,1}){
            put(k*3,0,-3,Blocks.BARREL);put(k*3,1,-3,Blocks.LANTERN);
            put(k,0,5,Blocks.STRIPPED_SPRUCE_LOG);put(k,1,5,Blocks.LANTERN);
            put(k*2,3,3,Blocks.SPRUCE_SLAB);
            put(k*2,2,3,Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        }
        for(int x:new int[]{-2,-1,1,2})put(x,0,-3,Blocks.BARRIER);
        put(3,0,2,Blocks.BARRIER);put(-5,-1,-5,Blocks.POLISHED_DEEPSLATE);
    }
}
