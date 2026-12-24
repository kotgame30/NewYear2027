package privateatlas;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class SheetPaper {
    static boolean available(Player player) {
        return !find(player).isEmpty();
    }

    /** The server resolves this stack again before making a physical copy. */
    static ItemStack find(Player player) {
        if (player == null) return ItemStack.EMPTY;
        ItemStack offhand = player.getOffhandItem();
        if (plain(offhand)) return offhand;
        for (ItemStack stack : player.getInventory().items) {
            if (plain(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private static boolean plain(ItemStack stack) {
        return stack.is(Items.PAPER) && ItemStack.isSameItemSameComponents(stack, Items.PAPER.getDefaultInstance());
    }

    private SheetPaper() {}
}
