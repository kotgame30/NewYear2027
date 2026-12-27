package fw.trials;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** All permanent campaign data has one owner: the overworld. No names or
 * individual milestones are put on the public scoreboard or sent to peers. */
final class RunLedger extends SavedData {
    static final String FILE="frost_expeditions";
    static final class History {
        final Round round=new Round();
        UUID champion;
        boolean historic,extra;
        final Map<UUID,Page> pages=new LinkedHashMap<>();
        Page member(UUID id){return pages.computeIfAbsent(id,k->new Page());}
    }
    static final class Page {
        int clears;
        boolean learned;
        UUID edition;
        // Kept only until the recipient studies this copy. Swapping owners
        // does not mint a replacement for the person who first found it.
        boolean spent;
        boolean pendingPoint;
    }
    record Mail(long serial,ItemStack stack){}
    final EnumMap<Dungeon,History> entries=new EnumMap<>(Dungeon.class);
    final Map<UUID,Deque<Mail>> mail=new LinkedHashMap<>();
    final Map<Long,net.minecraft.core.NonNullList<ItemStack>> sealed=new HashMap<>();
    private long serial;
    RunLedger(){
        for(Dungeon site:Dungeon.values())entries.put(site,new History());
    }
    static RunLedger of(ServerLevel w){
        return w.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(RunLedger::new,RunLedger::read),FILE);
    }
    void queue(UUID id,ItemStack stack){
        if(stack.isEmpty()||stack.getCount()>stack.getMaxStackSize())throw new IllegalArgumentException("Invalid reward");
        mail.computeIfAbsent(id,k->new ArrayDeque<>()).addLast(new Mail(++serial,stack.copy()));
        setDirty();
    }
    int waiting(UUID id){
        var q=mail.get(id);
        return q==null?0:q.size();
    }
    static RunLedger read(CompoundTag n,HolderLookup.Provider access){
        RunLedger db=new RunLedger();
        if(n.getInt("version")!=1)throw new IllegalStateException("Unsupported expedition data");
        db.serial=n.getLong("serial");
        db.entries.forEach((site,h)->{
            CompoundTag s=n.getCompound(site.key);
            h.round.number=Math.max(1,s.getInt("round"));
            h.round.readyAt=s.getLong("at");
            h.historic=s.getBoolean("historic");h.extra=s.getBoolean("extra");
            if(s.hasUUID("first"))h.champion=s.getUUID("first");
            for(Tag t:s.getList("members",Tag.TAG_COMPOUND)){
                CompoundTag m=(CompoundTag)t;
                Page p=h.member(m.getUUID("id"));
                p.clears=m.getInt("clears");
                p.pendingPoint=m.getBoolean("pendingPoint");
                p.learned=m.getBoolean("learned");
                if(m.hasUUID("edition"))p.edition=m.getUUID("edition");
                p.spent=m.getBoolean("spent");
            }
        });
        for(Tag t:n.getList("mail",Tag.TAG_COMPOUND)){
            CompoundTag r=(CompoundTag)t;
            ItemStack item=ItemStack.parse(access,r.get("item")).orElseThrow();
            db.mail.computeIfAbsent(r.getUUID("owner"),k->new ArrayDeque<>()).addLast(new Mail(r.getLong("n"),item));
        }
        for(Tag t:n.getList("sealed",Tag.TAG_COMPOUND)){
            CompoundTag s=(CompoundTag)t;
            var contents=net.minecraft.core.NonNullList.withSize(27,ItemStack.EMPTY);
            net.minecraft.world.ContainerHelper.loadAllItems(s,contents,access);
            db.sealed.put(s.getLong("pos"),contents);
        }
        return db;
    }
    @Override public CompoundTag save(CompoundTag n,HolderLookup.Provider access){
        n.putInt("version",1);n.putLong("serial",serial);
        entries.forEach((site,h)->{
            CompoundTag s=new CompoundTag();
            s.putInt("round",h.round.number);s.putLong("at",h.round.readyAt);
            s.putBoolean("historic",h.historic);s.putBoolean("extra",h.extra);
            if(h.champion!=null)s.putUUID("first",h.champion);
            ListTag list=new ListTag();
            h.pages.forEach((id,p)->{
                CompoundTag m=new CompoundTag();
                m.putUUID("id",id);m.putInt("clears",p.clears);
                m.putBoolean("pendingPoint",p.pendingPoint);
                m.putBoolean("learned",p.learned);
                if(p.edition!=null)m.putUUID("edition",p.edition);
                m.putBoolean("spent",p.spent);
                list.add(m);
            });
            s.put("members",list);n.put(site.key,s);
        });
        ListTag out=new ListTag();
        mail.forEach((owner,q)->{
            for(Mail mail:q){
                CompoundTag r=new CompoundTag();
                r.putUUID("owner",owner);r.putLong("n",mail.serial);
                r.put("item",mail.stack.save(access));out.add(r);
            }
        });
        n.put("mail",out);
        ListTag boxes=new ListTag();
        sealed.forEach((key,items)->{
            CompoundTag s=new CompoundTag();
            s.putLong("pos",key);
            net.minecraft.world.ContainerHelper.saveAllItems(s,items,access);
            boxes.add(s);
        });
        n.put("sealed",boxes);
        return n;
    }
}
