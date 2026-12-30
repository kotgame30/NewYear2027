package fw.winter.mixin;

import com.alrex.parcool.client.input.ParCoolKeyBinds;
import com.alrex.parcool.common.action.impl.HangOn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Use a single contextual key unless the player selects a separate ledge key.
// No duplicate GLFW bindings or synthetic key presses.
@Mixin(value=HangOn.class, remap=false)
abstract class LedgeInputMixin {
    @Inject(method="getKeyBind", at=@At("HEAD"), cancellable=true)
    private void frostwinter$ledge(CallbackInfoReturnable<ParCoolKeyBinds.IStateProvider> result) {
        if (ParCoolKeyBinds.HANG.key().isUnbound()) result.setReturnValue(ParCoolKeyBinds.CRAWL);
    }
}
