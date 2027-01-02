package fw.market.mixin;

import fw.market.Cash;
import fw.market.CoinSounds;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemEntity.class)
abstract class PartialCoinMixin {
    // When only part fits, the final addResource pass makes no progress. Inventory.add
    // returns false on 1.21.1 even though the stack shrank, so vanilla sends no take
    // packet. Observe that case only. Leave the actual insert and its result untouched.
    @Redirect(method="playerTouch",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"),require=0)
    private boolean market$listenForChange(Inventory inventory,ItemStack stack){
        int before=Cash.isCoin(stack)?stack.getCount():0;
        boolean accepted=inventory.add(stack);
        if(!accepted && !stack.isEmpty() && before>stack.getCount())
            CoinSounds.partial((ItemEntity)(Object)this,before-stack.getCount());
        return accepted;
    }
}
