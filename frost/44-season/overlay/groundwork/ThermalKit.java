package groundwork;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;

/** Read the worn kit separately from active immunity. Neither is written back to the player. */
public final class ThermalKit {
    private static final ResourceLocation SNOW_BOOTS =
        ResourceLocation.fromNamespaceAndPath("windswept","snow_boots");

    private ThermalKit() {}

    public static boolean boots(ServerPlayer player) {
        var feet=player.getItemBySlot(EquipmentSlot.FEET);
        return !feet.isEmpty() && (feet.is(ItemTags.FREEZE_IMMUNE_WEARABLES)
            || SNOW_BOOTS.equals(BuiltInRegistries.ITEM.getKey(feet.getItem())));
    }

    /** Windswept 4.0.4 overrides canFreeze and uses a timed effect even with leather equipped. */
    public static boolean insulated(ServerPlayer player) {
        return !player.canFreeze() || boots(player)
            || player.getItemBySlot(EquipmentSlot.LEGS).is(ItemTags.FREEZE_IMMUNE_WEARABLES)
            || player.getItemBySlot(EquipmentSlot.CHEST).is(ItemTags.FREEZE_IMMUNE_WEARABLES)
            || player.getItemBySlot(EquipmentSlot.HEAD).is(ItemTags.FREEZE_IMMUNE_WEARABLES);
    }
}
