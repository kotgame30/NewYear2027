package groundwork.mixin;

import groundwork.Integrated;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class WorldFreezeMixin {
    @Inject(method="tick(Ljava/util/function/BooleanSupplier;)V",at=@At("HEAD"),cancellable=true)
    private void pauseSurvival(BooleanSupplier budget,CallbackInfo callback) {
        if (Integrated.freezes((ServerLevel)(Object)this)) callback.cancel();
    }
}
