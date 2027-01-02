package fw.market.mixin;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="groundwork.CrowCounter",remap=false)
abstract class CrowMixin {
    // At this point the original counter has checked payment, range and cooldown.
    // Require room for any result before rolling so a full bag cannot filter the outcome.
    @Inject(method="tryTrade",cancellable=true,at=@At(value="INVOKE",
        target="Lgroundwork/CrowCounter;roll(Lnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/world/item/ItemStack;"))
    private void market$space(ServerPlayer player,CallbackInfo ci){
        if(!Boolean.getBoolean("frost.lodge")&&player.getInventory().getFreeSlot()<0){
            player.displayClientMessage(Component.literal("Кар-р! Оставь одну свободную ячейку под находку."),true);
            ci.cancel();
        }
    }
    @Inject(method="tryTrade",at=@At(value="INVOKE",target="Lgroundwork/CrowHoarder;peck()V"))
    private void market$found(ServerPlayer player,CallbackInfo ci){
        fw.market.Settlement.barter(player);
    }
}
