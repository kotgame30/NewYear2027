package fw.theatre;

import java.lang.reflect.Method;
import java.util.function.IntUnaryOperator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Observe actual deck states. The server never uses the indicator to move a passenger. */
final class MotionTrace {
    private static Method reader;
    private static final IntUnaryOperator COL=y->{
        var state=w.getBlockState(at(24,y,57));
        if(state.isAir())return 0;
        if(state.is(Blocks.WAXED_CUT_COPPER))return 2;
        if(state.is(Blocks.WAXED_CUT_COPPER_SLAB)&&state.getValue(SlabBlock.TYPE)==SlabType.BOTTOM)return 1;
        return -1;
    };
    static void step()throws Exception{
        if(t<78||t>373)return;
        if(reader==null){
            reader=Class.forName("fw.theatre.LiftIndicator").getDeclaredMethod("deck",IntUnaryOperator.class);
            reader.setAccessible(true);
        }
        int reading=(int)reader.invoke(null,COL);
        int expected=t<246?Math.max(0,42-(t-78)/3):Math.min(42,(t-246)/3);
        if(reading!=expected)throw new IllegalStateException("height "+t+" "+expected+" actual "+reading);
        if((t<=115||t>=247)&&Math.abs(p.getY()-(-18+reading*.5))>.027)
            throw new IllegalStateException("rider "+reading+" "+p.position());
        if(t==373)log("verified 296 deck samples, both directions, including disconnection");
    }
}
