package fw.entracte;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

class TentBlock extends Block {
    static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 26);

    TentBlock() {
        super(Properties.of().noOcclusion().dynamicShape().noLootTable().noTerrainParticles()
            .strength(-1f, 3600000f).pushReaction(PushReaction.BLOCK).forceSolidOff()
            .isSuffocating((s,l,p) -> false).isViewBlocking((s,l,p) -> false)
            .isValidSpawn((s,l,p,t) -> false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CELL);
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter view, BlockPos p, CollisionContext ctx) {
        TentState t = view instanceof Level level ? Tent.at(level, p, s) : null;
        return t == null ? Shapes.empty() : t.shape(s.getValue(CELL), true);
    }

    @Override protected VoxelShape getCollisionShape(BlockState s, BlockGetter view, BlockPos p, CollisionContext ctx) {
        TentState t = view instanceof Level level ? Tent.at(level, p, s) : null;
        return t == null ? Shapes.empty() : t.shape(s.getValue(CELL), false);
    }

    @Override protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter view, BlockPos p) {
        return Shapes.empty();
    }

    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter view, BlockPos p) {
        return Shapes.empty();
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                      Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand == InteractionHand.MAIN_HAND) useWithoutItem(state, level, pos, player, hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                        Player player, BlockHitResult hit) {
        if (!level.isClientSide && !player.isSpectator()) {
            TentState t = Tent.at(level, pos, state);
            if (t != null) t.interact(player, hit.getLocation());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState old, Level level, BlockPos pos, BlockState next, boolean piston) {
        if (level instanceof ServerLevel server && EntrActe.active(server) && !old.is(next.getBlock())
                && old.getValue(CELL)==Tent.HUB && server.getBlockEntity(pos) instanceof TentState tent)
            tent.detached(server);
        super.onRemove(old, level, pos, next, piston);
        if (!(level instanceof ServerLevel server) || old.is(next.getBlock())) return;
        BlockPos hub = Tent.center(pos, old);
        if (!EntrActe.active(server) || server.restoringBlockSnapshots) return;
        if (old.getValue(CELL) == Tent.HUB) {
            Tent.clearPanels(server, hub);
        } else if (server.isLoaded(hub) && server.getBlockState(hub).getBlock() instanceof Center) {
            // The outgoing center is already absent while its own cleanup runs.
            Tent.remove(server, hub);
        }
    }

    // Only the hub has a block entity. Proxies are stateless and never tick.
    static final class Center extends TentBlock implements EntityBlock {
        Center() { registerDefaultState(defaultBlockState().setValue(CELL, Tent.HUB)); }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new TentState(pos, state);
        }

        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
                Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide || type != Tent.type()) return null;
            return (l, p, s, entity) -> ((TentState) entity).tick((ServerLevel) l);
        }
    }
}
