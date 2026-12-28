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

/** Remote cells are geometry only. Existing engine and battery saves retain tall/facing. */
final class PowerFoot extends Block {
    private static final net.minecraft.world.level.block.state.properties.IntegerProperty EXT =
        net.minecraft.world.level.block.state.properties.IntegerProperty.create("extension", 0, 3);

    PowerFoot() {
        super(Properties.of().strength(3, 1200).sound(SoundType.METAL).noOcclusion().dynamicShape()
            .noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(Equipment.FACING, Direction.NORTH)
            .setValue(Equipment.TALL, false).setValue(EXT, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(Equipment.FACING, Equipment.TALL, EXT);
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter view,
            BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        if(grate(state))return TrapGeometry.shape(PowerType.CUT_GATE,state.getValue(Equipment.FACING),view,pos,true);
        return state.getValue(EXT) >= 2 ? box(4,0,4,12,16,12) : net.minecraft.world.phys.shapes.Shapes.block();
    }
    // A tall=false extension 2 is unused by every earlier shape (wind is always tall).
    static boolean grate(BlockState s){return s.getBlock() instanceof PowerFoot && s.getValue(EXT)==2 && !s.getValue(Equipment.TALL);}
    static BlockState part(BlockState s, int index) {
        PowerType type = ((PowerBlock)s.getBlock()).type;
        if (type.door()) return GateLeaf.part(s,index);
        if(type==PowerType.CUT_GATE)return FrostBases.POWER_FOOT.get().defaultBlockState()
            .setValue(Equipment.FACING,s.getValue(Equipment.FACING)).setValue(EXT,2).setValue(Equipment.TALL,false);
        int ext = type == PowerType.WIND && index > 1 ? index : type == PowerType.BANK && index == 3 ? 1 : 0;
        return FrostBases.POWER_FOOT.get().defaultBlockState().setValue(Equipment.FACING, s.getValue(Equipment.FACING))
            .setValue(Equipment.TALL, !type.wide() || index > 1).setValue(EXT, ext);
    }
    static BlockPos other(BlockState s, BlockPos root, int index) {
        if (!((PowerBlock)s.getBlock()).type.wide()) return root.above(index);
        var base = index == 1 ? root : root.above();
        return index == 2 ? base : base.relative(s.getValue(Equipment.FACING).getCounterClockWise());
    }
    static BlockPos anchor(BlockState s, BlockPos p) {
        if(grate(s))return p.below();
        int ext = s.getValue(EXT);
        if (ext >= 2) return p.below(ext);
        if (s.getValue(Equipment.TALL)) p = p.below();
        return ext == 1 || !s.getValue(Equipment.TALL) ? p.relative(s.getValue(Equipment.FACING).getClockWise()) : p;
    }
    static PowerNode resolve(Level w, BlockState s, BlockPos pos) {
        BlockPos root = anchor(s, pos);
        if (!w.hasChunkAt(root) || !(w.getBlockEntity(root) instanceof PowerNode n)) return null;
        for (int i = 1; i < n.type().cells(); i++)
            if (part(n.getBlockState(), i) == s && other(n.getBlockState(), root, i).equals(pos)) return n;
        return null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level w, BlockPos pos, Player who, BlockHitResult hit) {
        if(who instanceof ServerPlayer p && resolve(w,s,pos) instanceof PowerNode n){
            if(grate(s))n.station.use(p,p.getMainHandItem(),hit);else PhysicalPanel.use(n,p,hit);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level w, BlockPos pos,
            Player p, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof FieldTools) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(grate(s) && !(stack.getItem() instanceof net.minecraft.world.item.BlockItem)){
            if(p instanceof ServerPlayer sp && resolve(w,s,pos) instanceof PowerNode n)n.station.use(sp,stack,hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (!p.isShiftKeyDown() && PowerNode.fuel(stack) &&
                resolve(w,s,pos) instanceof PowerNode n && n.type().engine()) {
            if (p instanceof ServerPlayer sp) PhysicalPanel.feedOrSwitch(n,sp,stack,hit);
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        if (PowerBlock.attachment(stack) && !p.isShiftKeyDown())
            return PowerBlock.guide(resolve(w,s,pos) instanceof PowerNode n ? n.type() : PowerType.BATTERY, p, w);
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
