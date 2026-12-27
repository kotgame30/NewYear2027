package frostbases;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;

/** Never consume annotated paper as raw stock. Prefer a single sheet so a
 * print can replace it in place, even in a full inventory. */
final class InventoryPaper {
    private InventoryPaper(){}
    static int find(Inventory bag){
        int candidate=-1;
        for(int i=0;i<37;i++){
            int slot=i==0?40:i-1;
            var sheet=bag.getItem(slot);
            if(!sheet.is(Items.PAPER) || !sheet.getComponentsPatch().isEmpty())continue;
            if(sheet.getCount()==1)return slot;
            if(candidate<0)candidate=slot;
        }
        return candidate;
    }
}
