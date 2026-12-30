package fw.aware.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Only applied to the client and called on the pocket's own thirteen slots. */
@Mixin(value=Slot.class,remap=false)
public interface TrailCellPos {
    @Mutable @Accessor("x") void frosteye$x(int x);
    @Mutable @Accessor("y") void frosteye$y(int y);
}
