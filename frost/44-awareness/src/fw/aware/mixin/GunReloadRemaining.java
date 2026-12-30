package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.entity.shooter.LivingEntityReload;
import net.minecraft.world.entity.LivingEntity;
@Mixin(value=LivingEntityReload.class,remap=false)
abstract class GunReloadRemaining {
    @Shadow @Final private LivingEntity shooter;
    @Inject(method="tickReloadState",at=@At("RETURN"))
    private void frosteye$remaining(CallbackInfoReturnable<ReloadState> ci){
        var state=ci.getReturnValue();
        if(state.getCountDown()>0&&state.getStateType().isReloading()){
            float scale=Firearms.reloadScale(shooter,shooter.getMainHandItem());
            if(scale<1)state.setCountDown(Math.max(1,Math.round(state.getCountDown()*scale)));
        }
    }
}
