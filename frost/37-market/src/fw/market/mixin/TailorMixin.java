package fw.market.mixin;

import fw.market.Legacy;
import groundwork.TailorBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=TailorBridge.class, remap=false)
abstract class TailorMixin {
    @Inject(method="service", at=@At("HEAD"), cancellable=true)
    private static void market$service(ServerPlayer p, Entity npc, boolean upgrade, CallbackInfo ci) {
        Legacy.tailor(p,npc,upgrade);
        ci.cancel();
    }
}
