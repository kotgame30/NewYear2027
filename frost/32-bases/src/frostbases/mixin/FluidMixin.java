package frostbases.mixin;

import frostbases.RaidPolicy;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlowingFluid.class)
abstract class FluidMixin {
    @Inject(method="spreadTo", at=@At("HEAD"), cancellable=true)
    private void frostbases$beforeWashout(LevelAccessor level, BlockPos pos, BlockState state, Direction side,
                                          FluidState fluid, CallbackInfo ci) {
        if (level instanceof Level w && (RaidPolicy.held(w, pos) || RaidPolicy.frozen(w, pos.relative(side.getOpposite()))))
            ci.cancel();
    }
}
