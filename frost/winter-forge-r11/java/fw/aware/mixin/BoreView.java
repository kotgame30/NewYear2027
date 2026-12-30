package fw.aware.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.event.FirstPersonRenderGunEvent;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=FirstPersonRenderGunEvent.class,remap=false)
abstract class BoreView {
    @Inject(method="applyFirstPersonGunTransform",at=@At("RETURN"))
    private static void winter$framing(LocalPlayer p,ItemStack stack,PoseStack pose,BedrockGunModel gun,float dt,CallbackInfo ci){
        fw.aware.HandView.gun(pose,p,gun,dt);
    }
}
