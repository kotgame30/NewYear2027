package frostbases;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** A dry charge contains no fluid. A full delivery requires a batch of
 * charges. Only a brewed dose may receive a professional bonus. */
final class Portion extends Item {
    private final String key;
    Portion(String key){super(new Properties().stacksTo(16));this.key=key;}
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> out,TooltipFlag flags){
        BenchNotes.detail(out,key,null);
    }
}
