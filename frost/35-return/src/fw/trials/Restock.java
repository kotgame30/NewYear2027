package fw.trials;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import static net.minecraft.world.item.Items.*;

/** Only for the authored loot anchors. Preserve player deposits, unopened loot
 * tables and leftovers. Each repeat kit uses a bounded set of fixed slots. */
public final class Restock {
    private Restock(){}
    private static void place(Container box,int slot,Item type,int count){
        if(box.getItem(slot).isEmpty())box.setItem(slot,new ItemStack(type,count));
    }
    public static void fill(Container box,BlockPos pos,Dungeon d,int round,int tier){
        if(round<=1||tier<1)return;
        if(box instanceof RandomizableContainerBlockEntity base&&base.getLootTable()!=null)return;
        int choice=Math.floorMod(Long.hashCode(pos.asLong())+round,3);
        int size=Math.min(tier,3);
        switch(choice){
            case 0 -> {place(box,10,COOKED_CHICKEN,2+size);place(box,16,ARROW,3+size*2);}
            case 1 -> {place(box,10,BAKED_POTATO,3+size);place(box,16,TORCH,4+size);}
            case 2 -> {place(box,10,COOKED_SALMON,1+size);place(box,16,IRON_NUGGET,2+size);}
        }
        if(size>=2)place(box,13,switch(d){
            case THEATRE -> choice==1?FEATHER:STRING;
            case LYNX -> choice==1?LEATHER:SPECTRAL_ARROW;
            case GLASS -> choice==1?REDSTONE:AMETHYST_SHARD;
        },2+choice);
        if(size==3)place(box,14,choice==1?GOLDEN_CARROT:EXPERIENCE_BOTTLE,2);
        box.setChanged();
    }
    /** Two puzzle rewards physically retract into ice. Preserve their entire
     * live inventory off-block until the same puzzle is solved again. */
    public static void stow(ServerLevel w,BlockPos pos,Container box){
        var db=RunLedger.of(w);
        if(box.isEmpty())return;
        if(box.getContainerSize()!=27||db.sealed.containsKey(pos.asLong()))
            throw new IllegalStateException("Unexpected cache state "+pos);
        var items=NonNullList.withSize(27,ItemStack.EMPTY);
        for(int i=0;i<27;i++)items.set(i,box.getItem(i).copy());
        db.sealed.put(pos.asLong(),items);
        box.clearContent();box.setChanged();db.setDirty();
    }
    public static boolean reveal(ServerLevel w,BlockPos at,Container box,Dungeon site){
        var db=RunLedger.of(w);
        int round=db.entries.get(site).round.number;
        if(round<=1)return false;
        var held=db.sealed.remove(at.asLong());
        if(held!=null){
            for(int i=0;i<held.size();i++)box.setItem(i,held.get(i));
            db.setDirty();
        }
        fill(box,at,site,round,3);
        return true;
    }
}
