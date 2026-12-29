package frostdeath;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.PushReaction;

/** Static test fixture. It has no item, block entity, inventory or recipe. */
final class Counter extends Block {
    // Never set in a world. Allows the renderer to bake the sealed pack without registering an item.
    static final net.minecraft.world.level.block.state.properties.BooleanProperty PREVIEW=
        net.minecraft.world.level.block.state.properties.BooleanProperty.create("parcel");
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,net.minecraft.world.level.block.state.BlockState> builder){
        builder.add(PREVIEW);
    }
    static final BlockPos SITE=new BlockPos(104,64,96);
    Counter(){
        super(Properties.of().strength(-1f,3600000f).sound(SoundType.WOOD)
            .noOcclusion().lightLevel(s->6).noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(PREVIEW,false));
    }
}
