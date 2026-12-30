package fw.aware.mixin;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the local hand rig through a BC wind-up. Neither other items nor the third person animation stack is replaced. */
@Pseudo
@Mixin(targets="net.bettercombat.client.compat.FirstPersonAnimationCompatibility",remap=false)
abstract class FirstGrip {
    @Inject(method="firstPersonMode",at=@At("HEAD"),cancellable=true)
    private static void winter$localHands(CallbackInfoReturnable<FirstPersonMode> ci){
        if(fw.aware.WinterHands.customStrike())ci.setReturnValue(FirstPersonMode.NONE);
    }
}
