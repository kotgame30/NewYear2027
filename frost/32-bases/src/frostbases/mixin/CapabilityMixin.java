package frostbases.mixin;

import frostbases.InventoryGate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BlockCapability.class, remap=false)
abstract class CapabilityMixin {
    @Inject(method="getCapability", at=@At("RETURN"), cancellable=true)
    private void frostbases$inventory(Level w, BlockPos pos, BlockState state, BlockEntity be, Object side,
                                      CallbackInfoReturnable<Object> ci) {
        if ((Object)this == Capabilities.ItemHandler.BLOCK && ci.getReturnValue() != null)
            ci.setReturnValue(InventoryGate.of(w, pos, be, ci.getReturnValue()));
    }
}
