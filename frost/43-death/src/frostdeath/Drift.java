package frostdeath;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** Decorative hard-packed snow on the shop. No item or inventory. Regular snow
 * layers melt next to the lanterns and can make a later relocation ambiguous. */
final class Drift extends Block {
    private static final VoxelShape[] top=new VoxelShape[9];
    static{for(int i=1;i<=8;i++)top[i]=box(0,0,0,16,i*2,16);}
    Drift(){
        super(Properties.of().strength(-1,3600000).noOcclusion().sound(SoundType.SNOW)
            .noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(SnowLayerBlock.LAYERS,1));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(SnowLayerBlock.LAYERS);
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){
        return top[state.getValue(SnowLayerBlock.LAYERS)];
    }
}
