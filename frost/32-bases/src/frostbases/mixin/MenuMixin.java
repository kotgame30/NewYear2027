package frostbases.mixin;

import frostbases.Protection;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class MenuMixin {
    @Inject(method="clicked", at=@At("HEAD"), cancellable=true)
    private void frostbases$recheck(int slot, int button, ClickType type, Player p, CallbackInfo ci) {
        if (Protection.stale(p)) ci.cancel();
    }
}
