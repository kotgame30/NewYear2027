package fw.aware.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ItemRenderer.class,remap=false)
abstract class BladeLayer {
 @Inject(method="render",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V",ordinal=0))
 private void frosteye$edge(ItemStack s,ItemDisplayContext view,boolean left,PoseStack pose,MultiBufferSource source,int light,int overlay,BakedModel model,CallbackInfo ci){
  fw.aware.BladeFilm.after(s,view,pose,source);
 }
}
