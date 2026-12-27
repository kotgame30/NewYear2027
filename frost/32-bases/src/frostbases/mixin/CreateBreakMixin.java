package frostbases.mixin;

import frostbases.RaidPolicy;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.simibubi.create.foundation.utility.BlockHelper", remap=false)
abstract class CreateBreakMixin {
    @Inject(method="destroyBlockAs", at=@At("HEAD"), cancellable=true)
    private static void frostbases$beforeToolDrops(Level w, BlockPos pos, Player p, ItemStack tool, float chance,
                                                   Consumer<ItemStack> drops, CallbackInfo ci) {
        if (RaidPolicy.held(w, pos) || RaidPolicy.closedInventory(w, pos) || frostbases.CreateBridge.locked(w,pos)) ci.cancel();
    }
}
