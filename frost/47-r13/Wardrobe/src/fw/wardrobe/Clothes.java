package fw.wardrobe;

import com.momosoftworks.coldsweat.common.item.GoatArmorItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

public final class Clothes extends SimpleContainer {
    public static final int COUNT = 4;
    public static final int X = 77;
    public static final int SHIELD_X = 152;
    public static final String KEY = "frostwardrobe:clothes";
    private static final String[] IDS = {"helmet","chestplate","leggings","boots"};
    private static final EquipmentSlot[] PARTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public interface Owner { Clothes frostwardrobe$clothes(); }
    public interface Appearance {
        byte frostwardrobe$getMask();
        void frostwardrobe$setMask(byte mask);
    }

    private final Player player;
    private final int first;

    public Clothes(Player player, int first) {
        super(COUNT);
        this.player = player;
        this.first = first;
    }

    public static Clothes of(Player p) {
        return ((Owner)(Object)p.inventoryMenu).frostwardrobe$clothes();
    }

    public static int part(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 0;
            case CHEST -> 1;
            case LEGS -> 2;
            case FEET -> 3;
            default -> -1;
        };
    }

    public static int part(ItemStack stack) {
        return stack.getItem() instanceof GoatArmorItem clothing ? part(clothing.getEquipmentSlot()) : -1;
    }

    public static ItemStack example(int part) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cold_sweat","goat_fur_"+IDS[part])));
    }

    public int slotId(int part) { return first + part; }
    public boolean wornAsArmor(int part) { return part(player.getItemBySlot(PARTS[part]))==part; }
    public static int y(int i) { return 8 + 18*i; }
    public static int creativeX(int i) { return 137 + (i%2)*18; }
    public static int creativeY(int i) { return 11 + (i/2)*18; }

    @Override public int getMaxStackSize() { return 1; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == part(stack); }

    @Override public void setChanged() {
        super.setChanged();
        if (player.level().isClientSide) return;
        int mask = 0;
        for (int i=0;i<COUNT;i++) if (part(getItem(i)) == i) mask |= 1<<i;
        ((Appearance)player).frostwardrobe$setMask((byte)mask);
    }

    // Convert pre-update equipment without recreating the stack or touching real armor.
    public void migrate() {
        for (int i=0;i<COUNT;i++) {
            ItemStack worn = player.getItemBySlot(PARTS[i]);
            if (part(worn)!=i) continue;
            // A command or another mod can bypass Slot.mayPlace. Never replace
            // existing clothing or delete a second stack if no space is left.
            if(!getItem(i).isEmpty()) {
                int free=player.getInventory().getFreeSlot();
                if(free<0)continue;
                player.setItemSlot(PARTS[i],ItemStack.EMPTY);
                player.getInventory().setItem(free,worn);
                continue;
            }
            player.setItemSlot(PARTS[i],ItemStack.EMPTY);
            setItem(i,worn);
        }
    }

    public void dropOnDeath() {
        for (int i=0;i<COUNT;i++) {
            ItemStack stack = removeItemNoUpdate(i);
            if (!stack.isEmpty() && !EnchantmentHelper.has(stack,EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP))
                player.drop(stack,true,false);
        }
        setChanged();
    }

    public static boolean canRemove(Player p, ItemStack stack) {
        return stack.isEmpty() || p.isCreative() || !EnchantmentHelper.has(stack,EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    public static class GarmentSlot extends Slot {
        public final int part;
        public GarmentSlot(Clothes owner, int i) {
            super(owner,i,X,y(i));
            part = i;
        }
        @Override public boolean mayPlace(ItemStack stack) { return Clothes.part(stack)==part; }
        @Override public boolean mayPickup(Player p) { return canRemove(p,getItem()) && super.mayPickup(p); }
        @Override public int getMaxStackSize() { return 1; }
    }
}
