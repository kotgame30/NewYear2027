package privateatlas.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import privateatlas.FolioService;

/** Observes the position after Minecraft accepts motion and applies collisions. */
@Mixin(value=ServerPlayer.class,remap=false)
abstract class Walked {
    @Inject(method="checkMovementStatistics(DDD)V",at=@At("TAIL"))
    private void frost$step(double x,double y,double z,CallbackInfo ci){
        FolioService.walked((ServerPlayer)(Object)this);
    }
}
