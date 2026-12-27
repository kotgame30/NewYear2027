package northatlas.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.tacz.guns.resource.GunPackLoader",remap=false)
public abstract class CombatLoader {
    @Inject(method="loadPacks",at=@At("HEAD"),remap=false)
    private void frostwar$prepare(CallbackInfo ci) {
        northatlas.CombatPack.prepare();
    }
}
