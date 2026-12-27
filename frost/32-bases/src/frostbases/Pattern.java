package frostbases;

import net.minecraft.world.item.*;
import static frostbases.Part.*;

/** Fixed jigs in the soldering bench. Slot order is identical on the panel, in the
 * automatic feeder and on the server. No random outcomes or bulk crafting bypass. */
public enum Pattern {
    LOGIC(BOARD, 3,  960, SUBSTRATE, Items.REDSTONE, Items.GOLD_NUGGET),
    DRIVE(SERVO, 2, 1280, WINDING, Items.IRON_INGOT, Items.REDSTONE),
    TUNER(RADIO, 2, 1440, BOARD, WINDING, Items.AMETHYST_SHARD),
    RELAY(DRIVER, 2, 1600, BOARD, WINDING, "electron_tube"),
    POWER(PACK,  1, 1200, WINDING, Items.IRON_INGOT, Items.REDSTONE_BLOCK),
    SEAL(CASSETTE, 1, 2080, DRIVER, Items.TNT, Items.IRON_INGOT);

    public final Part product;
    public final int batch,work;
    private final Object[] parts;
    Pattern(Part product,int batch,int work,Object... parts){
        this.product=product;this.batch=batch;this.work=work;this.parts=parts;
    }
    public Item ingredient(int slot){
        if(parts[slot] instanceof String id)return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create",id));
        return parts[slot] instanceof Part part?part.item():(Item)parts[slot];
    }
    public boolean accepts(int slot,ItemStack stack){
        return slot>=0 && slot<3 && !stack.isEmpty() && stack.is(ingredient(slot)) &&
            ItemStack.isSameItemSameComponents(stack,ingredient(slot).getDefaultInstance());
    }
    public static boolean component(ItemStack s){
        if(s.isEmpty())return false;
        for(var jig:ALL)for(int i=0;i<3;i++)if(jig.accepts(i,s))return true;
        return false;
    }
    private static final Pattern[] ALL=values();
    public ItemStack result(){return new ItemStack(product.item(),batch);}
}
