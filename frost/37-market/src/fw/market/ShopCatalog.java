package fw.market;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Read on the server at startup. No mod classes are loaded from optional catalogue rows. */
record ShopCatalog(long shiftTicks, Map<ShopRole,List<Offer>> lists, Tailor sew, Tailor upgrade) {
    private static final String FILE = "shops.json";
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();

    enum Kind { FIRST, PERSONAL, ORDER, STOCK, SWAP }

    record Tailor(int leather, int thread, int extra, int coins) {}

    private static Tailor tailoring(JsonObject cfg, boolean upgrade) {
        Tailor normal = upgrade ? new Tailor(4,2,2,1) : new Tailor(8,4,1,1);
        String key = upgrade ? "expand" : "sew";
        if (!cfg.has(key)) return normal;
        try {
            JsonObject row = cfg.getAsJsonObject(key);
            return new Tailor(between(row,"leather",1,64,normal.leather),
                between(row,"string",1,64,normal.thread), between(row,upgrade?"iron":"chest",1,64,normal.extra),
                between(row,"coins",1,4096,normal.coins));
        } catch (RuntimeException bad) {
            LOG.warn("Invalid tailor settings for {}. Restoring standard price.", key);
            return normal;
        }
    }

    record Goods(Item item, int amount, String name) {
        ItemStack sample() { return new ItemStack(item); }
        String id() { return BuiltInRegistries.ITEM.getKey(item).toString(); }
        String label() { return amount == 1 ? name : name + " × " + amount; }
    }

    /** STOCK is bought from a seller. SWAP consumes the listed goods in return for 'receive'. */
    record Offer(String id, Kind kind, Goods goods, int price, Goods receive, int limit,
                 int from, String group, String line) {
        boolean personal() { return kind == Kind.FIRST || kind == Kind.PERSONAL; }
        boolean demand() { return personal() || kind == Kind.ORDER; }
        boolean sell() { return kind == Kind.STOCK; }
        boolean swap() { return kind == Kind.SWAP; }
        String payout() {
            if (swap()) return receive.label();
            return (sell() ? "−" : "+") + price + " мон.";
        }
    }

    long shift(long ticks) { return ticks / shiftTicks; }

    /** A slot rotates among available rows. The order never depends on a join or a restart. */
    List<Offer> active(ShopRole role, long shift) {
        Map<String,List<Offer>> pools = new LinkedHashMap<>();
        for (Offer o : lists.getOrDefault(role,List.of())) {
            if (shift < o.from || (!o.sell() && Legacy.sells(o.goods.item))) continue;
            pools.computeIfAbsent(o.group, k -> new ArrayList<>()).add(o);
        }
        List<Offer> result = new ArrayList<>();
        for (var pool : pools.values()) result.add(pool.get(Math.floorMod(shift, pool.size())));
        return result;
    }

    static ShopCatalog load(Path directory) {
        Path path = directory.resolve(FILE);
        String defaults;
        try (InputStream stream = ShopCatalog.class.getResourceAsStream("/catalog/" + FILE)) {
            if (stream == null) throw new IOException("Missing default market catalogue");
            defaults = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("FrostMarket package lacks /catalog/shops.json",e);
        }
        try {
            if (Files.notExists(path)) Files.writeString(path, defaults, StandardOpenOption.CREATE_NEW);
            return parse(Files.readString(path));
        } catch (IOException | RuntimeException bad) {
            LOG.warn("Cannot read {}. Using bundled catalogue for this session.", path, bad);
            return parse(defaults);
        }
    }

    private static ShopCatalog parse(String raw) {
        JsonObject cfg = JsonParser.parseString(raw).getAsJsonObject();
        int minutes = between(cfg, "shiftMinutes", 10, 1440, 90);
        Map<ShopRole,List<Offer>> result = new LinkedHashMap<>();
        // Shipped cash shop outputs must not have a one-click cash-out, even in a later shift.
        Set<Item> outputs = new HashSet<>(List.of(Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.DIAMOND_PICKAXE, Items.POTION));
        JsonObject vendors = cfg.getAsJsonObject("vendors");
        for (ShopRole role : ShopRole.values()) {
            List<Offer> rows = new ArrayList<>();
            result.put(role, rows);
            JsonElement list = vendors.get(role.face);
            if (list == null || !list.isJsonArray()) continue;
            Set<String> ids = new HashSet<>();
            int number = 0;
            for (JsonElement element : list.getAsJsonArray()) {
                number++;
                try {
                    var row = element.getAsJsonObject();
                    var key = key(row.get("id").getAsString());
                    var kind = Kind.valueOf(row.get("type").getAsString().toUpperCase(Locale.ROOT));
                    var goods = goods(row);
                    var other = kind == Kind.SWAP ? goods(row.getAsJsonObject("receive")) : null;
                    if (goods == null || (kind == Kind.SWAP && other == null)) continue;
                    int price = kind == Kind.SWAP ? 0 : between(row,"coins",1,4096,0);
                    int limit = kind == Kind.FIRST || kind == Kind.PERSONAL ? 1 : between(row,"batches",1,512,1);
                    int start = between(row, "fromShift", 0, 99999,0);
                    String group = row.has("rotate") ? "pool/" + kind + "/" + key(row.get("rotate").getAsString()) : key;
                    String line = row.has("note") ? row.get("note").getAsString() : role.hello;
                    if (line.isBlank() || line.length() > 200 || !ids.add(key))
                        throw new IllegalArgumentException("Invalid note or duplicate id");
                    Offer offer = new Offer(role.face + "." + key, kind, goods, price, other, limit, start, group, line);
                    rows.add(offer);
                    if (offer.sell()) outputs.add(goods.item);
                    if (other != null) outputs.add(other.item);
                } catch (RuntimeException bad) {
                    LOG.warn("Skipped {} row {} for {} ({})", FILE, number, role.face, bad.getMessage());
                }
            }
        }
        int count = 0;
        for (List<Offer> rows : result.values()) {
            rows.removeIf(o -> {
                if (o.sell() || !outputs.contains(o.goods.item)) return false;
                LOG.warn("Hiding {} to prevent immediate resale of {}", o.id, o.goods.id());
                return true;
            });
            count += rows.size();
        }
        if (count == 0) throw new IllegalArgumentException("Empty market catalogue");
        LOG.info("FrostMarket: loaded {} offers, {} active minutes per shift", count, minutes);
        return new ShopCatalog(1200L * minutes, result, tailoring(cfg,false), tailoring(cfg,true));
    }

    private static Goods goods(JsonObject r) {
        ResourceLocation id = ResourceLocation.parse(r.get("item").getAsString());
        var candidate = BuiltInRegistries.ITEM.getOptional(id);
        if (candidate.isEmpty()) {
            LOG.info("Skipping offer for unavailable item {}", id);
            return null;
        }
        Item item = candidate.get();
        if (item == Items.AIR || id.getNamespace().equals("frostmarket")) throw new IllegalArgumentException("invalid goods");
        int count = between(r, "amount", 1, 4096, 1);
        String label = r.get("name").getAsString().strip();
        if (label.isEmpty() || label.length() > 42) throw new IllegalArgumentException("invalid goods name");
        return new Goods(item, count, label);
    }

    private static String key(String id) {
        if (!id.matches("[a-z0-9_]{1,48}")) throw new IllegalArgumentException("invalid key");
        return id;
    }

    private static int between(JsonObject row, String k, int low, int high, int fallback) {
        int value = row.has(k) ? Integer.parseInt(row.get(k).getAsString()) : fallback;
        if (value < low || value > high) throw new IllegalArgumentException(k);
        return value;
    }
}
