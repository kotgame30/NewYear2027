package frostdeath;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;

/** Static fascia. No item, inventory, block entity, ticker, or message to a player. */
final class GarageSign extends Block {
    static final IntegerProperty TILE=IntegerProperty.create("tile",0,8);
    static final DirectionProperty FACE=BlockStateProperties.HORIZONTAL_FACING;
    GarageSign(){
        super(Properties.of().strength(-1f,3600000f).sound(SoundType.COPPER).lightLevel(s->9)
            .noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(TILE,0).setValue(FACE,Direction.SOUTH));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(FACE,TILE);
    }
    @Override protected BlockState rotate(BlockState state,Rotation rotation){
        return state.setValue(FACE,rotation.rotate(state.getValue(FACE)));
    }
}
