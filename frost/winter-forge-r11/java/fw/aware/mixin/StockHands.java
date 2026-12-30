package fw.aware.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.model.functional.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TaCZ calls these nodes after sampling the current animation at the weapon sockets. */
@Mixin(value={LeftHandRender.class,RightHandRender.class},remap=false)
abstract class StockHands {
    @Shadow(remap=false) @Final private BedrockAnimatedModel bedrockGunModel;
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/item/ItemDisplayContext;IILnet/minecraft/client/renderer/MultiBufferSource;)V",at=@At("HEAD"),cancellable=true)
    private void winter$wrist(PoseStack pose,VertexConsumer ignored,ItemDisplayContext display,int light,int overlay,
                               MultiBufferSource source,CallbackInfo ci){
        if(display.firstPerson()&&fw.aware.RifleHands.attach(bedrockGunModel,pose,source,
            (Object)this instanceof RightHandRender?1:-1))ci.cancel();
    }
}
