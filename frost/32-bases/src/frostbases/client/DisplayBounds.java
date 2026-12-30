package frostbases.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Render envelope of all phases, never a collision or interaction box.
 * Cached values own no level or block entity. A change of footprint, facing,
 * liner or door state, including in a moving display, produces new bounds.
 */
final class DisplayBounds<T extends BlockEntity> {
    private record Entry(BlockPos pos,BlockState state,AABB bounds){}
    private final WeakHashMap<T,Entry> shapes=new WeakHashMap<>();
    private final Function<T,AABB> measure;

    DisplayBounds(Function<T,AABB> measure){this.measure=measure;}

    AABB forNode(T n){
        if(!RenderSystem.isOnRenderThread())return measure.apply(n);
        var found=shapes.get(n);
        if(found!=null && found.state==n.getBlockState() && found.pos.equals(n.getBlockPos()))return found.bounds;
        AABB box=measure.apply(n);
        shapes.put(n,new Entry(n.getBlockPos().immutable(),n.getBlockState(),box));
        return box;
    }
}
