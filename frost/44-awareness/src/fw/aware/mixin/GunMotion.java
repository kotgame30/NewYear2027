package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import fw.aware.FirearmView;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
@Mixin(value=ObjectAnimationRunner.class,remap=false)
abstract class GunMotion {
    @Inject(method="elapsedSinceLastUpdate",at=@At("RETURN"),cancellable=true)
    private void frosteye$cadence(CallbackInfoReturnable<Long> ci){
        var runner=(ObjectAnimationRunner)(Object)this;
        long elapsed=ci.getReturnValue();
        if(elapsed>0){
            float speed=FirearmView.duration(runner.getAnimation().name);
            if(speed<1)ci.setReturnValue(Math.round(elapsed/(double)speed));
        }
    }
}
