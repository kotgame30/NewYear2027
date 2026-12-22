package privateatlas.mixin;

import hunternif.mc.impl.atlas.core.scaning.ITileDetector;
import hunternif.mc.impl.atlas.core.scaning.WorldScanner;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The native biome detector only. Never read a global overlay or request a new chunk. */
@Mixin(value=WorldScanner.class,remap=false)
public interface ClientScanner {
    @Invoker("getBiomeDetectorForWorld")
    ITileDetector frost$detector(ResourceKey<Level> dimension);
}
