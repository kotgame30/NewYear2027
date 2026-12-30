package fw.aware.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sample the wrists before the item-specific offsets get applied. */
@Mixin(value=ItemInHandLayer.class,remap=false)
abstract class GripLayer {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void winter$frame(LivingEntity who,ItemStack item,ItemDisplayContext view,HumanoidArm arm,PoseStack pose,
                              MultiBufferSource source,int light,CallbackInfo ci){
        if(who instanceof AbstractClientPlayer p&&fw.aware.WinterHands.hideSpare(p,arm!=p.getMainArm())){
            fw.aware.Carriage.end(item);ci.cancel();return;
        }
        if(who instanceof AbstractClientPlayer p && ((ItemInHandLayer<?,?>)(Object)this).getParentModel() instanceof PlayerModel<?> model)
            fw.aware.Carriage.begin(p,item,arm,pose,model);
    }
    @Inject(method="renderArmWithItem",at=@At("RETURN"))
    private void winter$end(LivingEntity who,ItemStack item,ItemDisplayContext view,HumanoidArm arm,PoseStack pose,
                            MultiBufferSource source,int light,CallbackInfo ci){
        fw.aware.Carriage.end(item);
    }
}
