package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.minecraft.world.inventory.ArmorSlot")
abstract class ArmorSlotMixin {
    @Shadow @Final private LivingEntity owner;
    @Inject(method="mayPlace",at=@At("HEAD"),cancellable=true)
    private void frostwardrobe$separate(ItemStack incoming,CallbackInfoReturnable<Boolean> cir) {
        if(owner instanceof Player && Clothes.part(incoming)>=0) cir.setReturnValue(false);
    }
}
