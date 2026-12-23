package frostbases.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Use the server's already-locked vanilla save handle for the integrated host's level.dat. */
@Mixin(MinecraftServer.class)
public interface HostStorageAccess {
    @Accessor("storageSource")
    LevelStorageSource.LevelStorageAccess frostbases$storageSource();
}
