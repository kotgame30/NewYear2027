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
record ShopCatalog(long shiftTicks, long earlyTicks, Map<ShopRole,List<Offer>> lists, Tailor sew, Tailor upgrade,int fitting,List<StockNotes.Entry> disabled) {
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

    record Goods(Item item, int amount, String name, String id) {
        ItemStack sample() { return CatalogIcon.stack(id); }
        String label() { return amount == 1 ? name : name + " × " + amount; }
    }

    /** STOCK is bought from a seller. SWAP consumes the listed goods in return for 'receive'. */
    record Offer(String id, Kind kind, Goods goods, int price, Goods receive, int limit,
                 int from, String group, String line, int advance, Supply supply) {
        boolean repeatable() { return supply != null; }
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
            if(role.face.equals("foma")&&o.group.equals("pool/STOCK/rare")&&Parking.rest(shift))continue;
            if (shift < o.from || (!o.sell() && Legacy.sells(o.goods.item))) continue;
            pools.computeIfAbsent(o.group, k -> new ArrayList<>()).add(o);
        }
        List<Offer> result = new ArrayList<>();
        for (var pool : pools.values()) {
            long turn = shift;
            // Otherwise a pause every third shift permanently suppresses every third rare lot.
            if (role.face.equals("foma") && pool.getFirst().group.equals("pool/STOCK/rare"))
                turn = Parking.rareTurn(shift);
            result.add(pool.get(Math.floorMod(turn, pool.size())));
        }
        return result;
    }

    List<Offer> reservations(long shift) {
        return lists.entrySet().stream().filter(e -> e.getKey().face.equals("foma"))
            .flatMap(e -> e.getValue().stream()).filter(o -> o.advance>0 && shift>=o.from).toList();
    }

    static ShopCatalog load(Path directory) {
        Path path = directory.resolve(FILE);
        var supplies = Supply.enabled(directory);
        String defaults;
        try (InputStream stream = ShopCatalog.class.getResourceAsStream("/catalog/" + FILE)) {
            if (stream == null) throw new IOException("Missing default market catalogue");
            defaults = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("FrostMarket package lacks /catalog/shops.json",e);
        }
        try {
            MarketSources.configure(defaults);
            if (Files.notExists(path)) Files.writeString(path, defaults, StandardOpenOption.CREATE_NEW);
            JsonObject cfg=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            var vendors=cfg.getAsJsonObject("vendors");
            // A file from an existing world may contain a mix of old stock and hand-built shops.
            // Upgrade only an unchanged vendor and never write over the operator's copy.
            try(var in=ShopCatalog.class.getResourceAsStream("/catalog/shops-093.json")){
                if(in!=null){
                    var old=JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("vendors");
                    var updated=JsonParser.parseString(defaults).getAsJsonObject().getAsJsonObject("vendors");
                    for(String key:old.keySet())if(old.get(key).equals(vendors.get(key))&&updated.has(key))
                        vendors.add(key,updated.get(key));
                }
            }
            // Add the spool only to an untouched pre-archive shop. An explicit
            // empty list, reordered rows or an operator edit always win.
            var stock=JsonParser.parseString(defaults).getAsJsonObject().getAsJsonObject("vendors");
            if(stock.has("crow")&&vendors.has("crow")){
                var without=stock.getAsJsonArray("crow").deepCopy();
                for(int i=without.size()-1;i>=0;i--)
                    if("hitch".equals(without.get(i).getAsJsonObject().get("id").getAsString()))without.remove(i);
                if(without.equals(vendors.get("crow")))vendors.add("crow",stock.get("crow"));
            }
            if(stock.has("yeti")&&vendors.has("yeti")){
                var former=stock.getAsJsonArray("yeti").deepCopy();
                for(var entry:former)if("roots".equals(entry.getAsJsonObject().get("id").getAsString()))
                    entry.getAsJsonObject().addProperty("note","Плотно поешь перед дорогой, согреешься изнутри.");
                if(former.equals(vendors.get("yeti")))vendors.add("yeti",stock.get("yeti"));
            }
            // Compare whole vendors, including row order. Never insert an offer into a custom file.
            for(String face:List.of("foma","grinch","walrus")){
                if(!stock.has(face)||!vendors.has(face))continue;
                var before=stock.getAsJsonArray(face).deepCopy();
                for(int i=before.size()-1;i>=0;i--){
                    var row=before.get(i).getAsJsonObject();
                    switch(face+"."+row.get("id").getAsString()){
                        case "foma.misprint"->before.remove(i);
                        case "foma.pack"->{
                            row.addProperty("name","На чёрный день");row.addProperty("batches",1);
                            row.addProperty("note","Одна пачка из бардачка. Гринч за неё даже пустоту упакует по высшему разряду.");
                            row.addProperty("rotate","rare");
                        }
                        case "foma.reserve"->{
                            row.addProperty("name","Особый резерв Фомы");row.addProperty("rotate","rare");
                            row.addProperty("note","Настойка для особого случая. Морж за нераспечатанную отдаёт раковину из личной коллекции.");
                        }
                        case "grinch.pack"->{
                            row.addProperty("name","На чёрный день");
                            row.getAsJsonObject("receive").addProperty("name","Слишком дорогая упаковка");
                            row.addProperty("note","О, знакомый акциз. Давай сюда, заверну тебе сам воздух. С фанфарами.");
                        }
                        case "walrus.reserve"->row.addProperty("name","Особый резерв Фомы");
                    }
                }
                if(before.equals(vendors.get(face)))vendors.add(face,stock.get(face));
            }
            if(!vendors.has("foma") || originalFoma(vendors.get("foma"))){
                // Never overwrite an existing file. An explicit [] or any custom Foma rows win.
                vendors.add("foma",JsonParser.parseString(defaults).getAsJsonObject().getAsJsonObject("vendors").get("foma"));
                LOG.info("Using bundled Foma catalogue for absent or unchanged original rows. Kept {} intact.",path);
            }
            return parse(cfg.toString(),supplies);
        } catch (IOException | RuntimeException bad) {
            LOG.warn("Cannot read {}. Using bundled catalogue for this session.", path, bad);
            return parse(defaults,supplies);
        }
    }

    private static boolean originalFoma(JsonElement rows) {
        if(!rows.isJsonArray() || rows.getAsJsonArray().size()==0)return false;
        try(var in=ShopCatalog.class.getResourceAsStream("/catalog/legacy-foma.json")){
            return in!=null && rows.equals(JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)));
        }catch(IOException|RuntimeException bad){
            LOG.warn("Cannot compare original Foma catalogue. Keeping configured offers.",bad);
            return false;
        }
    }

    private static ShopCatalog parse(String raw, Set<Supply> supplies) {
        OfferRules.reset();MarketSources.reset();
        var notes=new ArrayList<StockNotes.Entry>();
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
                    if(row.has("testOnly")&&row.get("testOnly").getAsBoolean()&&!Boolean.getBoolean("frost.market.testLots")){
                        StockNotes.skip(notes,role,row,number,"тестовый ассортимент выключен",false);
                        continue;
                    }
                    var key = key(row.get("id").getAsString());
                    var kind = Kind.valueOf(row.get("type").getAsString().toUpperCase(Locale.ROOT));
                    if(role.face.equals("foma")&&(kind==Kind.FIRST||kind==Kind.PERSONAL))
                        throw new IllegalArgumentException("Only shared batches at the car");
                    var goods = goods(row);
                    var other = kind == Kind.SWAP ? goods(row.getAsJsonObject("receive")) : null;
                    if(goods==null||kind==Kind.SWAP&&other==null){
                        StockNotes.skip(notes,role,row,number,"нет нужного предмета в сборке",true);
                        continue;
                    }
                    if(!StockNotes.knownVariant(goods.id())||other!=null&&!StockNotes.knownVariant(other.id())){
                        StockNotes.skip(notes,role,row,number,"вариант недоступен на сервере",true);
                        continue;
                    }
                    int price = kind == Kind.SWAP ? 0 : between(row,"coins",1,4096,0);
                    int limit = kind == Kind.FIRST || kind == Kind.PERSONAL ? 1 : between(row,"batches",1,512,1);
                    int start = between(row, "fromShift", 0, 99999,0);
                    String group = row.has("rotate") ? "pool/" + kind + "/" + key(row.get("rotate").getAsString()) : key;
                    String line = row.has("note") ? row.get("note").getAsString() : role.hello;
                    if (line.isBlank() || line.length() > 200 || !ids.add(key))
                        throw new IllegalArgumentException("Invalid note or duplicate id");
                    int advance = 0;
                    if (row.has("advance") && role.face.equals("foma") && kind==Kind.STOCK && !group.equals("pool/STOCK/rare"))
                        advance = Math.min(price-1,between(row, "advance", 0, 4096, 0));
                    Offer offer = new Offer(role.face + "." + key, kind, goods, price, other, limit, start, group, line, advance, null);
                    OfferRules.read(offer.id(),row);
                    MarketSources.approve(role,offer,row);
                    rows.add(offer);
                    if (offer.sell()) outputs.add(goods.item);
                    if (other != null) outputs.add(other.item);
                } catch (RuntimeException bad) {
                    StockNotes.skip(notes,role,element.isJsonObject()?element.getAsJsonObject():new JsonObject(),
                        number,"ошибка строки "+number+" в shops.json",false);
                    LOG.warn("Skipped {} row {} for {} ({})", FILE, number, role.face, bad.getMessage());
                }
            }
        }
        Supply.extend(result,outputs,supplies);
        // Smoking is the exact vanilla transformation of fish the customer supplied.
        // Keep the fisherman's one-time job only when no other shop sells or gives cod.
        boolean onlySmoke=result.values().stream().flatMap(List::stream)
            .filter(o->o.sell()&&o.goods.item==Items.COOKED_COD||o.swap()&&o.receive.item==Items.COOKED_COD)
            .allMatch(o->o.id.equals("walrus.smoke")&&o.swap()&&o.goods.item==Items.COD
                &&o.goods.amount==6&&o.receive.amount==6&&o.limit<=2);
        int count = 0;
        for (List<Offer> rows : result.values()) {
            rows.removeIf(o -> {
                if(onlySmoke&&o.id.equals("walrus.cod")&&o.kind==Kind.FIRST&&o.goods.item==Items.COOKED_COD
                    &&o.goods.amount==6&&o.price==1)return false;
                if (o.sell() || !outputs.contains(o.goods.item) || o.swap()&&Keepsakes.barter(o)) return false;
                notes.add(new StockNotes.Entry(o.id,"",o.goods.name(),o.goods.id(),"конфликт выдачи и обратной скупки",false));
                LOG.warn("Hiding {} to prevent immediate resale of {}", o.id, o.goods.id());
                return true;
            });
            count += rows.size();
        }
        StockNotes.supply(notes,result,supplies);
        if (count == 0) throw new IllegalArgumentException("Empty market catalogue");
        LOG.info("FrostMarket: loaded {} offers, {} active minutes per shift", count, minutes);
        return new ShopCatalog(1200L * minutes, 1200L*Math.min(minutes/2,between(cfg,"earlyMinutes",0,30,15)), result, tailoring(cfg,false), tailoring(cfg,true),between(cfg,"fittingCoins",1,16,1),List.copyOf(notes));
    }

    private static Goods goods(JsonObject r) {
        ResourceLocation id = ResourceLocation.parse(r.get("item").getAsString());
        var candidate = BuiltInRegistries.ITEM.getOptional(id);
        if (candidate.isEmpty()) {
            LOG.info("Skipping offer for unavailable item {}", id);
            return null;
        }
        Item item = candidate.get();
        if (item == Items.AIR || id.getNamespace().equals("frostmarket")&&!Keepsakes.known(id.toString())) throw new IllegalArgumentException("invalid goods");
        int count = between(r, "amount", 1, 4096, 1);
        String label = r.get("name").getAsString().strip();
        if (label.isEmpty() || label.length() > 42) throw new IllegalArgumentException("invalid goods name");
        String icon=id.toString()+(r.has("variant") ? "#"+r.get("variant").getAsString() : "");
        if (CatalogIcon.stack(icon).isEmpty()) throw new IllegalArgumentException("unsupported variant "+icon);
        return new Goods(item, count, label, icon);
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
