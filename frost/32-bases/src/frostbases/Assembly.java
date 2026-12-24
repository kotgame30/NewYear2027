package frostbases;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** South-facing player sees the lower anchor on the left. Other cells are non-inventory proxies.
 * Legacy, one-cell hardware has no extra cells and must never grow through someone's ceiling. */
final class Assembly extends Block {
    private enum Piece implements StringRepresentable {
        HEAD, UPPER, SIDE, CORNER;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    private static final EnumProperty<Piece> PIECE = EnumProperty.create("piece", Piece.class);
    private static final VoxelShape HEAD = Shapes.or(Block.box(0,0,0,16,13,16), Block.box(2,13,1,14,16,15));

    Assembly() {
        super(Properties.of().strength(5f, 3600000f).sound(SoundType.METAL)
            .noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(PIECE, Piece.HEAD).setValue(Equipment.FACING, Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PIECE, Equipment.FACING);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter w, BlockPos pos, CollisionContext ctx) {
        return state.getValue(PIECE) == Piece.HEAD ? HEAD : Shapes.block();
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    static List<BlockPos> cells(BlockPos root, Direction facing, boolean core) {
        if (facing == null) return List.of(root);
        if (core) return List.of(root, root.above());
        BlockPos side = root.relative(facing.getCounterClockWise());
        return List.of(root, root.above(), side, side.above());
    }
    static List<BlockPos> cells(Node node) {
        return cells(node.getBlockPos(), node.tall() ? node.facing() : null, node.core());
    }
    static BlockState part(BlockState state, int i) {
        var piece = state.is(FrostBases.CORE.get()) ? Piece.HEAD :
            switch (i) { case 1 -> Piece.UPPER; case 2 -> Piece.SIDE; default -> Piece.CORNER; };
        return FrostBases.FRAME.get().defaultBlockState().setValue(PIECE, piece)
            .setValue(Equipment.FACING, state.getValue(Equipment.FACING));
    }
    private static BlockPos anchor(BlockPos pos, BlockState state) {
        Direction side = state.getValue(Equipment.FACING).getClockWise();
        return switch (state.getValue(PIECE)) {
            case HEAD, UPPER -> pos.below();
            case SIDE -> pos.relative(side);
            case CORNER -> pos.relative(side).below();
        };
    }
    static Node resolve(Level w, BlockPos pos) {
        if (!w.hasChunkAt(pos)) return null;
        BlockState state = w.getBlockState(pos);
        if (state.getBlock() instanceof Equipment)
            return w.getBlockEntity(pos) instanceof Node n ? n : null;
        if (!(state.getBlock() instanceof Assembly)) return null;
        BlockPos root = anchor(pos, state);
        if (!w.hasChunkAt(root) || !(w.getBlockEntity(root) instanceof Node node) ||
                !node.tall() || node.facing() != state.getValue(Equipment.FACING)
                || node.core() != (state.getValue(PIECE) == Piece.HEAD)) return null;
        return node;
    }
    static boolean complete(Node node) {
        Level w = node.getLevel();
        if (w == null || node.isRemoved()) return false;
        for (BlockPos pos : cells(node)) if (resolve(w, pos) != node) return false;
        return true;
    }

    /** Check the entire footprint BEFORE the first write. Refuse replacing fluids, other equipment,
     * protected terrain, unloaded chunks, world-border cells and occupied space. */
    static boolean fits(BlockPlaceContext ctx, BlockState state) {
        var w = ctx.getLevel();
        var player = ctx.getPlayer();
        BlockPos root = ctx.getClickedPos();
        if (player == null) return false;
        var s = ShelterService.forLevel(w);
        boolean core = state.is(FrostBases.CORE.get());
        var positions = cells(root, state.getValue(Equipment.FACING), core);
        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            if (w.isOutsideBuildHeight(pos) || !w.hasChunkAt(pos) || !w.getWorldBorder().isWithinBounds(pos)
                || !w.mayInteract(player, pos) || !w.getFluidState(pos).isEmpty()) return false;
            if (i > 0 && (!w.getBlockState(pos).canBeReplaced() ||
                    !w.isUnobstructed(part(state, i), pos, CollisionContext.of(player)))) return false;
            if (s != null && !s.mayExtend(root, pos, state)) return false;
        }
        return true;
    }
    static boolean setParts(Level w, BlockPos root, BlockState state) {
        var positions = cells(root, state.getValue(Equipment.FACING), state.is(FrostBases.CORE.get()));
        for (int i = 1; i < positions.size(); i++) {
            BlockPos at = positions.get(i);
            if (!w.getBlockState(at).canBeReplaced() || !w.setBlock(at, part(state, i), Block.UPDATE_CLIENTS)) {
                // Only roll back the newly created assembly. Existing cells are never harvested.
                w.removeBlock(root, false);
                return false;
            }
        }
        return true;
    }
    static void removeParts(Level w, BlockPos root, BlockState state) {
        if (!state.getValue(Equipment.TALL)) return;
        var positions = cells(root, state.getValue(Equipment.FACING), state.is(FrostBases.CORE.get()));
        for (int i = 1; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            if (w.hasChunkAt(pos) && w.getBlockState(pos) == part(state, i)) w.removeBlock(pos, false);
        }
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level w, BlockPos pos, Player who, BlockHitResult hit) {
        Node n = resolve(w, pos);
        var s = ShelterService.forLevel(w);
        if (n != null && who instanceof ServerPlayer p && s != null && !InatorButton.press(n,p,hit)) s.interact(p, n);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override public ItemStack getCloneItemStack(BlockState state, HitResult hit, LevelReader level, BlockPos pos, Player player) {
        Node n = level instanceof Level w ? resolve(w, pos) : null;
        return n == null ? ItemStack.EMPTY : n.kit();
    }
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            boolean harvest, FluidState fluid) {
        Node n = resolve(level, pos);
        if (n == null) return !RaidPolicy.held(level, pos) && super.onDestroyedByPlayer(state, level, pos, player, false, fluid);
        if (level.isClientSide) return false;
        ShelterService s = ShelterService.forLevel(level);
        if (s == null || !(player instanceof ServerPlayer p) || !Assembly.complete(n)) return false;
        if (RaidPolicy.held(level, pos) && !s.dismantle(p, n, pos)) return false;
        // The clicked proxy has no loot table. Only the anchor can ever produce a single unbound kit.
        return level.destroyBlock(n.getBlockPos(), !p.isCreative(), p);
    }
}
