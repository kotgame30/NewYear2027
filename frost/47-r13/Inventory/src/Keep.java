package fw.inventory;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;

public final class Keep {
    private Keep() {}
    private static final Set<String> SPECIAL = Set.of(
        "frostwar:northern_atlas", "luckygroundwork:field_atlas", "antiqueatlas:antique_atlas",
        "antiqueatlas:empty_antique_atlas", "frost_private_atlas:field_sheet",
        "frosteye:short_sword", "frosteye:dagger", "frosteye:throwing_knife", "frosteye:northern_claymore",
        "tacz:modern_kinetic_gun", "tacz:ammo", "tacz:ammo_box", "tacz:m67",
        "tacz:ammo_storage", "tacz:ammo_storage_gold", "tacz:ammo_storage_diamond",
        "minecraft:ender_pearl", "minecraft:experience_bottle", "minecraft:firework_rocket",
        "minecraft:snowball", "minecraft:egg", "minecraft:totem_of_undying", "minecraft:shield",
        "minecraft:wind_charge", "minecraft:milk_bucket", "minecraft:honey_bottle"
    );

    public static boolean important(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof SwordItem || item instanceof AxeItem || item instanceof ProjectileWeaponItem ||
            item instanceof TridentItem || item instanceof MaceItem || item instanceof PotionItem ||
            stack.has(DataComponents.FOOD) || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) ||
            stack.is(ItemTags.ARROWS) || stack.is(ItemTags.WEAPON_ENCHANTABLE)) return true;
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        return SPECIAL.contains(id) || id.startsWith("frosteye:elixir_");
    }

    public static boolean pinned(Slot slot) {
        var me = Minecraft.getInstance().player;
        return me != null && slot.container == me.getInventory()
            && (slot.getContainerSlot() < 9 || important(slot.getItem()));
    }
}
