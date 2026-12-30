package fw.aware.mixin;
import fw.aware.ThrowView;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=ItemInHandLayer.class,remap=false)
abstract class ThrowLayer {
 @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
 private ItemStack frosteye$knife(LivingEntity x){return ThrowView.held(x,x.getMainHandItem());}
}
