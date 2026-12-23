package frostbases.mixin;

import frostbases.RaidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({DispenserBlock.class, DropperBlock.class})
abstract class DispenserMixin {
    @Inject(method="dispenseFrom", at=@At("HEAD"), cancellable=true)
    private void frostbases$dispense(ServerLevel w, BlockState state, BlockPos pos, CallbackInfo ci) {
        if (RaidPolicy.closedInventory(w, pos) || RaidPolicy.closedInventory(w, pos.relative(state.getValue(DispenserBlock.FACING))))
            ci.cancel();
    }
}
