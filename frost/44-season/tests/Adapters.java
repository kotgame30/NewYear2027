import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Read-only signature checks for the 0.9.16 companion contracts.
 * Never open a world, initialize mod classes or read player data. */
final class Adapters {
    private static Class<?> type(String name) throws ReflectiveOperationException {
        return Class.forName(name, false, Adapters.class.getClassLoader());
    }
    private static void require(boolean ok) {
        if (!ok) throw new IllegalStateException();
    }
    private static Class<?> field(Class<?> owner, String name, boolean shared) throws ReflectiveOperationException {
        var f = owner.getDeclaredField(name);
        require(Modifier.isStatic(f.getModifiers()) == shared);
        return f.getType();
    }
    private static void empty(Class<?> c, String name, boolean shared) throws ReflectiveOperationException {
        var t = field(c, name, shared);
        require(Map.class.isAssignableFrom(t) || Collection.class.isAssignableFrom(t));
    }
    private static Class<?> method(Class<?> c, String name, boolean shared, Class<?> result,
                                   Class<?>... args) throws ReflectiveOperationException {
        var m = c.getDeclaredMethod(name, args);
        require(Modifier.isStatic(m.getModifiers()) == shared);
        if (result != null) require(m.getReturnType() == result);
        return m.getReturnType();
    }
    private static void api(Class<?> c, String name, boolean shared, Class<?> result,
                            Class<?>... args) throws ReflectiveOperationException {
        require(Modifier.isPublic(c.getModifiers()) && Modifier.isPublic(c.getDeclaredMethod(name, args).getModifiers()));
        method(c, name, shared, result, args);
    }
    static void validate(boolean original) throws ReflectiveOperationException {
        var player = type("net.minecraft.server.level.ServerPlayer");
        var server = type("net.minecraft.server.MinecraftServer");
        var site = type("frostbases.ShelterService");
        method(site, "forLevel", true, site, type("net.minecraft.world.level.Level"));
        method(site, "paused", false, boolean.class);
        empty(field(site, "vaults", false), "attempts", false);
        var base = method(field(site, "store", false), "at", false, null, type("net.minecraft.core.BlockPos"));
        method(base, "owner", false, UUID.class);

        var contract = type("frostdeath.Contraband");
        if (!original) {
            api(contract, "activity", true, int.class, player);
            api(contract, "find", true, java.util.Optional.class, server);
        } else {
            var service = field(type("frostdeath.FrostDeath"), "current", true);
            var ledger = field(service, "ledger", false);
            var shipping = field(service, "shipping", false);
            method(ledger, "ready", false, boolean.class);
            method(ledger, "active", false, boolean.class);
            require(Collection.class.isAssignableFrom(method(ledger, "all", false, null)));
            empty(field(shipping, "workshop", false), "running", false);
            method(field(shipping, "move", false), "blocked", false, boolean.class);
            var dispatch = type("frostdeath.Dispatch");
            var lot = type("frostdeath.Lot");
            method(dispatch, "pending", true, boolean.class, lot);
            method(dispatch, "phase", true, int.class, lot);
            method(service, "session", false, null, player);
            method(field(shipping, "garage", false), "remaining", false, long.class, player);
        }

        var trade = type("fw.market.Trade");
        empty(trade, "active", true);
        empty(trade, "requests", true);
        method(type("fw.market.Page"), "busy", true, boolean.class, player);
        var desk = type("fw.market.api.CashDesk");
        api(type("fw.market.MarketCash"), "find", true, desk, Object.class);
        api(desk, "ready", false, boolean.class, UUID.class);
        var events = type("fw.market.MarketEvents");
        api(events, "listen", true, void.class, server, String.class, Consumer.class);
        api(events, "since", true, List.class, server, long.class, int.class);
        var fact = type("fw.market.MarketEvents$Fact");
        for (String key : List.of("count", "price", "version")) api(fact, key, false, int.class);
        for (String key : List.of("id", "actor")) api(fact, key, false, UUID.class);
        for (String key : List.of("name", "result")) api(fact, key, false, String.class);
        api(fact, "sequence", false, long.class);
        if (java.util.Arrays.stream(events.getDeclaredMethods()).anyMatch(m -> m.getName().equals("urgent"))) {
            var version = events.getField("API");
            require(Modifier.isStatic(version.getModifiers()) && version.getType() == int.class);
            api(events, "urgent", true, String.class, server, String.class, String.class, long.class, boolean.class);
        }
    }
}
