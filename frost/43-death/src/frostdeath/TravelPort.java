package frostdeath;

import java.util.List;
import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tiviacz.travelersbackpack.items.TravelersBackpackItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Native wearable on 10.1.41. Curios/Accessories own their own slots if enabled. */
final class TravelPort implements Outfit.Port {
    @Override public String type(){return Outfit.TRAVEL;}
    @Override public List<Outfit.Place> slots(ServerPlayer p){
        return !TravelersBackpack.enableIntegration()&&AttachmentUtils.getAttachment(p).isPresent()
            ?List.of(Outfit.BACK):List.of();
    }
    @Override public ItemStack worn(ServerPlayer p,Outfit.Place slot){
        return AttachmentUtils.isWearingBackpack(p)?AttachmentUtils.getWearingBackpack(p):ItemStack.EMPTY;
    }
    @Override public boolean accepts(ServerPlayer p,Outfit.Place slot,ItemStack s){
        return slot.equals(Outfit.BACK)&&s.getItem() instanceof TravelersBackpackItem;
    }
    @Override public void stage(ServerPlayer p,Outfit.Place slot,ItemStack s,CompoundTag snapshot){
        // TravelersBackpackSerializable uses saveOptional directly. Its equip method sends real packets,
        // so do not call it with speculative choices or during a journal replay.
        var attachments=snapshot.getCompound("neoforge:attachments");
        var data=(CompoundTag)s.saveOptional(p.registryAccess());
        if(!ItemStack.matches(s,ItemStack.parseOptional(p.registryAccess(),data))||
            !attachments.getCompound(type()).isEmpty())throw new IllegalStateException("Unstable wearable slot");
        attachments.put(type(),data);
        snapshot.put("neoforge:attachments",attachments);
    }
    @Override public void install(ServerPlayer p,Outfit.Place slot,ItemStack s){
        AttachmentUtils.equipBackpack(p,s.copy());
    }
}
