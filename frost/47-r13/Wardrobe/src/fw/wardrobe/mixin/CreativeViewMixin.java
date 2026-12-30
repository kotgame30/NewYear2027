package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import fw.wardrobe.WardrobeView;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeViewMixin {
    @ModifyArgs(method="selectTab",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V"))
    private void frostwardrobe$position(Args args) {
        if(args.get(0) instanceof Clothes.GarmentSlot slot){
            args.set(2,Clothes.creativeX(slot.part));
            args.set(3,Clothes.creativeY(slot.part));
        }
    }

    @Inject(method="renderBg",at=@At("TAIL"))
    private void frostwardrobe$draw(GuiGraphics g,float delta,int x,int y,CallbackInfo ci){
        var screen=(CreativeModeInventoryScreen)(Object)this;
        if (screen.isInventoryOpen()) WardrobeView.draw(screen,g,true);
    }
}
