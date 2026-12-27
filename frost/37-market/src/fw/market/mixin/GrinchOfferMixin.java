package fw.market.mixin;

import fw.market.Legacy;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="groundwork.Settings$Offer", remap=false)
abstract class GrinchOfferMixin {
    // Capture the existing world's configured goods, including custom tea effects.
    @Inject(method="<init>", at=@At("RETURN"))
    private void market$stock(int price, ItemStack item, CallbackInfo ci) {
        Legacy.stock(price,item);
    }
}
