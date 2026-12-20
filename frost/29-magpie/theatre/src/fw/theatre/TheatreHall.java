package fw.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static net.minecraft.world.level.block.Blocks.*;
import static fw.theatre.TheatreHall.Tile.*;

/** One-shot stage on an empty test site. Origin = centre air block at foot height. */
public final class TheatreHall {
    public static final int X_MIN=-13, X_MAX=13, Y_MIN=-2, Y_MAX=14, Z_MIN=-11, Z_MAX=17;
    private static final int W=X_MAX-X_MIN+1, D=Z_MAX-Z_MIN+1;

    // No Minecraft bootstrap needed for the plan test. Resolve blocks only when installing.
    enum Tile {
        OAK, FIR, WALNUT, POST, BEAM, RIDGE, PLUM, VELVET, RED, BRASS, GLASS_BLUE,
        LIGHT_WARM, LIGHT_FOOT, CAP, LINK, LAMP, BOARD, EXIT, STEP;

        BlockState state() {
            return switch(this){
                case STEP -> DARK_OAK_SLAB.defaultBlockState();
                case OAK -> OAK_PLANKS.defaultBlockState();
                case FIR -> SPRUCE_PLANKS.defaultBlockState();
                case WALNUT -> DARK_OAK_PLANKS.defaultBlockState();
                case POST -> STRIPPED_DARK_OAK_LOG.defaultBlockState();
                case BEAM, RIDGE -> DARK_OAK_LOG.defaultBlockState().setValue(
                        BlockStateProperties.AXIS,this==BEAM ? Direction.Axis.X : Direction.Axis.Z);
                case PLUM -> PURPLE_TERRACOTTA.defaultBlockState();
                case VELVET -> CRIMSON_PLANKS.defaultBlockState();
                case RED -> RED_WOOL.defaultBlockState();
                case BRASS -> STRIPPED_BAMBOO_BLOCK.defaultBlockState();
                case GLASS_BLUE -> LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
                case LIGHT_WARM -> SHROOMLIGHT.defaultBlockState();
                case LIGHT_FOOT -> OCHRE_FROGLIGHT.defaultBlockState();
                case CAP -> SNOW_BLOCK.defaultBlockState();
                case LINK -> CHAIN.defaultBlockState();
                case LAMP -> LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true);
                case BOARD, EXIT -> DARK_OAK_WALL_SIGN.defaultBlockState().setValue(
                        WallSignBlock.FACING,this==BOARD ? Direction.SOUTH : Direction.NORTH);
            };
        }
    }

    private record Board(int x,int z,String... lines) {}
    private static final Board[] BOARDS={
        new Board(-3,11,"1. С БАЛКИ","Пикирование","Выйди из","красной зоны!"),
        new Board(-2,11,"2. ДВЕ НИТИ","Ударь мечом","золотой узел","над куклой."),
        new Board( 2,11,"3. ОТВЕТ","Жёлтый свет","1–2 удара,","затем вбок!"),
        new Board( 3,11,"4. НОЖНИЦЫ","Жди второй","замах. Бей","на выдохе!"),
        new Board( 2,15,"ВЫХОД","Рысь на СВ","На спавн","/theatre leave")
    };

    private final Tile[] plan=new Tile[W*D*(Y_MAX-Y_MIN+1)];
    private static int idx(int x,int y,int z){
        if(x<X_MIN||x>X_MAX||y<Y_MIN||y>Y_MAX||z<Z_MIN||z>Z_MAX)
            throw new IllegalArgumentException("Theatre extent "+x+","+y+","+z);
        return (y-Y_MIN)*W*D+(z-Z_MIN)*W+x-X_MIN;
    }
    private void put(int x,int y,int z,Tile tile){plan[idx(x,y,z)]=tile;}
    Tile get(int x,int y,int z){return plan[idx(x,y,z)];}
    private static int roof(int x){return 13-Math.abs(x)/3;}

    TheatreHall(){
        // Flat sprung floor. Flush footlights avoid hitbox / step-height changes.
        for(int z=-10;z<=10;z++)for(int x=-12;x<=12;x++){
            int a=Math.abs(x), b=Math.abs(z);
            put(x,-2,z,x%4==0 ? RIDGE : WALNUT);
            Tile wood=a>=11||b>=9 ? WALNUT : a==10||b==8 ? OAK : FIR;
            if(a+b==3)wood=OAK;
            if(a+b==0)wood=BRASS;
            if(a==10&&b%4==0 || b==8&&a%5==0 || a==5&&b==3 || a==0&&b==4)
                wood=LIGHT_FOOT;
            put(x,-1,z,wood);
        }
        for(int side:new int[]{-1,1}){
            // Blue clerestory windows between the theatre boxes.
            for(int z=-9;z<=9;z++)for(int y=0;y<roof(12);y++){
                int bay=Math.floorMod(z+2,4);
                Tile panel=y<2||y>=7 ? WALNUT : GLASS_BLUE;
                if(bay==0)panel=POST;
                if(bay==2&&(y==1||y==7))panel=LIGHT_WARM;
                if(bay==1||bay==3)panel=y<2 ? FIR : y==5 ? BRASS : y>=4 ? RED : VELVET;
                put(side*12,y,z,panel);
            }
            // The puppet's brass eyelet, repeated twice on the northern curtain.
            for(int x=-12;x<=12;x++)for(int y=0;y<roof(x);y++){
                int a=Math.abs(x);
                Tile drape=a%3==0 ? PLUM : VELVET;
                if(a>=9) drape=y==3 ? BRASS : a%2==0 ? RED : VELVET;
                if(a==12||y==0||y>=9) drape=a==12 ? POST : WALNUT;
                int d=Math.abs(a-6)+Math.abs(y-5);
                if(d==2) drape=BRASS;
                if(d==0||a==10&&y==1) drape=LIGHT_WARM;
                if(side>0){
                    if(a<=1&&y<4)continue;
                    if(a<=4)drape=y==4 ? BEAM : a==4 ? POST : y==5-a ? LIGHT_WARM : WALNUT;
                }else if(a+Math.abs(y-9)==3)drape=BRASS;
                put(x,y,side*10,drape);
            }
            for(int z:new int[]{-8,-4,0,4,8}){
                // Ribs meet the roof. Pendants stay away from the central thread paths.
                for(int x=0;x<=11;x++)put(side*x,roof(x)-1,z,BEAM);
                int x=side*10;
                for(int y=7;y<roof(x)-1;y++)put(x,y,z,LINK);
                put(x,6,z,LAMP);
            }
        }
        // Three separate perches, two clear jump gaps. Brass caps mark the two gaps. Only the two playable cords are drawn.
        for(int x=-12;x<=12;x++){
            int a=Math.abs(x);
            if(a==3||a==4)continue;
            put(x,4,-4,(a==2||a==5)?BRASS:BEAM);
        }
        for(int x=-13;x<=13;x++)for(int z=-11;z<=11;z++){
            put(x,roof(x),z,RIDGE);
            put(x,roof(x)+1,z,CAP);
        }
        // South vestibule opens onto the snowy path to the tower.
        for(int z=11;z<=16;z++)for(int x=-4;x<=4;x++){
            int a=Math.abs(x);
            put(x,-2,z,WALNUT);
            put(x,-1,z,a<=1 ? VELVET : a==2 ? OAK : WALNUT);
            for(int y=0;y<=4;y++)if(a==4||z==16){
                if(z==16&&a<=1&&y<4)continue;
                Tile panel=a==4&&z==16 ? POST : y==2 ? GLASS_BLUE : FIR;
                if(a==4&&z==13 || z==16&&a==0)panel=POST;
                if(y==3&&(a==4&&z==13||z==16&&a==2))panel=LIGHT_WARM;
                put(x,y,z,panel);
            }
        }
        for(int x=-5;x<=5;x++)for(int z=11;z<=17;z++){
            put(x,5,z,RIDGE);
            put(x,6,z,CAP);
        }
        for(int x=-1;x<=1;x++){
            put(x,-2,17,WALNUT);put(x,-1,17,STEP);
            put(x,4,16,BEAM);
        }
        for(int x:new int[]{-2,2})put(x,3,16,LIGHT_WARM);
        for(Board b:BOARDS)put(b.x,1,b.z,b.z==11 ? BOARD : EXIT);
        checkPlan();
    }

    private static int clearance(int x,int z){
        if(Math.abs(x)<=11&&Math.abs(z)<=9)
            return Math.abs(x)<=2&&z>=-2&&z<=1 ? 9 : 4;
        if(Math.abs(x)<=1&&z>=10&&z<=16) return 4;
        if(Math.abs(x)<=3&&z>=11&&z<=15)return 3;
        return 0;
    }
    private static boolean sign(Tile t){return t==BOARD||t==EXIT;}
    private static void require(boolean valid,String message,int x,int y,int z){
        if(!valid)throw new IllegalStateException("THEATRE "+message+" at "+x+","+y+","+z);
    }

    void checkPlan(){
        for(int x=-12;x<=12;x++)for(int z=-10;z<=16;z++){
            int h=clearance(x,z);
            if(h>0){
                require(get(x,-1,z)!=null,"gap",x,-1,z);
                for(int y=0;y<h;y++)
                    require(get(x,y,z)==null||sign(get(x,y,z)),"route",x,y,z);
            }
            if(Math.abs(x)==12&&z<=10 || z==-10 || z==10&&Math.abs(x)>1 ||
                    z>=11&&Math.abs(x)==4 || z==16&&Math.abs(x)>=2&&Math.abs(x)<=4)
                for(int y=0;y<4;y++)require(get(x,y,z)!=null,"open wall",x,y,z);
        }
        for(int x=-2;x<=2;x++){
            require(get(x,4,-4)==(Math.abs(x)==2?BRASS:BEAM),"perch",x,4,-4);
            for(int z=-5;z<=-2;z++)for(int y=5;y<=8;y++)
                require(get(x,y,z)==null,"descent",x,y,z);
        }
        for(int x=-8;x<=8;x++) {
            boolean gap=Math.abs(x)==3 || Math.abs(x)==4;
            require((get(x,4,-4)==null)==gap,"perch gap",x,4,-4);
            for(int y=5;y<=8;y++)require(get(x,y,-4)==null,"vault",x,y,-4);
        }
        for(Board b:BOARDS)
            require(b.lines.length==4&&sign(get(b.x,1,b.z))&&get(b.x,1,b.z==11?10:16)!=null,
                    "unsupported sign",b.x,1,b.z);
    }

    private static final java.util.Set<String> NATURAL=java.util.Set.of(
        "minecraft:dirt","minecraft:grass_block","minecraft:snow","minecraft:short_grass",
        "minecraft:fern","minecraft:mossy_cobblestone","minecraft:birch_leaves","minecraft:birch_log",
        "windswept:chestnut_log","windswept:chestnut_leaves","windswept:bluebells");
    private static boolean floor(int x,int z){
        return Math.abs(x)<=12&&Math.abs(z)<=10||Math.abs(x)<=4&&z>=11&&z<=16||Math.abs(x)<=1&&z==17;
    }
    private static boolean clearAt(int x,int y,int z,BlockState old){
        if(y<0)return false; // never dig a trench under a roof overhang
        if(floor(x,z))return true;
        String id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(old.getBlock()).toString();
        return id.endsWith("_log")||id.endsWith("_leaves");
    }
    public static void build(ServerLevel level,BlockPos o){
        TheatreHall h=new TheatreHall();
        if(level.isOutsideBuildHeight(o.getY()+Y_MIN)||level.isOutsideBuildHeight(o.getY()+Y_MAX))
            throw new IllegalArgumentException("Theatre outside build height");
        for(int x=X_MIN;x<=X_MAX;x++)for(int z=Z_MIN;z<=Z_MAX;z++){
            require(level.getWorldBorder().isWithinBounds(o.offset(x,0,z)),"border",x,0,z);
            for(int y=Y_MIN;y<=Y_MAX;y++){
                BlockPos p=o.offset(x,y,z);
                var old=level.getBlockState(p);
                String id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(old.getBlock()).toString();
                require((old.isAir()||NATURAL.contains(id))&&level.getBlockEntity(p)==null,"occupied "+id,x,y,z);
            }
        }
        for(int y=Y_MIN;y<=Y_MAX;y++)for(int z=Z_MIN;z<=Z_MAX;z++)for(int x=X_MIN;x<=X_MAX;x++){
            Tile tile=h.get(x,y,z);
            BlockPos pos=o.offset(x,y,z);
            var prior=level.getBlockState(pos);
            if(tile==null&&(prior.isAir()||!clearAt(x,y,z,prior)))continue;
            var desired=tile==null?AIR.defaultBlockState():tile.state();
            if(prior!=desired)require(level.setBlock(pos,desired,
                    Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS),
                    "placement",x,y,z);
        }
        for(Board b:BOARDS){
            BlockPos p=o.offset(b.x,1,b.z);
            SignBlockEntity sign=(SignBlockEntity)level.getBlockEntity(p);
            SignText text=sign.getFrontText().setColor(DyeColor.WHITE).setHasGlowingText(true);
            for(int i=0;i<4;i++)text=text.setMessage(i,Component.literal(b.lines[i]));
            sign.setText(text,true);
            sign.setWaxed(true);
            sign.setChanged();
            level.sendBlockUpdated(p,sign.getBlockState(),sign.getBlockState(),Block.UPDATE_CLIENTS);
        }
        verify(level,o);
    }

    /** Read-only when restarting the test server. No automatic repair. */
    public static void verify(ServerLevel level,BlockPos o){
        TheatreHall h=new TheatreHall();
        int blocks=0,columns=0;
        for(int x=X_MIN;x<=X_MAX;x++)for(int z=Z_MIN;z<=Z_MAX;z++){
            int height=clearance(x,z);
            if(height>0)columns++;
            for(int y=Y_MIN;y<=Y_MAX;y++){
                Tile t=h.get(x,y,z);
                BlockPos p=o.offset(x,y,z);
                BlockState state=level.getBlockState(p);
                if(t!=null){
                    require(state==t.state(),"block changed",x,y,z);
                    blocks++;
                }
                if(height>0&&y==-1)
                    require(state.isCollisionShapeFullBlock(level,p),"support",x,y,z);
                if((y>=0&&y<height)||(Math.abs(x)<=1&&z==17&&y>=0&&y<3)||(Math.abs(x)<=8&&z>=-5&&z<=-2&&y>=5&&y<=8))
                    require(state.getCollisionShape(level,p).isEmpty(),"collision",x,y,z);
            }
        }
        for(Board b:BOARDS){
            BlockPos p=o.offset(b.x,1,b.z);
            if(!(level.getBlockEntity(p) instanceof SignBlockEntity board)||!board.isWaxed())
                throw new IllegalStateException("Theatre sign missing");
            for(int i=0;i<4;i++)require(board.getFrontText().getMessage(i,false).getString().equals(b.lines[i]),
                    "illegible sign",b.x,1,b.z);
        }
        System.out.println("THEATRE HALL PASS blocks="+blocks+" columns="+columns+" stage=437 signs="+BOARDS.length);
    }
}
