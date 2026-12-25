package frostbases.client;

import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;

/** A local recipe book may supply a page for an empty socket. */
public final class WorkshopHelp {
    private WorkshopHelp(){}
    private static volatile Consumer<ItemStack> viewer;
    public static void bind(Consumer<ItemStack> open){viewer=open;}
    public static boolean available(){return viewer!=null;}
    public static boolean open(ItemStack result){
        var page=viewer;
        if(page==null || result.isEmpty())return false;
        page.accept(result.copy());return true;
    }
}
