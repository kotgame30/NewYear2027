package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import fw.wardrobe.WardrobeView;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
abstract class InventoryViewMixin {
    @Inject(method="renderBg",at=@At("TAIL"))
    private void frostwardrobe$draw(GuiGraphics g,float delta,int x,int y,CallbackInfo ci){
        WardrobeView.draw((InventoryScreen)(Object)this,g,false);
    }
}
