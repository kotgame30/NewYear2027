package fw.aware.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fw.aware.BowHands;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ArrowRenderer.class,remap=false)
abstract class ArrowInFlight {
    @Inject(method="render(Lnet/minecraft/world/entity/projectile/AbstractArrow;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true)
    private void frosteye$showArrow(AbstractArrow a,float angle,float dt,PoseStack pose,MultiBufferSource src,int light,CallbackInfo ci){
        if(BowHands.missile(a,dt,pose,src,light))ci.cancel();
    }
}
