package frostdeath;

import java.util.*;
import com.stereowalker.unionlib.world.entity.AccessorySlot;
import com.stereowalker.unionlib.world.entity.player.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Use the library's real indexes. Finger slots are 3 and 6, not enum ordinals 7 and 8. */
final class UnionPort implements Outfit.Port {
    private static final String KEY="UnionInventory";
    private final Map<Outfit.Place,AccessorySlot> slots=new LinkedHashMap<>();
    @Override public String type(){return "unionlib:accessories";}
    UnionPort(){
        Map<String,Integer> seen=new HashMap<>();
        for(var slot:AccessorySlot.values()){
            String group=slot.name().split("_")[0].toLowerCase(Locale.ROOT);
            slots.put(new Outfit.Place(type(),group,slot.name(),slot.getIndex(),seen.merge(group,1,Integer::sum)-1),slot);
        }
    }
    private static UnionInventory bag(ServerPlayer p){return ((CustomInventoryGetter)p).getUnionInventory();}
    @Override public List<Outfit.Place> slots(ServerPlayer p){
        if(!((Object)p instanceof CustomInventoryGetter)||bag(p)==null)return List.of();
        return slots.keySet().stream().filter(slot->slot.index()<bag(p).getContainerSize()).toList();
    }
    @Override public ItemStack worn(ServerPlayer p,Outfit.Place slot){
        return bag(p).getAccessory(slots.get(slot));
    }
    @Override public boolean accepts(ServerPlayer p,Outfit.Place slot,ItemStack s){
        return slots.containsKey(slot)&&slots.get(slot).getValidStack().test(s)&&bag(p).canPlaceItem(slot.index(),s);
    }
    @Override public void stage(ServerPlayer p,Outfit.Place slot,ItemStack s,CompoundTag snapshot){
        var target=new UnionInventory(p);
        target.load(snapshot.getList(KEY,Tag.TAG_COMPOUND),p.registryAccess());
        if(!target.getItem(slot.index()).isEmpty())throw new IllegalStateException("Accessory slot busy");
        target.setItem(slot.index(),s.copy());
        var saved=target.save(p.registryAccess());
        var check=new UnionInventory(p);check.load(saved,p.registryAccess());
        for(int i=0;i<target.getContainerSize();i++)if(!ItemStack.matches(check.getItem(i),target.getItem(i)))
            throw new IllegalStateException("Unstable accessory "+i);
        snapshot.put(KEY,saved);
    }
    @Override public void install(ServerPlayer p,Outfit.Place slot,ItemStack s){
        bag(p).setItem(slot.index(),s.copy());bag(p).setChanged();
    }
}
