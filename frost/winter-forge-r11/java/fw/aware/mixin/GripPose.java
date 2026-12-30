package fw.aware.mixin;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PlayerModel.class,priority=800,remap=false)
abstract class GripPose {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void winter$brace(LivingEntity entity,float step,float stride,float time,float yaw,float pitch,CallbackInfo ci){
        if(entity instanceof AbstractClientPlayer p)
            fw.aware.Carriage.adjust(p,(PlayerModel<?>)(Object)this,time,yaw,pitch);
    }
}
