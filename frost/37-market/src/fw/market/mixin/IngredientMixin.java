package fw.market.mixin;
import fw.market.Cash;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Ingredient.class,remap=false)
abstract class IngredientMixin {
    @Inject(method="test(Lnet/minecraft/world/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true)
    private void market$protect(ItemStack item,CallbackInfoReturnable<Boolean> cir){
        if(item!=null&&Cash.isCoin(item))cir.setReturnValue(false);
    }
}
