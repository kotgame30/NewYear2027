package fw.market;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Identical display sample and payout, including TaCZ 1.2's typed ammunition. */
public final class CatalogIcon {
    private CatalogIcon() {}

    public static ItemStack stack(String icon) {
        if ("frostmarket:coin".equals(icon)) return Cash.coin(1);
        int split = icon.indexOf('#');
        var id = ResourceLocation.tryParse(split < 0 ? icon : icon.substring(0,split));
        if (id == null) return ItemStack.EMPTY;
        var item = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
        if (item == Items.AIR) return ItemStack.EMPTY;
        if (!id.toString().equals("tacz:ammo")) return split < 0 ? new ItemStack(item) : ItemStack.EMPTY;
        String ammo = icon.substring(split+1);
        // Same component as 41-skill-trial/arsenal.py. No arbitrary NBT or additional gun packs.
        if (!ammo.equals("tacz:9mm") && !ammo.equals("tacz:762x39") && !ammo.equals("tacz:12g"))
            return ItemStack.EMPTY;
        ItemStack sample = new ItemStack(item);
        CustomData.update(DataComponents.CUSTOM_DATA, sample, tag -> tag.putString("AmmoId",ammo));
        item.verifyComponentsAfterLoad(sample); // TaCZ sets the per-calibre stack limit on load.
        return sample;
    }
}
