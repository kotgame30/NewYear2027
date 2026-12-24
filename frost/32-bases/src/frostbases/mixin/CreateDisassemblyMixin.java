package frostbases.mixin;

import frostbases.CreateBridge;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.simibubi.create.content.contraptions.AbstractContraptionEntity", remap=false)
abstract class CreateDisassemblyMixin {
    @Inject(method="disassemble", at=@At("HEAD"), cancellable=true)
    private void frostbases$beforeUnpack(CallbackInfo ci) {
        if (CreateBridge.obstructed((Entity)(Object)this)) ci.cancel();
    }
}
