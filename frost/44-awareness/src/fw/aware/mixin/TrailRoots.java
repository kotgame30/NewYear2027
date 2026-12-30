package fw.aware.mixin;

import fw.aware.Trail;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="fw.witchvisual.WitchHit",remap=false)
abstract class TrailRoots {
    @Redirect(method="roots",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerPlayer;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean frosteye$roots(ServerPlayer p,MobEffectInstance effect,Entity witch){
        if(effect.getEffect().is(MobEffects.MOVEMENT_SLOWDOWN)&&effect.getDuration()>0){
            int ticks=Trail.chilled(p,effect.getDuration());
            if(ticks!=effect.getDuration())effect=new MobEffectInstance(effect.getEffect(),ticks,effect.getAmplifier(),effect.isAmbient(),effect.isVisible(),effect.showIcon());
        }
        return p.addEffect(effect,witch);
    }
}
