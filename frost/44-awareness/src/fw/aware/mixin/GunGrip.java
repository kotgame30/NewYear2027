package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import fw.aware.FirearmView;
import com.tacz.guns.client.renderer.item.AnimateGeoItemRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.*;
@Mixin(value=AnimateGeoItemRenderer.class,remap=false)
abstract class GunGrip {
    @Inject(method="renderFirstPerson",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",ordinal=0,shift=At.Shift.AFTER))
    private void frosteye$step(LocalPlayer player,ItemStack stack,ItemDisplayContext ctx,PoseStack pose,
            MultiBufferSource source,int light,float partial,CallbackInfo ci){
        FirearmView.pose(player,pose,partial);
    }
}
