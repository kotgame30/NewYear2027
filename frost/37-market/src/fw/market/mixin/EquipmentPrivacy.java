package fw.market.mixin;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Tracking clients normally receive the exact held stack, including the atlas
 * carrier id and the folio title. Only replace public equipment display copies.
 * Inventory sync, possession checks, mods' gun stacks and the source list stay intact.
 */
@Mixin(value=ClientboundSetEquipmentPacket.class,remap=false)
abstract class EquipmentPrivacy {
    @ModifyVariable(method="<init>(ILjava/util/List;)V",at=@At("HEAD"),argsOnly=true)
    private static List<Pair<EquipmentSlot,ItemStack>> market$publicEquipment(List<Pair<EquipmentSlot,ItemStack>> entries) {
        List<Pair<EquipmentSlot,ItemStack>> result=entries;
        for(int i=0;i<entries.size();i++){
            var entry=entries.get(i);
            ItemStack item=entry.getSecond();
            if(item.isEmpty())continue;
            var data=item.get(DataComponents.CUSTOM_DATA);
            var key=BuiltInRegistries.ITEM.getKey(item.getItem());
            if(!(data!=null&&data.contains("frost_carrier"))
                &&!(key.getNamespace().equals("frostmarket")&&key.getPath().equals("wallet"))
                &&!(key.getNamespace().equals("frost_private_atlas")&&key.getPath().equals("field_sheet")))continue;
            if(result==entries)result=new ArrayList<>(entries);
            result.set(i,Pair.of(entry.getFirst(),new ItemStack(item.getItem(),item.getCount())));
        }
        return result;
    }
}
