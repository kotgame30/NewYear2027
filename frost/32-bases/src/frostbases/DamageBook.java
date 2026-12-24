package frostbases;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Shared allowance for irreversible specialist work, separate from the existing safe loot window. */
final class DamageBook extends SavedData {
    private record Budget(long until,int remaining) {}
    private final Map<UUID,Budget> byBase=new HashMap<>();
    private static final Factory<DamageBook> FACTORY=new Factory<>(DamageBook::new,DamageBook::load);

    static DamageBook of(ServerLevel w) { return w.getDataStorage().computeIfAbsent(FACTORY,"frostbases_damage"); }
    int left(UUID id,long now) {
        Budget b=byBase.get(id);
        return b==null || b.until<=now?Rules.SECTIONS.get():b.remaining;
    }
    void spent(UUID id,long now) {
        Budget b=byBase.get(id);
        long until=b==null || b.until<=now?now+1200L*Rules.IMPACT_TIME.get():b.until;
        byBase.put(id,new Budget(until,Math.max(0,left(id,now)-1)));
        if (byBase.size()>32) byBase.values().removeIf(entry->entry.until<=now);
        setDirty();
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider lookup) {
        var entries=new ListTag();
        byBase.forEach((base,budget)->{
            var b=new CompoundTag();
            b.putUUID("base",base);
            b.putLong("until",budget.until);
            b.putInt("remaining",budget.remaining);
            entries.add(b);
        });
        t.put("windows",entries);
        return t;
    }
    static DamageBook load(CompoundTag t,HolderLookup.Provider lookup) {
        DamageBook result=new DamageBook();
        for (Tag item : t.getList("windows",Tag.TAG_COMPOUND)) {
            CompoundTag b=(CompoundTag)item;
            result.byBase.put(b.getUUID("base"),new Budget(b.getLong("until"),Math.clamp(b.getInt("remaining"),0,128)));
        }
        return result;
    }
}
