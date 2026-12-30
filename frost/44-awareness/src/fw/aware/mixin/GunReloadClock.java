package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
@Mixin(value=ModernKineticGunScriptAPI.class,remap=false)
abstract class GunReloadClock {
    // All magazine and shell-by-shell scripts use this clock, including interruption.
    @Inject(method="getReloadTime",at=@At("RETURN"),cancellable=true)
    private void frosteye$progress(CallbackInfoReturnable<Long> cir){
        var api=(ModernKineticGunScriptAPI)(Object)this;
        long ms=cir.getReturnValue();
        if(ms<=0)return;
        long time=Firearms.reloadClock(api.getShooter(),api.getItemStack(),ms);
        if(time!=ms)cir.setReturnValue(time);
    }
}
