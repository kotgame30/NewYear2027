package fw.legends.mixin;

import fw.legends.LegendBooks;
import fw.snowroot.Ritual;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Ritual.class,remap=false)
abstract class LakePrize {
    // Only the real guardian UUID, type, area, active ritual and first transition
    // reach finish(). The other guardians use the same path but have different tags.
    @Inject(method="death",at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Lfw/snowroot/Chronicle;finish(Lnet/minecraft/server/level/ServerLevel;Lfw/snowroot/Ritual$State;Lfw/snowroot/Chronicle$Guardian;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V"),require=1,allow=1)
    private static void legend$lake(LivingDeathEvent event,CallbackInfo ci){
        var boss=event.getEntity();
        if(boss.getTags().contains("mistress")&&boss.level() instanceof ServerLevel level)
            LegendBooks.drop(level,boss.position(),event.getSource().getEntity());
    }
}
