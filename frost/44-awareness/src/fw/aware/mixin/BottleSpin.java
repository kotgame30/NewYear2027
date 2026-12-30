package fw.aware.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Snowball;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ThrownItemRenderer.class,remap=false)
abstract class BottleSpin {
 @Inject(method="render",at=@At("HEAD"),cancellable=true)
 private void frosteye$spin(Entity e,float yaw,float partial,PoseStack pose,MultiBufferSource source,int light,CallbackInfo ci){
  if(e instanceof Snowball b&&fw.aware.Phial.thrown(b,pose,source,partial))ci.cancel();
 }
}
