package frostdeath.compat;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No decrement, sound, credit or transient placement if a machine goes straight to BlockItem.place. */
@Mixin(BlockItem.class)
abstract class EnderPlacement {
    @Inject(method="place(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/InteractionResult;",
            at=@At("HEAD"),cancellable=true)
    private void frostdeath$noPersonalStorage(CallbackInfoReturnable<InteractionResult> ci){
        if(((BlockItem)(Object)this).getBlock()==Blocks.ENDER_CHEST)ci.setReturnValue(InteractionResult.FAIL);
    }
}
