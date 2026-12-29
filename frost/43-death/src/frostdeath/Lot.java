package frostdeath;

import java.util.*;
import de.maxhenkel.corpse.corelib.death.Death;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Inventory is always the mod's Death. No shadow inventory in a marker, icon or packet. */
final class Lot {
    final Death death;
    final UUID id, owner;
    final int number;
    final String cause;
    BlockPos place;
    int revision;
    CompoundTag policy = new CompoundTag();
    Lot(Death death,int number,String cause,BlockPos place) {
        this.death=death;
        id=Objects.requireNonNull(death.getId());
        owner=Objects.requireNonNull(death.getPlayerUUID());
        this.number=number;
        this.cause=cause;
        this.place=place.immutable();
        // This is the visual mirror for the corpse renderer. It must never become loot.
        death.getEquipment().clear();
    }
    /** New rights are children of the same ledger. A split is made only on detached records,
     * and committed with the original debit. No stacks or identity are copied to a marker. */
    static Lot empty(net.minecraft.server.MinecraftServer server,UUID id,UUID owner,String name,BlockPos at,int number,String cause) {
        var t=new CompoundTag();
        t.putUUID("Id",id);t.putUUID("PlayerUuid",owner);t.putString("PlayerName",name);
        t.putDouble("PosX",at.getX()+.5);t.putDouble("PosY",at.getY());t.putDouble("PosZ",at.getZ()+.5);
        t.putString("Dimension","minecraft:overworld");
        for(String key:List.of("MainInventory","ArmorInventory","OffHandInventory","Items","Equipment"))
            t.put(key,new net.minecraft.nbt.ListTag());
        return new Lot(Death.fromNBT(server.registryAccess(),t),number,cause,at);
    }
    UUID root(){return policy.hasUUID("source")?policy.getUUID("source"):id;}
    String ownerName(){
        String s=policy.getString("owner_label");
        if(s.isEmpty())s=death.getPlayerName();
        if(s==null||s.isBlank())return "Владелец";
        return s.replaceAll("[§\\p{Cntrl}]","").strip().substring(0,Math.min(32,s.replaceAll("[§\\p{Cntrl}]","").strip().length()));
    }
    Lot split(Ledger store,UUID receiver,String alias,String label){
        var next=empty(store.server,UUID.randomUUID(),receiver,alias,place,store.next(receiver),label);
        next.policy.putUUID("source",root());
        next.policy.putUUID("originator",policy.hasUUID("originator")?policy.getUUID("originator"):owner);
        if(owner.equals(receiver)){
            if(policy.contains("selected"))next.policy.putInt("selected",Outfit.selected(this));
            if(policy.contains("training_owner"))next.policy.putString("training_owner",policy.getString("training_owner"));
            if(policy.contains("owner_label"))next.policy.putString("owner_label",ownerName());
        }
        return next;
    }
    int append(ItemStack s,Outfit.Place origin){
        if(s.isEmpty())throw new IllegalArgumentException("Empty transfer");
        int slot=origin.simple()?origin.index():-1;
        if(slot<0||slot>=41||!item(slot).isEmpty()){
            slot=size();
            if(slot>=41+255)throw new IllegalArgumentException("Too many additional stacks for this record");
            death.getAdditionalItems().add(s.copy());
        }else if(slot<36)death.getMainInventory().set(slot,s.copy());
        else if(slot<40)death.getArmorInventory().set(slot-36,s.copy());
        else death.getOffHandInventory().set(0,s.copy());
        Outfit.mark(this,slot,origin);
        return slot;
    }
    void moveWhole(Lot dest,int index){
        var stack=item(index);
        dest.append(stack,Outfit.origin(this,index));
        remove(index,stack.getCount());
    }
    boolean empty(){return death.getAllItems().isEmpty();}
    int size(){return 41+death.getAdditionalItems().size();}
    ItemStack item(int slot){
        if(slot<0||slot>=size())return ItemStack.EMPTY;
        if(slot<36)return death.getMainInventory().get(slot);
        if(slot<40)return death.getArmorInventory().get(slot-36);
        if(slot==40)return death.getOffHandInventory().get(0);
        return death.getAdditionalItems().get(slot-41);
    }
    ItemStack stock(int address){return Pockets.stock(this,address);}
    void remove(int slot,int amount){
        var stack=item(slot);
        if(amount<1||amount>stack.getCount())throw new IllegalArgumentException("Invalid withdrawal");
        stack.shrink(amount);
    }
    void compact(){Dispatch.compact(this);Outfit.compact(this);death.getAdditionalItems().removeIf(ItemStack::isEmpty);}
    int stacks(){return death.getAllItems().size();}
    CompoundTag encode(HolderLookup.Provider lookup) {
        CompoundTag t=new CompoundTag();
        t.putInt("format",1);
        t.put("death",death.toNBT(lookup));
        t.putLong("place",place.asLong());
        t.putInt("number",number);
        t.putString("cause",cause);
        t.putInt("revision",revision);
        t.put("policy",policy.copy());
        return t;
    }
    static Lot read(HolderLookup.Provider lookup,CompoundTag t) {
        if(t.getInt("format")!=1)throw new IllegalStateException("Unsupported grave format");
        var lot=new Lot(Death.fromNBT(lookup,t.getCompound("death")),t.getInt("number"),
            t.getString("cause"),BlockPos.of(t.getLong("place")));
        lot.policy=t.getCompound("policy").copy();
        lot.revision=t.getInt("revision");
        Dispatch.validate(lot);
        return lot;
    }
    private static final List<String> INVENTORIES=List.of("MainInventory","ArmorInventory","OffHandInventory","Items");
    private static java.io.IOException incompatible(String detail,Throwable reason){
        return new java.io.IOException("FrostDeath: incompatible inventory. "+detail+
            " Оставьте мир и журнал вместе. Восстановите исходные версии модов или откройте прежнюю копию.",reason);
    }
    static void requireItems(CompoundTag data,List<String> fields)throws java.io.IOException{
        Set<String> missing=new TreeSet<>();
        for(String field:fields)for(var entry:data.getList(field,net.minecraft.nbt.Tag.TAG_COMPOUND)){
            var id=((CompoundTag)entry).getString("id");
            if(id.isEmpty())continue; // Empty slot. Non-empty records also pass a lossless conversion check.
            var key=net.minecraft.resources.ResourceLocation.tryParse(id);
            if(key==null)throw incompatible("Неверное имя предмета в разделе "+field+".",null);
            if(!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(key))missing.add(key.toString());
        }
        if(!missing.isEmpty())throw incompatible("Не найдены предметы: "+String.join(", ",missing)+".",null);
    }
    /** Corpse tolerates missing registry entries. Conversion must instead stop before any journal write. */
    static Lot fromDisk(HolderLookup.Provider lookup,CompoundTag row) throws java.io.IOException {
        var before=row.getCompound("death");
        requireItems(before,INVENTORIES);
        try{
            var lot=read(lookup,row);
            var after=lot.death.toNBT(lookup);
            for(String field:INVENTORIES)if(!Objects.equals(before.get(field),after.get(field)))
                throw incompatible("Изменились свойства предметов в разделе "+field+".",null);
            return lot;
        }catch(RuntimeException failure){
            throw incompatible("Не удалось восстановить запись или права на имущество.",failure);
        }
    }
    Lot copy(HolderLookup.Provider lookup) {
        var result=read(lookup,encode(lookup));
        verify(result);
        return result;
    }
    void verify(Lot other) {
        if(!id.equals(other.id)||!owner.equals(other.owner)||size()!=other.size())
            throw new IllegalStateException("Unstable death "+id);
        for(int i=0;i<size();i++)if(!ItemStack.matches(item(i),other.item(i)))
            throw new IllegalStateException("Unstable stack "+id+"/"+i);
    }
}
