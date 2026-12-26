package fw.market;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

final class NoticeBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<NoticeBlock> CODEC=MapCodec.unit(NoticeBlock::new);
    static final EnumProperty<DoubleBlockHalf> HALF=BlockStateProperties.DOUBLE_BLOCK_HALF;
    public MapCodec<NoticeBlock> codec(){return CODEC;}
    NoticeBlock(){
        super(BlockBehaviour.Properties.of().strength(-1,3600000).noOcclusion().noLootTable()
            .sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK).lightLevel(state->7));
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH).setValue(HALF,DoubleBlockHalf.LOWER));
    }
    static BlockState upper(BlockState state){return state.setValue(HALF,DoubleBlockHalf.UPPER);}
    static boolean isUpper(BlockState state){
        return state.getBlock() instanceof NoticeBlock&&state.getValue(HALF)==DoubleBlockHalf.UPPER;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,HALF);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var top=c.getClickedPos().above();
        if(c.getLevel().isOutsideBuildHeight(top)||!c.getLevel().isEmptyBlock(top))return null;
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override public void setPlacedBy(Level world,BlockPos pos,BlockState state,LivingEntity player,ItemStack stack){
        if(!isUpper(state))world.setBlock(pos.above(),upper(state),Block.UPDATE_ALL);
    }
    @Override protected BlockState updateShape(BlockState state,Direction side,BlockState other,LevelAccessor world,
                                               BlockPos pos,BlockPos neighbor){
        if(side==(isUpper(state)?Direction.DOWN:Direction.UP)){
            if(!other.is(this)||isUpper(other)==isUpper(state))return Blocks.AIR.defaultBlockState();
            return state.setValue(FACING,other.getValue(FACING));
        }
        return super.updateShape(state,side,other,world,pos,neighbor);
    }
    // Both halves can receive clicks, but the complete model is drawn only once.
    @Override protected RenderShape getRenderShape(BlockState state){
        return isUpper(state)?RenderShape.INVISIBLE:RenderShape.MODEL;
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext c){
        boolean upper=isUpper(state);
        int edge=upper?4:5,h=upper?13:16;
        return state.getValue(FACING).getAxis()==Direction.Axis.Z
            ?box(0,0,edge,16,h,16-edge):box(edge,0,0,16-edge,h,16);
    }
}
