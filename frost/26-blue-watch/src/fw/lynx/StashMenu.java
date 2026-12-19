package fw.lynx;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Native inventory operations on the live block inventory. No escrow or copying on close. */
public final class StashMenu extends AbstractContainerMenu {
    private final Stash.Cache cache;
    private final Player viewer;
    StashMenu(int id, Inventory inv, Stash.Cache cache) {
        super(Stash.MENU.get(), id);
        this.cache = cache;
        viewer = inv.player;
        SimpleContainer storage = cache == null ? new SimpleContainer(3) : cache.slots;
        for (int i = 0; i < 3; i++) addSlot(new Slot(storage, i, 54 + 26 * i, 25));
        for (int y = 0; y < 3; y++)
            for (int x = 0; x < 9; x++)
                addSlot(new Slot(inv, x + 9 * y + 9, 8 + x * 18, 68 + y * 18));
        for (int x = 0; x < 9; x++) addSlot(new Slot(inv, x, 8 + x * 18, 126));
    }

    @Override public boolean stillValid(Player player) {
        return viewer == player && (cache == null ? player.level().isClientSide : cache.valid(player));
    }

    @Override public void clicked(int id, int button, ClickType type, Player player) {
        if (player.containerMenu == this && stillValid(player)) super.clicked(id, button, type, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (player.containerMenu != this || !stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack live = slot.getItem();
        ItemStack before = live.copy();
        boolean moved = index < 3 ? moveItemStackTo(live, 3, slots.size(), true) : moveItemStackTo(live, 0, 3, false);
        if (!moved) return ItemStack.EMPTY;
        if (live.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, live);
        return before;
    }
}
