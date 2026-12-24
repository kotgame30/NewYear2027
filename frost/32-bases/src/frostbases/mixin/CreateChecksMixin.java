package frostbases.mixin;

import frostbases.RaidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create 6.0.10. Early denial, before mounted storage is detached. Optional target. */
@Pseudo
@Mixin(targets="com.simibubi.create.api.contraption.BlockMovementChecks", remap=false)
abstract class CreateChecksMixin {
    @Inject(method="isMovementAllowed", at=@At("HEAD"), cancellable=true)
    private static void frostbases$assemble(BlockState state, Level w, BlockPos pos, CallbackInfoReturnable<Boolean> ci) {
        if (RaidPolicy.held(w, pos) || RaidPolicy.closedInventory(w, pos)) ci.setReturnValue(false);
    }
}
