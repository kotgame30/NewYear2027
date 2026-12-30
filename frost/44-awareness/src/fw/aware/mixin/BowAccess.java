package fw.aware.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The native pierce flag controls contact bookkeeping and shield bypass. */
@Mixin(value=AbstractArrow.class,remap=false)
public interface BowAccess {
    @Invoker("setPierceLevel") void frosteye$pierce(byte count);
    @Invoker("onHitBlock") void frosteye$block(BlockHitResult block);
    @Accessor("inGround") boolean frosteye$lodged();
}
