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
abstract class ForgeLayer {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void frosteye$smithed(ItemStack s,ItemDisplayContext view,boolean left,PoseStack pose,MultiBufferSource source,
            int light,int overlay,BakedModel model,CallbackInfo ci){
        if(fw.aware.IronDance.render(s,view,left,pose,source,light,overlay))ci.cancel();
    }
}
