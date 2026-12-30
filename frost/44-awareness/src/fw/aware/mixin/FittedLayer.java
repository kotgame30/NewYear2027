package fw.aware.mixin;
import fw.aware.Gear11;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.function.Consumer;
@Mixin(value=ItemStack.class,remap=false)
abstract class FittedLayer {
    @Redirect(method="hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I"))
    private int frosteye$layer(ServerLevel w,ItemStack s,int loss,int raw,ServerLevel world,LivingEntity entity,Consumer<Item> onBreak){
        return Gear11.durability(entity,s,EnchantmentHelper.processDurabilityChange(w,s,loss));
    }
}
