package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import com.tacz.guns.entity.shooter.LivingEntityDrawGun;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.world.entity.LivingEntity;
@Mixin(value=LivingEntityDrawGun.class,remap=false)
abstract class GunSwap {
    @Shadow @Final private LivingEntity shooter;
    @Shadow @Final private ShooterDataHolder data;
    @Inject(method="draw",at=@At("TAIL"))
    private void frosteye$empty(CallbackInfo ci){Firearms.drawn(shooter,data);}
}
