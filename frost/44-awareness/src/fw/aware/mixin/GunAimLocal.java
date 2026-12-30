package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import fw.aware.FirearmView;
import com.tacz.guns.client.gameplay.LocalPlayerAim;
import com.tacz.guns.client.gameplay.LocalPlayerDataHolder;
@Mixin(value=LocalPlayerAim.class,remap=false)
abstract class GunAimLocal {
    @Shadow @Final private LocalPlayerDataHolder data;
    @ModifyArg(method="getAlphaProgress",at=@At(value="INVOKE",target="Ljava/lang/Math;max(FF)F"),index=1)
    private float frosteye$aim(float value){return data.clientIsAiming?FirearmView.aimTime(value):value;}
}
