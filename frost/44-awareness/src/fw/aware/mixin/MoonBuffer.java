package fw.aware.mixin;
import fw.aware.Workshop;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=LivingEntity.class,remap=false)
abstract class MoonBuffer {
    @ModifyVariable(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",argsOnly=true,index=1,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffectInstance;getEffect()Lnet/minecraft/core/Holder;",ordinal=0))
    private MobEffectInstance frosteye$buffer(MobEffectInstance effect){return (Object)this instanceof ServerPlayer p?Workshop.adjust(p,effect):effect;}
}
