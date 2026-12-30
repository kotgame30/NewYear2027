package fw.season.inject;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import fw.season.Bounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.portal.DimensionTransition;
import java.util.Set;

@Mixin(ServerPlayer.class)
abstract class PlayerGuard {
    @Inject(method="teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
        at=@At("HEAD"),cancellable=true)
    private void season$jump(ServerLevel level,double x,double y,double z,Set<RelativeMovement> relative,
        float yaw,float pitch,CallbackInfoReturnable<Boolean> event){
        if(Bounds.deny(level,x,y,z,.6))event.setReturnValue(false);
    }
    @Inject(method="teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V",at=@At("HEAD"),cancellable=true)
    private void season$move(ServerLevel level,double x,double y,double z,float yaw,float pitch,CallbackInfo event){
        if(Bounds.deny(level,x,y,z,.6))event.cancel();
    }
    @Inject(method="changeDimension",at=@At("HEAD"),cancellable=true)
    private void season$change(DimensionTransition d,CallbackInfoReturnable<Entity> event){
        if(Bounds.deny(d.newLevel(),d.pos().x,d.pos().y,d.pos().z,.6))event.setReturnValue(null);
    }
}
