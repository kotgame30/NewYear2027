package fw.aware.mixin;
import fw.aware.Awareness;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A cloud interrupts sight, not damage, path collision or the existing threat record. */
@Mixin(value=LivingEntity.class,remap=false)
abstract class SmokeSight {
    @Inject(method="hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),cancellable=true)
    private void frosteye$obscured(Entity entity,CallbackInfoReturnable<Boolean> ci){
        if(entity instanceof ServerPlayer p&&(Object)this instanceof Mob mob&&Awareness.obscured(mob,p))
            ci.setReturnValue(false);
    }
}
