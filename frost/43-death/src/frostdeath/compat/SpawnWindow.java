package frostdeath.compat;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Vanilla gives even a reconnecting courier a short spawn window. Only surrender it on hostile action. */
@Mixin(ServerPlayer.class)
public interface SpawnWindow {
    @Accessor("spawnInvulnerableTime") void frostdeath$setSpawnWindow(int ticks);
}
