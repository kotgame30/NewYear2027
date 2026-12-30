package fw.market.mixin;

import fw.market.Legacy;
import groundwork.Integrated;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Integrated.class, remap=false)
abstract class GrinchMixin {
    @Inject(method="isCoin",at=@At("HEAD"),cancellable=true)
    private static void market$canonical(net.minecraft.world.item.ItemStack stack,CallbackInfoReturnable<Boolean> ci){
        ci.setReturnValue(fw.market.Cash.standard(stack));
    }

    @Inject(method="start", at=@At("HEAD"))
    private void market$worldOpened(CallbackInfo ci) { Legacy.beginStock(); }

    @Inject(method="start", at=@At("RETURN"))
    private void market$settingsLoaded(CallbackInfo ci) { Legacy.finishStock(); }

    // Both questShop and the conversation fallback reach this branch after the original
    // mode, vendor-tag, reach and visibility checks, and after the greeting animation.
    @Inject(method="openShop", cancellable=true, at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerPlayer;openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"))
    private void market$open(Player actor, Entity npc, CallbackInfoReturnable<Boolean> ci) {
        Legacy.grinch((ServerPlayer) actor,npc);
        ci.setReturnValue(true);
    }
}
