package fw.aware.mixin;
import fw.aware.VeilView;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=PlayerRenderer.class,remap=false)
abstract class VeilHand {
 @Unique private int frosteye$alpha(){
  var p=net.minecraft.client.Minecraft.getInstance().player;
  return p==null?-1:VeilView.tint(p);
 }
 @Redirect(method="renderHand",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/RenderType;entitySolid(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
 private RenderType handTexture(ResourceLocation tex){return frosteye$alpha()==-1?RenderType.entitySolid(tex):RenderType.entityTranslucent(tex);}
 @Redirect(method="renderHand",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
 private void handColor(ModelPart part,PoseStack pose,VertexConsumer sink,int light,int overlay){part.render(pose,sink,light,overlay,frosteye$alpha());}
}
