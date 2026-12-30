package frostdeath;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Campaign-wide. Never edit player inventories or erase existing EnderItems. */
final class NoEnderChest {
    private NoEnderChest() {}

    static void install(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock e) -> {
            if (!e.getItemStack().is(Items.ENDER_CHEST)
                    && !e.getLevel().getBlockState(e.getPos()).is(Blocks.ENDER_CHEST)) return;
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
            // The local client may cancel before a server packet is sent.
            if (e.getLevel().isClientSide()) {
                e.getEntity().displayClientMessage(Component.literal("Эндер-сундуки отключены"), true);
            }
        });
        bus.addListener(EventPriority.HIGHEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (e.getPlacedBlock().is(Blocks.ENDER_CHEST)) e.setCanceled(true);
        });
    }
}
