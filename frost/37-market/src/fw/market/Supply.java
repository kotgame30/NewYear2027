package fw.market;

import com.mojang.logging.LogUtils;
import fw.market.ShopCatalog.Goods;
import fw.market.ShopCatalog.Kind;
import fw.market.ShopCatalog.Offer;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.*;
import java.util.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * W07 catalogue overlay, owned by the server. Nothing here is copied into shops.json.
 * The supply marker is assigned only here. Neither a custom id nor a large batch count in
 * the ordinary catalogue can turn an existing listing into an unmetered barter.
 */
enum Supply {
    QUARTZ("crow", "minecraft:diorite", 32, "Диорит", "minecraft:quartz", 4, "Незер-кварц",
        "Беру обычный диорит. Четыре кристалла за полстопки. Для своих дробильных колёс хватит двух партий."),
    BURNER("beaver", "create:iron_sheet", 8, "Железный лист", "create:blaze_burner", 1, "Горелка всполоха",
        "Ставь под чашу. Ифрит уже внутри, только дремлет. Подкинь угля, тогда пойдёт латунь."),
    KELP("walrus", "minecraft:sand", 24, "Песок", "minecraft:kelp", 1, "Ламинария",
        "Отделил один живой отросток. Высади на дне в воде и оставь место вверх."),
    SAND("walrus", "minecraft:sand", 24, "Песок", "minecraft:soul_sand", 2, "Песок душ",
        "Привёз со дна. Один блок оставь под грядку, второй пусти на костёр душ для вентилятора."),
    WART("yeti", "minecraft:sweet_berries", 16, "Сладкие ягоды", "minecraft:nether_wart", 2, "Адский нарост",
        "Один в воду, второй посади на песок душ от Моржа. Дай ему вырасти, и будет свой урожай."),
    RODS("yeti", "minecraft:copper_ingot", 8, "Медь", "minecraft:blaze_rod", 2, "Стержень ифрита",
        "Стержень над тремя булыжниками даст стойку. Из второго сделай огненный порошок для заправки."),
    ASH("beaver", "minecraft:cobbled_deepslate", 32, "Колотый сланец", "minecraft:netherrack", 8, "Незерак",
        "Раздроби красный камень в колёсах. Спрессуй муку с сахаром и яйцом. Четверть ведра лавы — и торт для горелки готов.");

    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    final String face, note;
    private final String cost, prize, inputName, outputName;
    private final int amount, outputCount;

    Supply(String face,String cost,int amount,String inputName,String prize,int count,String outputName,String note) {
        this.face=face;
        this.cost=cost;
        this.amount=amount;
        this.inputName=inputName;
        this.prize=prize;
        this.outputCount=count;
        this.outputName=outputName;
        this.note=note;
    }

    // A dearer way round a blockade. Both counters spend the same personal
    // allowance. Moving either shop or signing in again cannot refresh it.
    String relay(){
        return switch(this){
            case QUARTZ,KELP->"sable";case SAND,RODS->"grinch";case BURNER->"yeti";
            case WART->"walrus";case ASH->"crow";
        };
    }
    int relayPrice(){return amount+amount/2;}
    int quota(){return switch(this){case RODS->2;case ASH->3;default->0;};}
    int allowance(net.minecraft.nbt.CompoundTag shops,String who,long shift){
        if(quota()==0)return Integer.MAX_VALUE;
        var log=shops.getCompound("imports");
        return log.getLong("shift")==shift?Math.max(0,quota()-log.getCompound(who).getInt(name())):quota();
    }
    void mark(net.minecraft.nbt.CompoundTag shops,String who,long shift,int n){
        if(quota()==0)return;
        var log=shops.getCompound("imports");
        if(log.getLong("shift")!=shift)log=new net.minecraft.nbt.CompoundTag();
        log.putLong("shift",shift);
        var row=Board.child(log,who);
        row.putInt(name(),row.getInt(name())+n);shops.put("imports",log);
    }
    String outputName(){return outputName;}
    String prize(){return prize;}
    private static Goods plain(String id,int count,String name) {
        var stack=CatalogIcon.stack(id);
        return stack.isEmpty() ? null : new Goods(stack.getItem(),count,name,id);
    }

    private static Properties switches(Path dir) {
        Path path=dir.resolve("w07.properties");
        Properties switches=new Properties();
        if (Files.notExists(path)) {
            String defaults="enabled=true\nbrewing=true\nkelp=true\ncontracts=true\n";
            try {Files.writeString(path,defaults,StandardOpenOption.CREATE_NEW);}
            catch(FileAlreadyExistsException ignored){}
            catch(IOException ex){LOG.warn("Cannot create W07 configuration at {}",path,ex);}
        }
        if (!Files.isRegularFile(path)) return switches;
        try (var in=Files.newBufferedReader(path)) {
            switches.load(in);
        } catch (IOException | IllegalArgumentException bad) {
            LOG.warn("Cannot read {}. W07 supplies disabled.",path,bad);
            return new Properties();
        }
        return switches;
    }

