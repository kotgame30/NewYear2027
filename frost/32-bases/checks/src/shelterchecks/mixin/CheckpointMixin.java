package shelterchecks.mixin;

import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import shelterchecks.Scenario;

/** Copy the exact on-disk crash images on either side of the player's receipt. Never halt a running server. */
@Mixin(targets="frostbases.BaseStore", remap=false)
abstract class CheckpointMixin {
    private static final String SAVE = "Lfrostbases/BaseStore;persistPlayer(Lnet/minecraft/server/level/ServerPlayer;ZI)V";
    @Inject(method="transfer", at=@At(value="INVOKE", target=SAVE, ordinal=1))
    private void beforeReceipt(CallbackInfoReturnable<UUID> ci) { Scenario.snapshot("before"); }
    @Inject(method="transfer", at=@At(value="INVOKE", target=SAVE, ordinal=1, shift=At.Shift.AFTER))
    private void afterReceipt(CallbackInfoReturnable<UUID> ci) { Scenario.snapshot("after"); }
}
