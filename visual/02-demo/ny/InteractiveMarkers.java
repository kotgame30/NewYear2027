package ny;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Villager.Profession;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

final class InteractiveMarkers {
    enum Point {
        HINT("Книга загадок", "ПКМ · прочитать", NamedTextColor.AQUA),
        CACHE("Подарочный сундук", "ПКМ · взять осколок", NamedTextColor.LIGHT_PURPLE),
        DELIVERY("Сдача подарков", "ПКМ · сдать осколок", NamedTextColor.GOLD),
        LUCKY("Морозный лаки-блок", "ПКМ · открыть", NamedTextColor.GOLD),
        MERCHANT("Зимний торговец", "ПКМ · открыть лавку", NamedTextColor.AQUA),
        STEWARD("Распорядитель", "ПКМ · зимнее лобби", NamedTextColor.LIGHT_PURPLE),
        EVENT_CACHE("Снежный схрон", "ПКМ · 3 монеты", NamedTextColor.AQUA),
        EVENT_CARAVAN("Рыночный караван", "ПКМ · 3 хлеба за 1 монету", NamedTextColor.GOLD),
        EVENT_TOWER("Сигнал башни", "ПКМ · один талон на всех", NamedTextColor.LIGHT_PURPLE),
        SNOW_EXIT("Выход из снежков","ПКМ · вернуться на прежнее место", NamedTextColor.AQUA),
        FINALE("Итоги у ёлки", "ПКМ · места, награды и лобби", NamedTextColor.GOLD),
        BASE("Тайник базы", "ПКМ · припасы / рейд · Shift + ПКМ · щит владельца", NamedTextColor.GOLD),
        BUNKER("Терминал убежища", "ПКМ · карточка и голосование", NamedTextColor.AQUA),
        MAFIA("Стол Мафии", "ПКМ · роль и действия", NamedTextColor.RED);

        final Component label;

        Point(String title, String action, NamedTextColor color) {
            label = Component.text(title, color).append(Component.newline())
                .append(Component.text(action, NamedTextColor.WHITE));
        }
    }

    private static final class Marker {
        final Location location;
        final Point point;
        final String key;
        final List<Entity> entities = new ArrayList<>();
        Interaction hitbox;

        Marker(Location location, Point point, String key) {
            this.location = location;
            this.point = point;
            this.key = key;
        }

        void despawn() {
            entities.forEach(Entity::remove);
            entities.clear();
            hitbox = null;
        }
    }

    private final LinkedHashMap<String, Marker> markers = new LinkedHashMap<>();

    void configure(Point point, Location location) {
        configure(point,point.name(),location);
    }

    void showCache(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Player player, boolean close) {
        Marker marker = markers.get(Point.CACHE.name());
        if (marker == null) return;
        for (Entity entity : marker.entities) {
            if (player.canSee(entity) == close) continue;
            if (close) player.showEntity(plugin, entity);
            else player.hideEntity(plugin, entity);
        }
    }

    void configureBase(java.util.UUID owner, Location location) {
        configure(Point.BASE,owner.toString(),location);
    }

    void eventLabel(Point point,Component label) {
        Marker marker = markers.get(point.name());
        if (marker == null) return;
        for (Entity entity : marker.entities) {
            if (entity instanceof TextDisplay display && !label.equals(display.text())) display.text(label);
        }
    }

    void configureLucky(String id, Location location) {
        configure(Point.LUCKY,id,location);
    }

    private void configure(Point point, String key, Location location) {
        Marker previous = markers.get(key);
        if (previous != null && Objects.equals(previous.location, location)) return;
        if (previous != null) previous.despawn();
        if (location == null) markers.remove(key);
        else markers.put(key, new Marker(location.clone(),point,key));
    }

    Point identify(Entity entity) {
        Marker marker = find(entity);
        return marker == null ? null : marker.point;
    }

    String identifyKey(Entity entity) {
        Marker marker = find(entity);
        return marker == null ? null : marker.key;
    }

    private Marker find(Entity entity) {
        for (Marker marker : markers.values()) {
            if (entity.equals(marker.hitbox) || entity instanceof Villager && marker.entities.contains(entity)) return marker;
        }
        return null;
    }

