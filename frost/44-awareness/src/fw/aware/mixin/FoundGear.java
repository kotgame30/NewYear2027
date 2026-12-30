package fw.aware.mixin;
import fw.aware.Gear11;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=LootTable.class,remap=false)
abstract class FoundGear {
    @ModifyArg(method="fill",at=@At(value="INVOKE",target="Lnet/minecraft/world/Container;setItem(ILnet/minecraft/world/item/ItemStack;)V"),index=1)
    private ItemStack frosteye$chest(ItemStack item){return Gear11.dropped(item);}
}
