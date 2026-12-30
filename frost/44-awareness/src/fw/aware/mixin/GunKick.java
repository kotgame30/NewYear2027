package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import fw.aware.FirearmView;
import com.tacz.guns.client.event.CameraSetupEvent;
@Mixin(value=CameraSetupEvent.class,remap=false)
abstract class GunKick {
    @ModifyArg(method="initialCameraRecoil",at=@At(value="INVOKE",target="Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genPitchSplineFunction(F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),index=0)
    private static float frosteye$up(float original){return FirearmView.kick(original,true);}
    @ModifyArg(method="initialCameraRecoil",at=@At(value="INVOKE",target="Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genYawSplineFunction(F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),index=0)
    private static float frosteye$side(float original){return FirearmView.kick(original,false);}
}
