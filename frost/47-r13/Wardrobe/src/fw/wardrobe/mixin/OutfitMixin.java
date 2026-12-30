package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(HumanoidArmorLayer.class)
abstract class OutfitMixin {
    // Change the model lookup only. Equipment, enchantment and combat queries
    // always see the player's real armor, even on an otherwise empty slot.
    @Redirect(method="renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack frostwardrobe$visible(LivingEntity entity, EquipmentSlot slot) {
        var actual=entity.getItemBySlot(slot);
        if(!actual.isEmpty() || !(entity instanceof Player p))return actual;
        int i=Clothes.part(slot);
        if(i<0)return actual;
        if(p.isLocalPlayer())return Clothes.of(p).getItem(i);
        int bits=((Clothes.Appearance)p).frostwardrobe$getMask();
        return (bits & (1<<i))!=0 ? Clothes.example(i) : actual;
    }
}
