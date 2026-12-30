package fw.winter.mixin;

import fw.winter.CombatBridge;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Run before Better Combat turns a click or held left button into an upswing.
// False/release events must pass through so BC clears its held-input state.
@Mixin(value=Minecraft.class, priority=1500)
abstract class CombatInputMixin {
    @Inject(method="startAttack", at=@At("HEAD"), order=500, cancellable=true)
    private void frostwinter$click(CallbackInfoReturnable<Boolean> result) {
        if (CombatBridge.busyWithWeapon(((Minecraft)(Object)this).player)) result.setReturnValue(false);
    }

    @Inject(method="continueAttack", at=@At("HEAD"), order=500, cancellable=true)
    private void frostwinter$hold(boolean held, CallbackInfo callback) {
        Minecraft mc=(Minecraft)(Object)this;
        if ((held || mc.options.keyAttack.isDown()) && CombatBridge.busyWithWeapon(mc.player)) callback.cancel();
    }
}
