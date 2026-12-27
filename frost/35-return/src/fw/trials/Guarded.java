package fw.trials;

import net.minecraft.server.level.ServerPlayer;

/** Executed by the authority that already validates each arena. */
public interface Guarded {
    void blockedBy(ServerPlayer defender);
}
