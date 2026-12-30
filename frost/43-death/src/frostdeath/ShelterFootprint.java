package frostdeath;

import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.Method;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Read-only occupancy of the administrator's proposed volume. Never cache the registry,
 * list shelters, return their data or use owner-online status to authorize a move.
 * No general-purpose network endpoint. Call on the main server thread for each preview
 * and again for the commit, including the location about to be restored.
 */
@FunctionalInterface
interface ShelterFootprint {
    boolean occupied(BlockPos pos) throws ReflectiveOperationException;

    static ShelterFootprint in(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw unavailable();
        var mod = ModList.get().getModContainerById("frostbases");
        if (mod.isEmpty()) return pos -> false;
        try {
            Class<?> bridge;
            try {
                bridge = Class.forName("frostbases.GarageBoundaries");
            } catch (ClassNotFoundException legacy) {
                String version = mod.get().getModInfo().getVersion().toString();
                if (!Set.of("0.9.0", "0.10.0").contains(version)) throw unavailable();
                return legacy(level);
            }
            Method query = bridge.getMethod("occupied", ServerLevel.class, BlockPos.class);
            if (query.getReturnType() != boolean.class) throw unavailable();
            return pos -> (boolean) query.invoke(null, level, pos);
        } catch (ReflectiveOperationException | LinkageError | SecurityException | InaccessibleObjectException failure) {
            throw unavailable();
        }
    }

    /**
     * The two published builds have no occupancy API. RaidPolicy.held only guards
     * anchors while the owner is online. That would let an installer place a garage
     * in another part of an active shelter. Use only a boolean existence test on the
     * existing in-memory index, never a possibly stale snapshot of the save.
     */
    private static ShelterFootprint legacy(ServerLevel level) throws ReflectiveOperationException {
        Class<?> service = Class.forName("frostbases.ShelterService");
        Class<?> store = Class.forName("frostbases.BaseStore");
        Method lookup = service.getDeclaredMethod("forLevel", Level.class);
        var field = service.getDeclaredField("store");
        Method locked = store.getDeclaredMethod("locked");
        Method at = store.getDeclaredMethod("at", BlockPos.class);
        if (field.getType() != store || lookup.getReturnType() != service ||
            locked.getReturnType() != boolean.class || !at.getReturnType().getName().equals("frostbases.Base") ||
            !lookup.trySetAccessible() || !field.trySetAccessible() ||
            !locked.trySetAccessible() || !at.trySetAccessible()) throw unavailable();
        Object live = lookup.invoke(null, level);
        if (live == null) throw unavailable();
        Object index = field.get(live);
        if (index == null || (boolean) locked.invoke(index)) throw unavailable();
        return pos -> at.invoke(index, pos) != null;
    }

    private static IllegalArgumentException unavailable() {
        return new IllegalArgumentException("Проверить границы убежищ сейчас нельзя. Размещение отменено.");
    }
}