    void refresh() {
        for (Marker marker : markers.values()) {
            Location at = marker.location;
            if (!at.isWorldLoaded() || !at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
                marker.despawn();
            } else if (marker.hitbox == null || marker.entities.stream().anyMatch(entity -> !entity.isValid())) {
                marker.despawn();
                spawn(marker.point, marker);
            }
        }
    }

    void remove() {
        markers.values().forEach(Marker::despawn);
        markers.clear();
    }

    private void spawn(Point point, Marker marker) {
        Location at = marker.location;
        World world = at.getWorld();
        switch (point) {
            case HINT -> {
                block(point, marker, Material.LECTERN, 0, 0.95f);
                item(point, marker, Material.WRITTEN_BOOK, 0.96, 0.48f);
            }
            case CACHE -> {
                block(point, marker, Material.BLUE_ICE, 0, 0.96f, 0.16f);
                item(point, marker, Material.CHEST, 0.57, 1.25f);
                item(point, marker, Material.AMETHYST_SHARD, 1.18, 0.38f);
            }
            case DELIVERY -> {
                block(point, marker, Material.STRIPPED_SPRUCE_WOOD, 0, 0.83f);
                block(point, marker, Material.GOLD_BLOCK, 0.72, 0.92f, 0.20f);
                item(point, marker, Material.BELL, 1.1, 0.64f);
            }
            case EVENT_CACHE -> {
                block(point,marker,Material.BLUE_ICE,0,0.96f,0.19f);
                item(point,marker,Material.CHEST,0.57,1.14f);
                item(point,marker,Material.SNOWBALL,1.14,0.38f);
            }
            case EVENT_CARAVAN -> {
                block(point,marker,Material.STRIPPED_SPRUCE_WOOD,0,0.96f,0.28f);
                item(point,marker,Material.BARREL,0.62,0.98f);
                item(point,marker,Material.BREAD,1.18,0.48f);
            }
            case EVENT_TOWER -> {
                block(point,marker,Material.POLISHED_DEEPSLATE,0,0.88f,0.78f);
                block(point,marker,Material.AMETHYST_BLOCK,0.78,0.52f,0.25f);
                item(point,marker,Material.BELL,1.2,0.52f);
            }
            case SNOW_EXIT -> item(point,marker,Material.BELL,0.8,0.95f);
            case FINALE -> {
                block(point,marker,Material.LECTERN,0,0.96f);
                item(point,marker,Material.WRITTEN_BOOK,1.08,0.55f);
            }
            case BASE -> {
                block(point,marker,Material.STRIPPED_SPRUCE_WOOD,0,0.84f,0.3f);
                item(point,marker,Material.BARREL,0.68,0.95f);
            }
            case BUNKER, MAFIA -> {
                block(point,marker,Material.POLISHED_DEEPSLATE,0,0.86f,0.86f);
                block(point,marker,Material.SEA_LANTERN,0.86,0.52f,0.27f);
            }
            case LUCKY -> luckyPackage(marker);
            case MERCHANT, STEWARD -> marker.entities.add(world.spawn(at, Villager.class, villager -> {
                protect(point, villager);
                villager.setAI(false);
                villager.setCollidable(false);
                villager.setSilent(true);
                villager.setRemoveWhenFarAway(false);
                villager.setVillagerType(Villager.Type.SNOW);
                villager.setProfession(point == Point.STEWARD ? Profession.LIBRARIAN : Profession.CARTOGRAPHER);
            }));
        }
        boolean villager = point == Point.MERCHANT || point == Point.STEWARD;
        marker.entities.add(world.spawn(at.clone().add(0, villager ? 2.25 : 1.60, 0), TextDisplay.class, display -> {
            protect(point, display);
            if (point == Point.LUCKY) {
                LuckyStyle style = LuckyStyle.forPoint(marker.key);
                LuckyStyle.Category category = style.category(marker.key);
                display.text(Component.text(style.title(marker.key)+" · "+category.label,category.color)
                    .append(Component.newline()).append(Component.text(style.district+" · "+style.zone(marker.key),style.color))
                    .append(Component.newline()).append(Component.text(style.detail(marker.key)+" · ПКМ",NamedTextColor.WHITE)));
                display.setViewRange(0.55f);
            } else display.text(point.label);
            display.setBillboard(Display.Billboard.CENTER);
            if (point == Point.BASE) display.setViewRange(0.20f);
            display.setSeeThrough(false);
            display.setShadowed(true);
            display.setBrightness(new Display.Brightness(15, 15));
        }));
        marker.hitbox = world.spawn(at, Interaction.class, hitbox -> {
            protect(point, hitbox);
            hitbox.setInteractionWidth(1.3f);
            hitbox.setInteractionHeight(villager ? 2.05f : 1.44f);
            hitbox.setResponsive(true);
        });
        marker.entities.add(marker.hitbox);
    }

