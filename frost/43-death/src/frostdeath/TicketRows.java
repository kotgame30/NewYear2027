package frostdeath;

import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** External row handles are opaque and stable across compacting Corpse's additional slot list.
 * Their meaning is still checked against the exact lot revision before any use. */
final class TicketRows {
    private TicketRows(){}
    static int id(Lot l,int slot){
        String key=Integer.toString(slot);
        var map=l.policy.getCompound("handles");
        return map.contains(key)?map.getInt(key):slot;
    }
    static int slot(Lot l,int handle){
        var map=l.policy.getCompound("handles");
        if(map.isEmpty())return handle;
        for(var key:map.getAllKeys())if(map.getInt(key)==handle)return Integer.parseInt(key);
        return -1;
    }
    static void move(Lot l,Map<Integer,Integer> mapped){
        var updated=new CompoundTag();
        mapped.forEach((k,dest)->updated.putInt(String.valueOf(dest),id(l,k)));
        l.policy.put("handles",updated);
    }
    static void compact(Lot l,Map<Integer,Integer> translated){
        var updated=new CompoundTag();
        var used=new HashSet<Integer>();
        int last=l.policy.getInt("next_handle");
        boolean started=l.policy.contains("handles");
        var old=l.policy.getCompound("handles");
        for(var move:translated.entrySet()){
            int before=move.getKey(),after=move.getValue();
            int key=started&&!old.contains(String.valueOf(before))?++last:id(l,before);
            if(!used.add(key))throw new IllegalStateException("Duplicate row handle");
            last=Math.max(last,key);
            updated.putInt(Integer.toString(after),key);
        }
        l.policy.put("handles",updated);l.policy.putInt("next_handle",last);
    }
}
