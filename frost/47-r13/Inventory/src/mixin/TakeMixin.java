package fw.inventory.mixin;

import fw.inventory.FrostInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe real pickups on the game thread, before vanilla removes the item entity. */
@Mixin(ClientPacketListener.class)
abstract class TakeMixin {
    @Inject(method = "handleTakeItemEntity", at = @At("HEAD"))
    private void frostinventory$take(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
        var mc = Minecraft.getInstance();
        if (mc.isSameThread() && mc.player != null && mc.level != null
                && packet.getPlayerId() == mc.player.getId()
                && mc.level.getEntity(packet.getItemId()) instanceof ItemEntity drop) {
            FrostInventory.pickedUp(drop.getItem(), packet.getAmount());
        }
    }
}
