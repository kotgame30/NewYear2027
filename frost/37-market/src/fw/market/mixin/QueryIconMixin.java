package fw.market.mixin;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * TaCZ 1.2.0-hotfix2 draws its JEI tabs with examples from a particular
 * creative group. A reduced pack may contain no rifle, so JEI rejects the
 * empty icon and aborts registration of the remaining query categories.
 * Substitute a neutral range target only at that client-side drawing site.
 * Never activate a missing gun, edit a creative group or change a recipe.
 */
@Pseudo
@Mixin(targets={
    "com.tacz.guns.compat.jei.category.GunAttachmentQueryCategory",
    "com.tacz.guns.compat.jei.category.GunAmmoQueryCategory",
    "com.tacz.guns.compat.jei.category.AttachmentQueryCategory",
    "com.tacz.guns.compat.jei.category.AmmoQueryCategory"
},remap=false,priority=800)
abstract class QueryIconMixin {
    @Redirect(method="<init>",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/item/CreativeModeTab;getIconItem()Lnet/minecraft/world/item/ItemStack;"),
        require=0,remap=false)
    private ItemStack frostmarket$nonemptyTabIcon(CreativeModeTab tab){
        var icon=tab.getIconItem();
        return icon.isEmpty()?new ItemStack(Items.TARGET):icon;
    }
}
