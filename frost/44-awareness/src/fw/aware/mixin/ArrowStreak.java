package fw.aware.mixin;

import fw.aware.BowView;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Replace only the cosmetic critical puff in a client tick of a traced shot.
 * The critical flag, sounds, bubbles, damage roll and vanilla arrows stay intact. */
@Mixin(value=AbstractArrow.class,remap=false)
abstract class ArrowStreak {
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/projectile/AbstractArrow;isCritArrow()Z"))
    private boolean frosteye$showCriticalPuffs(AbstractArrow arrow){
        return arrow.isCritArrow()&&(!arrow.level().isClientSide||!BowView.traced(arrow.getId()));
    }
}
