package fw.aware.mixin;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MeleeAttackGoal does not read the player's ATTACK_SPEED attribute.
 * Keep movement, targeting, line-of-sight and swing intact. Only the time
 * between actual attacks is stretched, and only while the oil is active. */
@Mixin(value=MeleeAttackGoal.class,remap=false)
abstract class CausticPace {
 @Shadow @Final protected PathfinderMob mob;
 @Shadow private int ticksUntilNextAttack;
 @Inject(method="tick",at=@At("HEAD"))
 private void frosteye$recover(CallbackInfo ci){
  if(ticksUntilNextAttack>0&&fw.aware.Infusion.slowed(mob)&&Math.floorMod(mob.tickCount*3,10)<3)ticksUntilNextAttack++;
 }
}
