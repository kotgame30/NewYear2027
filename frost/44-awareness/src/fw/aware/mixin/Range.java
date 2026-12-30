package fw.aware.mixin;
import fw.aware.Awareness;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=TargetingConditions.class,remap=false)
abstract class Range {
 @Redirect(method="test",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getVisibilityPercent(Lnet/minecraft/world/entity/Entity;)D"))
 private double frosteye$visibility(LivingEntity target,Entity observer){
  double original=target.getVisibilityPercent(observer);
  return observer instanceof Mob m && Awareness.ordinary(m)?original*Awareness.factor(m,target):original;
 }
}
