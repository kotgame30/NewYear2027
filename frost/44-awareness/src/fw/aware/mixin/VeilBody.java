package fw.aware.mixin;
import fw.aware.VeilView;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=LivingEntityRenderer.class,remap=false)
abstract class VeilBody {
 @Unique private int frosteye$tint=-1;
 @Inject(method="getRenderType",at=@At("RETURN"),cancellable=true)
 private void veil(LivingEntity p,boolean visible,boolean translucent,boolean glow,CallbackInfoReturnable<RenderType> ci){
  frosteye$tint=VeilView.tint(p);
  if(frosteye$tint!=-1&&visible&&p instanceof net.minecraft.client.player.AbstractClientPlayer player)
   ci.setReturnValue(RenderType.entityTranslucent(player.getSkin().texture()));
 }
 @ModifyArg(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"),index=4)
 private int veilColor(int color){return frosteye$tint==-1?color:frosteye$tint;}
}
