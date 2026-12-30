package fw.season;

import com.tiviacz.travelersbackpack.TravelersBackpack;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import java.io.IOException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Native 10.1.41 slot. The existing player NBT remains the sole authoritative stack. */
final class PackSlot {
    private static final String KEY="travelersbackpack:travelers_backpack";
    static boolean supported(){return !TravelersBackpack.enableIntegration();}
    static void apply(ServerPlayer p,CompoundTag snapshot,boolean restore)throws IOException {
        if(!supported())return;
        var tag=snapshot.getCompound("neoforge:attachments").getCompound(KEY);
        var original=ItemStack.parseOptional(p.registryAccess(),tag);
        if(!tag.isEmpty()&&original.isEmpty())throw new IOException("FW30 T14");
        var slot=AttachmentUtils.getAttachment(p).orElseThrow(()->new IOException("FW30 T15"));
        if(!restore){
            if(slot.hasBackpack()){
                if(!ItemStack.matches(original,slot.getBackpack()))throw new IOException("FW30 T16");
                slot.remove();
            }
            if(slot.hasBackpack())throw new IOException("FW30 T17");
        }else{
            // Player.load normally deserializes this slot. A reconnect may already have the exact item.
            if(!ItemStack.matches(original,slot.getBackpack())){
                slot.remove();
                if(!original.isEmpty())slot.equipBackpack(original.copy());
            }
            if(!ItemStack.matches(original,slot.getBackpack()))throw new IOException("FW30 T18");
            slot.synchronise();
        }
    }
}
