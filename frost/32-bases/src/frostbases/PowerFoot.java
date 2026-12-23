package frostbases;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;

/** Right end of an engine or upper half of a battery. No inventory or electrical endpoint. */
final class PowerFoot extends Block {
    PowerFoot() {
        super(Properties.of().strength(3, 1200).sound(SoundType.METAL).noOcclusion()
            .noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(Equipment.FACING, Direction.NORTH).setValue(Equipment.TALL, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(Equipment.FACING, Equipment.TALL);
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    static BlockState part(BlockState s) {
        return FrostBases.POWER_FOOT.get().defaultBlockState().setValue(Equipment.FACING, s.getValue(Equipment.FACING))
            .setValue(Equipment.TALL, ((PowerBlock)s.getBlock()).type == PowerType.BATTERY);
    }
    static BlockPos other(BlockState s, BlockPos root) {
        return ((PowerBlock)s.getBlock()).type == PowerType.BATTERY ? root.above() :
            root.relative(s.getValue(Equipment.FACING).getCounterClockWise());
    }
    static BlockPos anchor(BlockState s, BlockPos p) {
        return s.getValue(Equipment.TALL) ? p.below() : p.relative(s.getValue(Equipment.FACING).getClockWise());
    }
    private static PowerNode resolve(Level w, BlockState s, BlockPos pos) {
        BlockPos root = anchor(s, pos);
        if (!w.hasChunkAt(root) || !(w.getBlockEntity(root) instanceof PowerNode n)
                || !n.type().paired() || part(n.getBlockState()) != s) return null;
        return n;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level w, BlockPos pos, Player who, BlockHitResult hit) {
        if (who instanceof ServerPlayer p && resolve(w, s, pos) instanceof PowerNode n) n.open(p);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level w, BlockPos pos,
            Player p, InteractionHand hand, BlockHitResult hit) {
        if (PowerBlock.attachment(stack) && hit.getDirection() != s.getValue(Equipment.FACING))
            return PowerBlock.guide(s.getValue(Equipment.TALL) ? PowerType.BATTERY : PowerType.GENERATOR, p, w);
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override public ItemStack getCloneItemStack(BlockState s, HitResult hit, LevelReader view, BlockPos pos, Player player) {
        PowerNode n = view instanceof Level w ? resolve(w, s, pos) : null;
        return n == null ? ItemStack.EMPTY : n.kit(false);
    }
    @Override public boolean onDestroyedByPlayer(BlockState state, Level w, BlockPos pos, Player player,
            boolean harvest, FluidState fluid) {
        if (w.isClientSide || !w.hasChunkAt(anchor(state, pos)) || RaidPolicy.held(w, pos)) return false;
        PowerNode n = resolve(w, state, pos);
        if (n == null) return super.onDestroyedByPlayer(state, w, pos, player, false, fluid);
        // Delegate exactly once. Removing the anchor also releases the fuel and clears this cell.
        return n.editableFootprint() && w.destroyBlock(n.getBlockPos(), !player.isCreative() && harvest, player);
    }
}
