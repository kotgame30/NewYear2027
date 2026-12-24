package frostbases.mixin;

import frostbases.BuildLedger;
import frostbases.CreateBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class BuildLedgerMixin {
    // At this point the chunk is resident. Do not fetch a chunk or construct
    // block entities while filtering a replacement by fluid or automation.
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
        at=@At("HEAD"),cancellable=true)
    private void frostbases$keepDrive(BlockPos pos,BlockState next,boolean moving,CallbackInfoReturnable<BlockState> result){
        var be=((LevelChunk)(Object)this).getBlockEntities().get(pos);
        if(be instanceof CreateBridge.Drive && !next.is(be.getBlockState().getBlock()) && CreateBridge.locked(be))
            result.setReturnValue(null);
    }

    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
        at=@At("RETURN"))
    private void frostbases$forget(BlockPos pos,BlockState state,boolean moving,CallbackInfoReturnable<BlockState> result){
        BuildLedger.changed((LevelChunk)(Object)this,pos,result.getReturnValue(),state,moving);
    }
}
