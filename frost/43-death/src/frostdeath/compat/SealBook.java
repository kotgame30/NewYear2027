package frostdeath.compat;

import frostdeath.SpecialStock;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The optional target is deliberately isolated from the client and from Talisman slot operations. */
@Pseudo
@Mixin(targets="groundwork.Talisman",remap=false)
abstract class SealBook {
    @Inject(method="accepts(Lnet/minecraft/world/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void frostdeath$book(ItemStack item,CallbackInfoReturnable<Boolean> answer){
        if(SpecialStock.canSealMap(item))answer.setReturnValue(true);
    }
}
