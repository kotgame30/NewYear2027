package fw.theatre;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.*;
import static net.minecraft.world.level.block.Blocks.*;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Destructive attempts run in the disposable QA server only. Paired pistons face
 * empty space just below and above the authored upper boundary of the forest apron.
 * The test columns occupy original air. They are restored before the server stops. */
final class Casing {
    private static final BlockPos edge=at(0,86,-11),control=edge.above(8);
    private static final BlockPos lamp=at(39,8,5),stock=at(36,47,40);
    private static final Map<BlockPos,BlockState> before=new HashMap<>();
    private static void test(boolean ok,String name){if(!ok)throw new IllegalStateException(name);log("verified "+name);}
    private static void power(BlockPos pos){
        for(int i=-2;i<=1;i++){
            var h=pos.above(i);
            if(!w.getBlockState(h).isAir()||w.getBlockEntity(h)!=null)
                throw new IllegalStateException("Expected unoccupied air at "+h);
        }
        w.setBlock(pos.below(),COBBLESTONE.defaultBlockState(),3);
        w.setBlock(pos,PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING,Direction.DOWN),3);
        w.setBlock(pos.above(),REDSTONE_BLOCK.defaultBlockState(),3);
    }
    private static void clear(BlockPos pos){
        for(int i=1;i>=-2;i--){
            var h=pos.above(i);
            var state=w.getBlockState(h);
            if(!state.isAir()&&!state.is(REDSTONE_BLOCK)&&!state.is(PISTON)&&!state.is(PISTON_HEAD)&&!state.is(COBBLESTONE))
                throw new IllegalStateException("Unexpected cell "+h);
            if(!state.isAir())w.setBlock(h,AIR.defaultBlockState(),18);
        }
    }
    private static void detonate(BlockPos anchor){
        for(var block:BlockPos.betweenClosed(anchor.offset(-5,-5,-5),anchor.offset(5,5,5))){
            if(!SnowPlay.inside(block))throw new IllegalStateException("Unprotected testing cell "+block);
            before.put(block.immutable(),w.getBlockState(block));
        }
        var burst=w.explode(null,anchor.getX()+.41,anchor.getY()+.81,anchor.getZ()+.5,2.4f,true,Level.ExplosionInteraction.TNT);
        test(burst.getToBlow().isEmpty(),"TNT detonation removed no blocks at "+anchor);
        for(var cell:before.entrySet())if(w.getBlockState(cell.getKey())!=cell.getValue())
            throw new IllegalStateException("TNT broke "+cell.getKey());
    }
    private static void fluidAndPortal(){
        var inside=at(1,68,0);
        var outside=control.above(3);
        if(!SnowPlay.inside(inside)||SnowPlay.inside(outside))throw new IllegalStateException("Boundary");
        for(var q:List.of(inside,outside)){
            var fluid=new BlockEvent.FluidPlaceBlockEvent(w,q,q.above(),STONE.defaultBlockState());
            var portal=new BlockEvent.PortalSpawnEvent(w,q,w.getBlockState(q),null);
            boolean block=q.equals(inside);
            test(NeoForge.EVENT_BUS.post(fluid).isCanceled()==block,"fluid placement denied="+block);
            test(NeoForge.EVENT_BUS.post(portal).isCanceled()==block,"portal opening denied="+block);
        }
    }
    static void step(){
        if(t==45){
            test(!SnowPlay.inside(edge)&&!SnowPlay.inside(edge.below())&&SnowPlay.inside(edge.below(2))
                &&!SnowPlay.inside(control.below(2)),"boundary before piston force");
            power(control);power(edge);fluidAndPortal();
        }
        if(t==66){
            test(w.getBlockState(control.below(2)).is(COBBLESTONE)&&w.getBlockState(control.below()).is(PISTON_HEAD),"control piston outside theatre moved one block");
            test(w.getBlockState(edge.below(2)).isAir()&&w.getBlockState(edge.below()).is(COBBLESTONE)
                &&!w.getBlockState(edge).getValue(PistonBaseBlock.EXTENDED),"indirect push into theatre blocked");
            clear(control);clear(edge);
            test(w.getBlockState(lamp).is(LANTERN)&&w.getBlockState(lamp.below()).is(DARK_OAK_FENCE),"lamp supported before explosion");
            test(w.getBlockEntity(stock) instanceof SnowDecor.Prop prop&&prop.cache!=null,"real cache before explosion");
            detonate(lamp);detonate(stock);
            test(before.size()==2662,"all 2662 blocks unchanged");
        }
        if(t==140){
            test(w.getBlockState(lamp).is(LANTERN)&&w.getBlockState(lamp.below()).is(DARK_OAK_FENCE),"lamp support survived");
            test(w.getBlockEntity(stock) instanceof SnowDecor.Prop prop&&prop.cache!=null,"real cache after explosion");
            exit(true,"casing");
        }
    }
}
