package frostdeath;

import java.util.*;
import net.minecraft.world.item.ItemStack;

/** Price addresses, never an inventory. Keys below MARK are Corpse slots from every older save.
 * The remainder encode (physical slot, compartment, position). No links to a bag outside this Lot. */
final class Pockets {
    private static final int MARK=1<<28, TOOLS=256, STEP=512;
    private Pockets(){}
    static boolean backpack(ItemStack s){
        return !s.isEmpty()&&Outfit.travel()&&TravelBags.isBag(s);
    }
    static boolean inside(int key){return key>=MARK;}
    static int root(int key){return inside(key)?(key-MARK)/STEP:key;}
    static boolean tool(int key){return inside(key)&&(key&TOOLS)!=0;}
    static int position(int key){return key&255;}
    static int key(int root,boolean tool,int slot){
        if(root<0||root>=MARK/STEP||slot<0||slot>=256)throw new IllegalArgumentException("Invalid pocket");
        return MARK+root*STEP+(tool?TOOLS:0)+slot;
    }
    static int rebase(int index,int dest){
        return inside(index)?key(dest,tool(index),position(index)):dest;
    }
    static ItemStack stock(Lot lot,int key){
        ItemStack root=lot.item(root(key));
        if(!inside(key))return root;
        if(!backpack(root))return ItemStack.EMPTY;
        var list=TravelBags.contents(root,tool(key));
        return position(key)<list.size()?list.get(position(key)):ItemStack.EMPTY;
    }
    static ItemStack payout(Lot lot,int key){
        var s=stock(lot,key);
        if(!backpack(s))return s;
        if(inside(key))throw new IllegalStateException("Nested pack");
        return TravelBags.shell(s);
    }
    static ItemStack foreign(Lot lot,int key){
        ItemStack v=payout(lot,key).copy();
        // The physical folio has a canonical, server-checked cover. Removing it breaks both
        // subsequent M05 recognition and the owner's ability to seal the delivered book.
        if(!SpecialStock.atlas(v)&&!ItemStack.isSameItemSameComponents(v,Assay.coinShape()))
            v.remove(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return v;
    }
    // Called after the whole basket fits, on the detached copy, before a single durable commit.
    static Map<Integer,Integer> settle(Lot next,Map<Integer,Integer> basket){
        Map<Integer,Integer> moved=new HashMap<>();
        var roots=new LinkedHashSet<Integer>();
        for(int index:basket.keySet())roots.add(root(index));
        for(int i:roots){
            var s=next.item(i);
            if(!backpack(s)){
                next.remove(i,basket.get(i));
                continue;
            }
            boolean shell=basket.containsKey(i);
            for(boolean tools:new boolean[]{false,true}){
                var old=TravelBags.contents(s,tools);
                var remain=new ArrayList<ItemStack>(old.size());
                boolean changed=false;
                for(int slot=0;slot<old.size();slot++){
                    var before=old.get(slot);
                    int n=basket.getOrDefault(key(i,tools,slot),0);
                    if(n<0||n>before.getCount())throw new IllegalArgumentException("Invalid pocket quantity");
                    var left=before.copyWithCount(before.getCount()-n);
                    if(shell&&!left.isEmpty()){
                        // Includes unquoted and private items. They are never flattened into the enemy's offer.
                        int dest=next.size();
                        moved.put(key(i,tools,slot),dest);
                        if(dest>=41+255)throw new IllegalStateException("Pocket limit");
                        next.death.getAdditionalItems().add(left);
                        Outfit.mark(next,dest,new Outfit.Place(Outfit.FREE,tools?"tools":"cargo","pocket",i,slot));
                    }
                    remain.add(left);changed|=n>0;
                }
                if(!shell&&changed)TravelBags.replace(s,tools,remain);
            }
            if(shell)next.remove(i,1);
        }
        return moved;
    }
}
