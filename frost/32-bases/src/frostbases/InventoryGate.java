package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.*;

/** Check retained handlers at use time as well as when a pipe first connects. */
public class InventoryGate implements IItemHandler {
    private final Level world;
    private final BlockPos pos;
    private final BlockEntity source;
    private final IItemHandler handler;

    private InventoryGate(Level w, BlockPos p, BlockEntity source, IItemHandler handler) {
        world = w; pos = p.immutable(); this.source = source; this.handler = handler;
    }
    public static Object of(Level w, BlockPos pos, BlockEntity be, Object result) {
        if (!(result instanceof IItemHandler h) || ShelterService.forLevel(w) == null) return result;
        // The soldering bench owns two non-modifiable, opt-in, sided handlers.
        // Each operation also validates identity, ticking, freeze and permissions.
        // Do not open the general machine gate for any other item capability.
        if(h instanceof Plant.Feed)return h;
        if (RaidPolicy.closedInventory(w, pos)) return null;
        if (be == null) be = w.getBlockEntity(pos);
        if (h instanceof IItemHandlerModifiable mod) return new Modifiable(w, pos, be, mod);
        return new InventoryGate(w, pos, be, h);
    }
    final boolean closed() {
        return RaidPolicy.closedInventory(world, pos) ||
            source != null && (source.isRemoved() || world.getBlockEntity(pos) != source);
    }
    @Override public int getSlots() { return closed() ? 0 : handler.getSlots(); }
    @Override public ItemStack getStackInSlot(int i) { return closed() ? ItemStack.EMPTY : handler.getStackInSlot(i); }
    @Override public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
        return closed() ? stack : handler.insertItem(i, stack, simulate);
    }
    @Override public ItemStack extractItem(int i, int count, boolean simulate) {
        return closed() ? ItemStack.EMPTY : handler.extractItem(i, count, simulate);
    }
    @Override public int getSlotLimit(int i) { return closed() ? 0 : handler.getSlotLimit(i); }
    @Override public boolean isItemValid(int i, ItemStack stack) { return !closed() && handler.isItemValid(i, stack); }

    private static final class Modifiable extends InventoryGate implements IItemHandlerModifiable {
        final IItemHandlerModifiable mod;
        Modifiable(Level w, BlockPos pos, BlockEntity be, IItemHandlerModifiable mod) {
            super(w, pos, be, mod); this.mod = mod;
        }
        @Override public void setStackInSlot(int i, ItemStack value) { if (!closed()) mod.setStackInSlot(i, value); }
    }
}
