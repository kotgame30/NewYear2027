package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="com.anthonyhilyard.equipmentcompare.gui.ComparisonTooltips",remap=false)
abstract class CompareMixin {
    // When Equipment Compare is present, compare a fur coat with the player's
    // coat, even if they are wearing a different chestplate over it.
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack frostwardrobe$compare(LocalPlayer p,EquipmentSlot slot,GuiGraphics g,
            ClientTooltipPositioner placement,int x,int y,ItemStack incoming,Minecraft mc,Font font,Screen screen) {
        int i=Clothes.part(incoming);
        return i>=0 ? Clothes.of(p).getItem(i) : p.getItemBySlot(slot);
    }
}
