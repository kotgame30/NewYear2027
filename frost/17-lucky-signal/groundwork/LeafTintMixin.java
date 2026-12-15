package groundwork.mixin;

import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Weather2 2.8.7 calls an absent method in the pinned CoroUtil 1.3.8.
 * An empty palette selects the particle's own biome tint / fallback colour.
 * Recheck this client-only redirect when updating either dependency. */
@Pseudo
@Mixin(targets="extendedrenderer.particle.entity.ParticleTexLeafColor",remap=false)
abstract class LeafTintMixin {
    @Redirect(method="<init>",require=0,at=@At(value="INVOKE",
        target="Lcom/corosus/coroutil/util/CoroUtilColor;getColors(Lnet/minecraft/world/level/block/state/BlockState;)[I"))
    private int[] frost$useBiomeTint(BlockState state) {
        return new int[0];
    }
}
