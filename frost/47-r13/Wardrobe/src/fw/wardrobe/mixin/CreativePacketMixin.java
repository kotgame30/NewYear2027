package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativePacketMixin {
    @Shadow public ServerPlayer player;

    // Vanilla creative sync accepts 1..45. Extend only for a matching garment
    // or removal in one of our slots, retaining every normal validation.
    @ModifyConstant(method="handleSetCreativeModeSlot",constant=@Constant(intValue=45),require=1,allow=1)
    private int frostwardrobe$creativeLimit(int old,ServerboundSetCreativeModeSlotPacket packet) {
        int id=packet.slotNum();
        if(id>=5 && id<=8 && Clothes.part(packet.itemStack())>=0)return 0;
        if(id<=old || id>=player.inventoryMenu.slots.size() || !player.isCreative())return old;
        if(player.inventoryMenu.getSlot(id) instanceof Clothes.GarmentSlot slot &&
                (packet.itemStack().isEmpty() || slot.mayPlace(packet.itemStack())))return id;
        return old;
    }
}
