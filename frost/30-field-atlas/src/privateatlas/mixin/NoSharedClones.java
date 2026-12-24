package privateatlas.mixin;

import hunternif.mc.impl.atlas.item.RecipeAtlasCloning;
import hunternif.mc.impl.atlas.item.RecipeAtlasCombining;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stock crafting either aliases a book or consumes both originals. Only this pair of recipes is blocked. */
@Mixin(value={RecipeAtlasCloning.class,RecipeAtlasCombining.class},remap=false)
abstract class NoSharedClones {
    @Inject(method="matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
        at=@At("HEAD"),cancellable=true)
    private void frost$preserve(CraftingInput input,Level level,CallbackInfoReturnable<Boolean> ci){ci.setReturnValue(false);}
}
