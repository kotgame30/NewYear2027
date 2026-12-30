package frostdeath;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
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
            // An Ender chest in a hand does not prevent interacting with an ordinary container.
            if (!e.getLevel().getBlockState(e.getPos()).is(Blocks.ENDER_CHEST)) return;
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
            // The local client may cancel before a server packet is sent.
            if (e.getLevel().isClientSide()) {
                e.getEntity().displayClientMessage(Component.literal("Эндер-сундуки отключены"), true);
            }
        });
        bus.addListener(EventPriority.HIGHEST, (PlayerContainerEvent.Open e) -> {
            if(e.getEntity() instanceof ServerPlayer p && e.getContainer() instanceof ChestMenu menu &&
               menu.getContainer() instanceof PlayerEnderChestContainer && p.containerMenu==menu)p.closeContainer();
        });
        bus.addListener(EventPriority.HIGHEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (e.getPlacedBlock().is(Blocks.ENDER_CHEST)) e.setCanceled(true);
        });
    }
}
