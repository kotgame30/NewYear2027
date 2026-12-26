package frostbases.mixin;

import frostbases.RaidPolicy;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HopperBlockEntity.class)
abstract class HopperMixin {
    @Inject(method="tryMoveItems", at=@At("HEAD"), cancellable=true)
    private static void frostbases$push(Level w, BlockPos pos, BlockState state, HopperBlockEntity hopper,
                                         BooleanSupplier move, CallbackInfoReturnable<Boolean> ci) {
        Direction to=state.getValue(HopperBlock.FACING);
        if (RaidPolicy.closedInventory(w, pos) || RaidPolicy.blockedHopperFace(w, pos.relative(to),to.getOpposite()))
            ci.setReturnValue(false);
    }
    @Inject(method="suckInItems", at=@At("HEAD"), cancellable=true)
    private static void frostbases$pull(Level w, Hopper hopper, CallbackInfoReturnable<Boolean> ci) {
        BlockPos pos = BlockPos.containing(hopper.getLevelX(), hopper.getLevelY(), hopper.getLevelZ());
        if (RaidPolicy.closedInventory(w, pos) || RaidPolicy.blockedHopperFace(w,pos.above(),Direction.DOWN)) ci.setReturnValue(false);
    }
}
