package frostdeath.compat;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.EnderChestBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A deployer or an interaction key may call the block directly, without RightClickBlock. */
@Mixin(EnderChestBlock.class)
abstract class EnderLid {
    @Inject(method="useWithoutItem",at=@At("HEAD"),cancellable=true)
    private void frostdeath$closed(CallbackInfoReturnable<InteractionResult> ci){
        ci.setReturnValue(InteractionResult.FAIL);
    }
}
