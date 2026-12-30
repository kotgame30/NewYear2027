package fw.season.inject;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import fw.season.Bounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Portal;

@Mixin(Entity.class)
abstract class PortalGuard {
    @Inject(method="setAsInsidePortal",at=@At("HEAD"),cancellable=true)
    private void season$inside(Portal portal,BlockPos pos,CallbackInfo event){
        Entity who=(Entity)(Object)this;
        if(Bounds.guardPortal(who.level(),portal))event.cancel();
    }
}