    private static void luckyPackage(Marker marker) {
        Point point = Point.LUCKY;
        LuckyStyle style = LuckyStyle.forPoint(marker.key);
        var category = style.category(marker.key);
        block(point,marker,Material.PACKED_ICE,0,0.96f,0.16f);
        switch (category) {
            case ORDINARY -> {
                block(point,marker,category.body,0.16,0.87f,0.57f);
                block(point,marker,style.material,0.50,0.90f,0.12f);
                block(point,marker,Material.SNOW_BLOCK,0.73,0.9f,0.12f);
                item(point,marker,category.emblem,1.04,0.40f);
            }
            case RARE -> {
                block(point,marker,category.body,0.16,0.68f,0.8f);
                block(point,marker,style.material,0.64,0.78f,0.14f);
                block(point,marker,Material.SNOW_BLOCK,0.96,0.73f,0.12f);
                item(point,marker,category.emblem,1.28,0.47f);
            }
            case RISKY -> {
                block(point,marker,category.body,0.16,0.87f,0.37f);
                block(point,marker,style.material,0.48,0.9f,0.11f);
                block(point,marker,Material.SNOW_BLOCK,0.59,0.70f,0.14f);
                block(point,marker,Material.DEEPSLATE_TILES,0.73,0.50f,0.27f);
                item(point,marker,category.emblem,1.22,0.44f);
            }
        }
    }

    private static void block(Point point, Marker marker, Material material, double y, float width) {
        block(point, marker, material, y, width, width);
    }

    private static void block(Point point, Marker marker, Material material, double y, float width, float height) {
        Location at = marker.location.clone().add(0, y, 0);
        marker.entities.add(at.getWorld().spawn(at, BlockDisplay.class, display -> {
            protect(point, display);
            display.setBlock(material.createBlockData());
            display.setTransformation(new Transformation(new Vector3f(-width/2, 0, -width/2),
                new Quaternionf(), new Vector3f(width, height, width), new Quaternionf()));
        }));
    }

    private static void item(Point point, Marker marker, Material material, double y, float scale) {
        Location at = marker.location.clone().add(0, y, 0);
        marker.entities.add(at.getWorld().spawn(at, ItemDisplay.class, display -> {
            protect(point, display);
            ItemStack icon=new ItemStack(material);
            if (point==Point.LUCKY) {
                var meta=icon.getItemMeta();
                var custom=meta.getCustomModelDataComponent();
                custom.setStrings(java.util.List.of("winter_demo"));
                meta.setCustomModelDataComponent(custom);
                icon.setItemMeta(meta);
                display.setBillboard(Display.Billboard.VERTICAL);
            }
            display.setItemStack(icon);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(scale), new Quaternionf()));
            display.setBrightness(new Display.Brightness(15, 15));
        }));
    }

    private static void protect(Point point, Entity entity) {
        if (point == Point.CACHE) entity.setVisibleByDefault(false);
        entity.setPersistent(false);
        entity.setInvulnerable(true);
        entity.setGravity(false);
        String scope = switch (point) {
            case STEWARD -> "lobby";
            case FINALE -> "finale";
            case SNOW_EXIT -> "snowballs";
            case EVENT_CACHE, EVENT_CARAVAN, EVENT_TOWER -> "event";
            case BASE -> "base";
            case BUNKER -> "bunker";
            case MAFIA -> "mafia";
            case LUCKY, MERCHANT -> "pilot";
            default -> "quest";
        };
        entity.addScoreboardTag("newyeargate." + scope + "." + point.name().toLowerCase(java.util.Locale.ROOT));
    }
}
