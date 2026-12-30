package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import com.tacz.guns.entity.shooter.LivingEntityAim;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.world.entity.LivingEntity;
@Mixin(value=LivingEntityAim.class,remap=false)
abstract class GunAiming {
    @Shadow @Final private LivingEntity shooter;
    @Shadow @Final private ShooterDataHolder data;
    @ModifyArg(method="tickAimingProgress",at=@At(value="INVOKE",target="Ljava/lang/Math;max(FF)F"),index=1)
    private float frosteye$raise(float original){
        return data.isAiming?Firearms.aimTime(shooter,original):original;
    }
}
