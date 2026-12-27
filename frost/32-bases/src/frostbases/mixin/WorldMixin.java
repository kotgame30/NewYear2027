package frostbases.mixin;

import frostbases.CreateBridge;
import frostbases.Protection;
import frostbases.RaidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class WorldMixin {
    @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at=@At("HEAD"), cancellable=true)
    private void frostbases$write(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> ci) {
        if (Protection.denyWrite((Level)(Object)this, pos, state)) ci.setReturnValue(false);
    }
    @Inject(method="destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at=@At("HEAD"), cancellable=true)
    private void frostbases$beforeDrops(BlockPos pos, boolean drop, Entity actor, int depth, CallbackInfoReturnable<Boolean> ci) {
        Level w=(Level)(Object)this;
        if (RaidPolicy.held(w,pos) || CreateBridge.locked(w,pos)) ci.setReturnValue(false);
    }
}
