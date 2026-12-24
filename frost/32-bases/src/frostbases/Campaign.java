package frostbases;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import frostbases.api.ShelterEvents;

/** Only the 0.9.13 bridge knows the pre-API class names. No coordinates are copied or sent. */
final class Campaign {
    private final Method frozen, available, common;
    private final List<Method> landmarks = new ArrayList<>();
    Campaign() {
        if (loaded("luckygroundwork")) {
            frozen = method("groundwork.Integrated", "freezes", Level.class);
            available = method("groundwork.Integrated", "questAvailable", ServerPlayer.class);
            common = method("groundwork.Groundwork", "protects", Level.class, BlockPos.class);
        } else {
            frozen = available = common = null;
        }
        if (loaded("fwnocturne")) landmarks.add(method("fw.ll.Zone", "in", BlockPos.class));
        if (loaded("bluetrace")) landmarks.add(method("trace.Trace", "inside", BlockPos.class));
        if (loaded("frosttheatre")) landmarks.add(method("fw.theatre.SnowPlay", "inside", BlockPos.class));
    }
    private static boolean loaded(String mod) { return ModList.get().isLoaded(mod); }
    private static Method method(String className, String name, Class<?>... args) {
        try {
            Method m = Class.forName(className, false, Campaign.class.getClassLoader()).getDeclaredMethod(name, args);
            if (!m.trySetAccessible()) throw new IllegalAccessException(name);
            return m;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported campaign bridge: " + className + "." + name, e);
        }
    }
    private static boolean test(Method m, Object... args) {
        try { return (boolean) m.invoke(null, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Campaign predicate failed", e); }
    }
    boolean frozen(ServerLevel w) {
        return w.getServer().isPaused() || w.getServer().tickRateManager().isFrozen() ||
            (frozen != null && test(frozen, w));
    }
    boolean eligible(ServerPlayer p) { return available == null || test(available, p); }

    boolean reserved(ServerLevel w, BlockPos pos) {
        BlockPos spawn = w.getSharedSpawnPos();
        int r = Math.max(Rules.SPAWN.get(), w.getServer().getSpawnProtectionRadius());
        return Math.abs(pos.getX() - spawn.getX()) <= r && Math.abs(pos.getZ() - spawn.getZ()) <= r
            || common != null && test(common, w, pos) || inLandmark(pos);
    }
    private boolean inLandmark(BlockPos pos) {
        for (Method m : landmarks) if (test(m, pos)) return true;
        return false;
    }

    boolean fits(ServerLevel w, Base b) {
        BlockPos lo = b.min(), hi = b.max(), spawn = w.getSharedSpawnPos();
        int r = Math.max(Rules.SPAWN.get(), w.getServer().getSpawnProtectionRadius());
        if (lo.getY() < w.getMinBuildHeight() || hi.getY() >= w.getMaxBuildHeight()
             || !w.getWorldBorder().isWithinBounds(lo) || !w.getWorldBorder().isWithinBounds(hi)
             || (Math.abs(spawn.getX() - b.origin().getX()) <= b.radius() + r &&
                 Math.abs(spawn.getZ() - b.origin().getZ()) <= b.radius() + r)) return false;
        // Only on size selection and confirmation. These versioned predicates are pure geometry, no chunk requests.
        if (common != null || !landmarks.isEmpty())
            for (BlockPos p : BlockPos.betweenClosed(lo, hi))
                if ((common != null && p.getY() == lo.getY() && test(common, w, p)) || inLandmark(p)) return false;
        return true;
    }
    boolean allowed(ServerLevel w, Base b) {
        return fits(w, b) && !NeoForge.EVENT_BUS.post(new ShelterEvents.Registration(w, b.min(), b.max())).isCanceled();
    }
}
