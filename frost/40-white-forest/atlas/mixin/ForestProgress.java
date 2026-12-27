package northatlas.mixin;

import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.multiplayer.ClientAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the vanilla progress snapshot already sent to *this connection* by the server.
 * Never set a client advancement listener (the vanilla L screen owns it). */
@Mixin(ClientAdvancements.class)
public interface ForestProgress {
    @Accessor("progress")
    Map<AdvancementHolder, AdvancementProgress> forest$progress();
}
