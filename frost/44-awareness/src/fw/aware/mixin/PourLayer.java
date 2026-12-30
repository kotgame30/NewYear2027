package fw.aware.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ItemInHandLayer.class,remap=false)
abstract class PourLayer {
 @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
 private void frosteye$flask(LivingEntity x,net.minecraft.world.item.ItemStack stack,net.minecraft.world.item.ItemDisplayContext view,net.minecraft.world.entity.HumanoidArm arm,PoseStack pose,MultiBufferSource src,int light,CallbackInfo ci){
  if(fw.aware.Handwork.hand(x,arm,pose,src,light)||fw.aware.DefenseView.stash(x,arm)||fw.aware.FlaskHands.layer(x,stack,arm,pose,src)||fw.aware.BowHands.idle(x,stack,arm,pose,src,light))ci.cancel();
 }
 @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",at=@At("HEAD"),cancellable=true)
 private void frosteye$apply(PoseStack pose,MultiBufferSource source,int light,LivingEntity entity,float walk,float pace,float partial,float ticks,float yaw,float pitch,CallbackInfo ci){
  if(fw.aware.DefenseView.layer(pose,source,light,entity)||fw.aware.PourView.layer(pose,source,light,entity,partial)||fw.aware.BowHands.layer(pose,source,light,entity))ci.cancel();
 }
}