    private static Set<Supply> selected(Properties switches) {
        if (!Boolean.parseBoolean(switches.getProperty("enabled","").strip())) return Set.of();
        var active=EnumSet.of(QUARTZ,BURNER,ASH);
        if(Boolean.parseBoolean(switches.getProperty("brewing","").strip()))active.addAll(EnumSet.of(SAND,WART,RODS));
        if(Boolean.parseBoolean(switches.getProperty("kelp","").strip()))active.add(KELP);
        return active;
    }

    static Set<Supply> enabled(Path dir) { return selected(switches(dir)); }

    /** Only extend the exact stock list. Custom contract whitelists always win.
     * BoardOrders still validates plain stacks, registry entries and batch size as usual. */
    static void contracts(Path dir,Properties board) throws IOException {
        var config=switches(dir);
        var services=selected(config);
        if(services.isEmpty() || !Boolean.parseBoolean(config.getProperty("contracts","").strip())) return;
        var defaults=new Properties();
        defaults.load(new StringReader(BoardOrders.DEFAULTS));
        var entries=board.stringPropertyNames().stream().filter(k->k.startsWith("supply.")).toList();
        if(entries.isEmpty())board.putAll(defaults);
        else if(entries.size()!=defaults.size() || entries.stream().anyMatch(k->!board.get(k).equals(defaults.get(k))))return;
        board.setProperty("supply.26","minecraft:diorite|Диорит");
        board.setProperty("supply.27","minecraft:quartz|Кварц");
        board.setProperty("supply.28","create:iron_sheet|Лист железа");
        board.setProperty("supply.29","create:zinc_ingot|Цинк");
        board.setProperty("supply.30","create:brass_sheet|Лист латуни");
        board.setProperty("supply.31","create:electron_tube|Эл. лампа");
        board.setProperty("supply.32","create:blaze_burner|Горелка");
        board.setProperty("supply.37","minecraft:netherrack|Незерак");
        if(services.contains(WART)) {
            board.setProperty("supply.33","minecraft:nether_wart|Нарост");
            board.setProperty("supply.34","minecraft:soul_sand|Песок душ");
            board.setProperty("supply.35","minecraft:blaze_rod|Стержень ифрита");
            board.setProperty("supply.36","minecraft:blaze_powder|Огненный порошок");
        }
    }

    static void extend(Map<ShopRole,List<Offer>> vendors,Set<Item> outputs,Set<Supply> enabled) {
        if (enabled.isEmpty()) return;
        Set<Item> reserved=Set.copyOf(outputs);
        for (var entry:vendors.entrySet()) {
            var role=entry.getKey();
            var rows=entry.getValue();
            if (!role.resident() || rows.isEmpty()) continue;
            for (Supply service:enabled) {
                boolean relay=role.face.equals(service.relay());
                if (!relay&&!role.face.equals(service.face)) continue;
                String key="w07_"+service.name().toLowerCase(Locale.ROOT);
                String id=role.face+"."+key;
                Goods goods=plain(service.cost,relay?service.relayPrice():service.amount,service.inputName);
                Goods receive=plain(service.prize,service.outputCount,service.outputName);
                if (goods==null || receive==null || reserved.contains(goods.item()) || reserved.contains(receive.item())
                    || rows.stream().anyMatch(o -> o.id().equals(id))) {
                    LOG.warn("Skipped {} (missing goods, existing source or conflicting listing)",id);
                    continue;
                }
                // The normal catalogue pass below still rejects buybacks across ALL rotations.
                if (service==QUARTZ&&!relay) replacePublicQuartz(rows,outputs);
                rows.add(new Offer(id,Kind.SWAP,goods,0,receive,service==QUARTZ?2:1,0,key,relay?"Привозной запас. "+service.note:service.note,0,service));
                outputs.add(receive.item());
                LOG.info("W07 enabled {}: {} x {} -> {} x {}",id,goods.id(),goods.amount(),receive.id(),receive.amount());
            }
        }
    }

    // Only the stock 0.9.16 order or the bundled 0.9.0 note that says quartz is unavailable.
    private static void replacePublicQuartz(List<Offer> rows,Set<Item> outputs) {
        if (outputs.contains(Items.POLISHED_GRANITE)) return;
        boolean granite=rows.stream().anyMatch(o->o.id().equals("crow.granite"));
        for (int i=0;i<rows.size();i++) {
            var o=rows.get(i);
            if (o.kind()!=Kind.PERSONAL || !o.group().equals("pool/PERSONAL/gems") || o.price()!=1 || o.from()!=0) continue;
            boolean original=!granite && o.id().equals("crow.quartz") && o.goods().item()==Items.QUARTZ && o.goods().amount()==18;
            boolean local=o.id().equals("crow.granite") && o.goods().item()==Items.POLISHED_GRANITE && o.goods().amount()==48
                && o.line().equals("Белый камень пока не везут. Давай рыжий, гладкий, без сколов.");
            if (original || local) {
                rows.set(i,new Offer("crow.granite",o.kind(),local?o.goods():plain("minecraft:polished_granite",48,"Полированный гранит"),
                    1,null,1,0,o.group(),"Хочу рыжий камень для башни. Сорок восемь штук, гладких и без сколов.",0,null));
            }
        }
    }
}
