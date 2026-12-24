package frostbases.mixin;

import frostbases.RaidPolicy;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
abstract class FireMixin {
    @Inject(method="checkBurnOut", at=@At("HEAD"), cancellable=true)
    private void frostbases$burn(Level w, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) {
        if (RaidPolicy.held(w, pos)) ci.cancel();
    }
}
