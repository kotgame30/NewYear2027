package groundwork.mixin;

import groundwork.Groundwork;
import groundwork.Integrated;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class ShelterWriteMixin {
    @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
        at=@At("HEAD"),cancellable=true)
    private void protectShelter(BlockPos pos,BlockState state,int flags,int recursion,CallbackInfoReturnable<Boolean> result){
        Level level=(Level)(Object)this;
        if(Integrated.freezes(level) || Groundwork.protects(level,pos) && !Groundwork.isMerchantDockWrite(level,pos,state))result.setReturnValue(false);
    }
}
