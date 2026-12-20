package fw.entracte;

import java.util.HashMap;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** Server-thread only. One prize per winner; folding never mints a case.
 * A disconnected guest or a newly full inventory leaves an undelivered stack here. */
final class CaseLedger extends SavedData {
    private final HashSet<UUID> issued = new HashSet<>();
    private final HashMap<UUID, ItemStack> pending = new HashMap<>();

    // No chunk scans or force loads. The same owner can only pitch one case across dimensions.
    private record Camp(String dimension, BlockPos center) {
        static Camp at(ServerLevel level,BlockPos pos){
            return new Camp(level.dimension().location().toString(),pos.immutable());
        }
    }
    private final HashMap<UUID,Camp> camps=new HashMap<>();

    static CaseLedger of(ServerLevel level) {
        var scene=level.getServer().overworld();
        return scene.getDataStorage().computeIfAbsent(
            new Factory<>(CaseLedger::new, CaseLedger::read), "entracte_cases");
    }

    private static CaseLedger read(CompoundTag tag, HolderLookup.Provider access) {
        var ledger = new CaseLedger();
        ListTag records = tag.getList("Guests", Tag.TAG_COMPOUND);
        for (int i=0; i<records.size(); i++) {
            var r = records.getCompound(i);
            UUID id = r.getUUID("Id");
            ledger.issued.add(id);
            if (r.contains("Center", Tag.TAG_LONG) && r.contains("Dimension",Tag.TAG_STRING))
                ledger.camps.put(id,new Camp(r.getString("Dimension"),BlockPos.of(r.getLong("Center"))));
            if (r.contains("Case")) {
                var stack = ItemStack.parse(access,r.get("Case")).orElseThrow();
                if (!stack.is(Tent.item()) || stack.getCount()!=1) throw new IllegalStateException("Invalid case record");
                ledger.pending.put(id,stack);
            }
        }
        return ledger;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider access) {
        ListTag entries = new ListTag();
        for (UUID id: issued) {
            var r = new CompoundTag();
            r.putUUID("Id",id);
            if (pending.containsKey(id)) r.put("Case",pending.get(id).save(access));
            Camp camp=camps.get(id);
            if(camp!=null){
                r.putLong("Center",camp.center.asLong());
                r.putString("Dimension",camp.dimension);
            }
            entries.add(r);
        }
        tag.put("Guests",entries);
        return tag;
    }

    boolean pitched(UUID id){return camps.containsKey(id);}
    void remember(ServerLevel level,UUID id,BlockPos pos){
        if(earned(id) && camps.putIfAbsent(id,Camp.at(level,pos))==null)setDirty();
    }
    void release(ServerLevel level,UUID id,BlockPos pos){
        if(camps.remove(id,Camp.at(level,pos)))setDirty();
    }
    String location(UUID id){
        Camp camp=camps.get(id);
        if(camp==null)return "";
        String where=switch(camp.dimension){
            case "minecraft:the_nether" -> "Незер";
            case "minecraft:the_end" -> "Энд";
            default -> "Верхний мир";
        };
        return where+" · "+camp.center.toShortString();
    }

    boolean earned(UUID id) { return issued.contains(id); }

    boolean reward(ServerPlayer player) {
        UUID id=player.getUUID();
        boolean fresh=issued.add(id);
        if (fresh) {
            pending.put(id,new ItemStack(Tent.item()));
            setDirty();
        }
        remind(player);
        return fresh;
    }

    boolean giveBack(ServerLevel scene, UUID id, int slot, ItemStack stack) {
        if (!earned(id)) throw new IllegalStateException("Missing tent owner record");
        if (pending.putIfAbsent(id,stack) != null) throw new IllegalStateException("Unclaimed case already stored");
        setDirty();
        var player=scene.getServer().getPlayerList().getPlayer(id);
        return player!=null && collect(player,slot);
    }

    boolean waiting(UUID id) { return pending.containsKey(id); }

    void remind(ServerPlayer p) {
        if (waiting(p.getUUID())) collect(p,-1);
    }

    private boolean collect(ServerPlayer p, int preferred) {
        var stack=pending.get(p.getUUID());
        if (stack==null || !p.isAlive() || p.isRemoved()) return false;
        var bag=p.getInventory();
        int slot=preferred>=0 && preferred<9 && bag.getItem(preferred).isEmpty()
            ? preferred : bag.getFreeSlot();
        if (slot<0) {
            p.displayClientMessage(Component.literal("Чехол ждёт тебя. Освободи слот и введи /tent."),true);
            return false;
        }
        pending.remove(p.getUUID());
        setDirty();
        bag.setItem(slot,stack);
        bag.setChanged();
        p.containerMenu.broadcastChanges();
        return true;
    }
}
