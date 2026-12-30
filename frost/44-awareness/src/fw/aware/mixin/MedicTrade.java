package fw.aware.mixin;

import fw.aware.FieldCare;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Market already consumes crouch + interact on either interaction packet at HIGHEST.
 * Only hand off a trained medic's care gesture. Everything else still goes to Market. */
@Pseudo @Mixin(targets="fw.market.Market",remap=false)
abstract class MedicTrade {
    @Inject(method="interact(Lnet/neoforged/neoforge/event/entity/player/PlayerInteractEvent;Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),cancellable=true)
    private void frosteye$examine(PlayerInteractEvent event,Entity target,CallbackInfo callback){
        if(FieldCare.medicalGesture(event,target))callback.cancel();
    }
}
