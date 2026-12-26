package frostbases.mixin;

import frostbases.CreateBridge;
import frostbases.RaidPolicy;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both a retained portable storage link and the carriage can cross a perimeter. */
@Pseudo
@Mixin(targets="com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceBlockEntity",remap=false)
abstract class CreateSocketMixin {
    @Shadow protected Entity connectedEntity;

    @Inject(method="canTransfer",at=@At("RETURN"),cancellable=true)
    private void frostbases$closeDock(CallbackInfoReturnable<Boolean> ci){
        if(!ci.getReturnValueZ())return;
        var dock=(BlockEntity)(Object)this;
        if(RaidPolicy.frozen(dock.getLevel(),dock.getBlockPos()) || CreateBridge.protectedCargo(connectedEntity))
            ci.setReturnValue(false);
    }
}
