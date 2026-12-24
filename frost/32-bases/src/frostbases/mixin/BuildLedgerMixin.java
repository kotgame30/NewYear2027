package frostbases.mixin;

import frostbases.BuildLedger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class BuildLedgerMixin {
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
        at=@At("RETURN"))
    private void frostbases$forget(BlockPos pos,BlockState state,boolean moving,CallbackInfoReturnable<BlockState> result){
        BuildLedger.changed((LevelChunk)(Object)this,pos,result.getReturnValue(),state,moving);
    }
}
