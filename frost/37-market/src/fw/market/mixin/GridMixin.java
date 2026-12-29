package fw.market.mixin;
import fw.market.Cash;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Simple shapeless ingredients may be counted by item id without calling Ingredient.test.
@Mixin(value={ShapelessRecipe.class,ShapedRecipe.class},remap=false)
abstract class GridMixin {
    @Inject(method="matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
        at=@At("HEAD"),cancellable=true)
    private void market$protect(CraftingInput input,Level level,CallbackInfoReturnable<Boolean> cir){
        for(int i=0;i<input.size();i++)if(Cash.marked(input.getItem(i))){cir.setReturnValue(false);return;}
    }
}
