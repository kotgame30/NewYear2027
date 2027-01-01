package fw.market;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tiviacz.travelersbackpack.init.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Native Traveler's Backpack wearable. A separate outfit edit is deliberately
 * not an inventory slot: its contents are never currency or tailoring supplies.
 * The only permitted changes are dye and the existing +9 alteration. */
record Outfit(ItemStack before,ItemStack after) {
    private static final String ATTACHMENTS="neoforge:attachments",KEY="travelersbackpack:travelers_backpack";
    static ItemStack worn(ServerPlayer p){
        var s=AttachmentUtils.getWearingBackpack(p);
        return s!=null&&Cash.backpack(s)?s:ItemStack.EMPTY;
    }
    static boolean nativeWearer(ServerPlayer p){
        return !TravelersBackpack.enableIntegration()&&AttachmentUtils.getAttachment(p)
            .map(value->value.hasBackpack()&&value.getBackpack()==worn(p)).orElse(false);
    }
    boolean matches(ServerPlayer p){
        return nativeWearer(p)&&ItemStack.matches(before,worn(p));
    }
    private static boolean saved(ServerPlayer p,ItemStack s){
        var tag=s.save(p.registryAccess());
        var back=ItemStack.parse(p.registryAccess(),tag);
        return back.isPresent()&&tag.equals(back.get().save(p.registryAccess()));
    }
    boolean valid(ServerPlayer p){
        if(!matches(p)||before.getCount()!=1||!Cash.backpack(before)||after.getCount()!=1||!saved(p,after))return false;
        var expected=before.copy();
        int cap=before.getOrDefault(ModDataComponents.STORAGE_SLOTS.get(),0);
        int next=after.getOrDefault(ModDataComponents.STORAGE_SLOTS.get(),0);
        if(next==cap){
            var dye=after.get(DataComponents.DYED_COLOR);if(dye==null)return false;
            expected.set(DataComponents.DYED_COLOR,dye);
        }else{
            if(cap<=0||cap>63||next!=cap+9)return false;
            expected.set(ModDataComponents.STORAGE_SLOTS.get(),next);
            net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA,expected,
                t->t.putBoolean("frost_sable_expanded",true));
        }
        return ItemStack.matches(expected,after);
    }
    void apply(ServerPlayer p){
        if(!matches(p))throw new IllegalStateException("Backpack changed at settlement");
        var a=AttachmentUtils.getAttachment(p).orElseThrow();
        if(before.getOrDefault(ModDataComponents.STORAGE_SLOTS.get(),0).intValue()==after.getOrDefault(ModDataComponents.STORAGE_SLOTS.get(),0).intValue()){
            // Retain the live wrapper and its upgrade handlers for a fabric change.
            a.getBackpack().set(DataComponents.DYED_COLOR,after.get(DataComponents.DYED_COLOR));
            a.synchronise();
        }else{
            // The storage handler is sized when constructed, not on stack update.
            a.equipBackpack(after.copy());
        }
    }
    CompoundTag journal(ServerPlayer p,CompoundTag player){
        var original=before.save(p.registryAccess());
        if(!original.equals(player.getCompound(ATTACHMENTS).get(KEY)))throw new IllegalStateException("Unsupported wearable format");
        var change=new CompoundTag();change.put("before",original);change.put("after",after.save(p.registryAccess()));
        return change;
    }
    static boolean replay(CompoundTag save,CompoundTag edit){
        var begin=edit.getCompound("before");var end=edit.getCompound("after");
        if(!begin.getString("id").equals("travelersbackpack:standard")||!begin.getString("id").equals(end.getString("id"))
            ||begin.getInt("count")!=1||end.getInt("count")!=1)return false;
        var parts=save.getCompound(ATTACHMENTS);
        if(!begin.equals(parts.get(KEY)))return false;
        parts.put(KEY,end.copy());return true;
    }
    static void owner(CompoundTag world,CompoundTag newer){
        // Moving a pack to or from the back also changes the carried slots.
        // On owner recovery take both halves from the same generation. Never
        // transplant the player's other NeoForge attachments.
        var from=newer.getCompound(ATTACHMENTS);
        var to=world.getCompound(ATTACHMENTS);
        if(from.contains(KEY,Tag.TAG_COMPOUND)){
            to.put(KEY,from.getCompound(KEY).copy());
            world.put(ATTACHMENTS,to);
        }else if(!from.contains(KEY)&&to.contains(KEY,Tag.TAG_COMPOUND)){
            // NeoForge can omit a default (unequipped) attachment. Keeping
            // the older one here would also put the pack back on the owner
            // while ownerOnLoad restores the same pack in the carried slots.
            to.remove(KEY);
            if(to.isEmpty())world.remove(ATTACHMENTS);
        }
    }
}
