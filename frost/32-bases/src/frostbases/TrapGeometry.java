package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import static frostbases.PowerType.*;

/** Collision is evaluated from the two live cells. Upper guides of a broken
 * cassette cannot keep someone behind invisible bars. A projectile that
 * fits between the bars really can pass through. */
public final class TrapGeometry {
    private TrapGeometry(){}
    public static final int REST=0, WIND_UP=1, STRIKE=2, RETURN=3, WAIT=4, DOWN=5, BOUNCE=6;
    public static final int PAINT_CAPACITY=8;
    public static int phase(int dial){return dial>>>7&7;}
    public static int lead(PowerType t){
        // At sprint speed the body crosses a one-block trigger in ~5 ticks.
        // Ground contacts trip as a boot moves onto the leading edge. The
        // grille alone has a long free approach, with nine ticks to retreat.
        return switch(t){case CUT_GATE->5;case SHOVE, DROP_FLOOR->2;default->1;};
    }
    public static int travel(PowerType t){
        return switch(t){case CUT_GATE->4;case SHOVE->1;case DROP_FLOOR->3;case TINES->1;default->2;};
    }
    public static int reverse(PowerType t){
        return switch(t){case CUT_GATE->6;case DROP_FLOOR->7;case SHOVE->5;default->4;};
    }
    public static final double[] RODS={3.6,6.53,9.47,12.4};
    private static final VoxelShape[] OPEN_FLOOR=new VoxelShape[2];
    private static final VoxelShape[][] GATE=new VoxelShape[2][4];
    private static final VoxelShape[] TREAD={
        Block.box(0,0,4.13,16,.91,11.87),Block.box(4.13,0,0,11.87,.91,16)
    };
    private static final VoxelShape PLANK=Block.box(0,13.55,0,16,16,16);
    private static VoxelShape slab(int x,double a,double b,double c,double d,double e,double g){
        return x==0 ? Block.box(a,b,c,d,e,g):Block.box(c,b,a,g,e,d);
    }
    static {
        for(int x=0;x<2;x++){
            OPEN_FLOOR[x]=Shapes.or(slab(x,0,6,0,.94,16,16),slab(x,15.06,6,0,16,16,16));
            for(int i=0;i<4;i++){
                var bars=Shapes.or(slab(x,0,0,5.25,1.36,16,10.75),slab(x,14.64,0,5.25,16,16,10.75));
                if((i&1)!=0)bars=Shapes.or(bars,slab(x,1,13.36,3.8,15,16,12.2),
                    slab(x,.24,1.1,4.34,1.12,6.91,11.65),slab(x,14.88,1.1,4.34,15.76,6.91,11.65));
                if((i&2)!=0){
                    for(double axis:RODS)bars=Shapes.or(bars,slab(x,axis-.53,0,7.44,axis+.53,16,8.56));
                    if((i&1)==0)bars=Shapes.or(bars,slab(x,1,0,7,15,1.75,9),slab(x,1,9.75,6.96,15,10.76,9.04));
                }
                GATE[x][i]=bars.optimize();
            }
        }
    }
    static boolean grate(BlockState state){
        return PowerFoot.grate(state) || state.getBlock() instanceof PowerBlock b && b.type==CUT_GATE;
    }
    static VoxelShape shape(PowerType type,Direction face,BlockGetter view,BlockPos pos,boolean top){
        if(type==TINES)return TREAD[face.getAxis()==Direction.Axis.Z?0:1];
        if(type==SHOVE || type==PAINT_JET)return MachineOutline.of(type,face);
        if(type!=CUT_GATE && type!=DROP_FLOOR)return Shapes.block();
        var root=top?pos.below():pos;
        int direction=face.getAxis()==Direction.Axis.Z?0:1;
        if(view instanceof Level w && w.hasChunkAt(root) && w.getBlockEntity(root) instanceof PowerNode n &&
                !n.isRemoved() && n.type()==type && n.front()==face){
            int stage=phase(n.dial());
            if(type==DROP_FLOOR)return stage==STRIKE || stage==WAIT || stage==RETURN ? OPEN_FLOOR[direction]:PLANK;
            if(stage==DOWN && w.getBlockState(root.above())==PowerFoot.part(n.getBlockState(),1))
                return GATE[direction][top?3:2];
        }
        return type==DROP_FLOOR?PLANK:GATE[direction][top?1:0];
    }
}
