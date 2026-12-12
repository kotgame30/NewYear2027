package ny;

import org.bukkit.Material;
import net.kyori.adventure.text.format.NamedTextColor;

enum LuckyStyle {
    BERRY("berry", 1, "Брусничная опушка", Material.RED_CONCRETE, NamedTextColor.RED),
    PINE("pine", 2, "Сосновый яр", Material.LIGHT_BLUE_CONCRETE, NamedTextColor.AQUA),
    FOX("fox", 3, "Лисья слобода", Material.ORANGE_CONCRETE, NamedTextColor.GOLD),
    STAR("star", 4, "Звёздный бор", Material.PURPLE_CONCRETE, NamedTextColor.LIGHT_PURPLE),
    BELL("bell", 5, "Колокольный край", Material.YELLOW_CONCRETE, NamedTextColor.YELLOW),
    RAID("raid:", 0, "Рейдовый двор", Material.RED_CONCRETE, NamedTextColor.RED),
    DEFAULT("", 0, "Зимний фестиваль", Material.CYAN_CONCRETE, NamedTextColor.AQUA);

    enum Reward { COINS, SUPPLIES, VOUCHER, FROST }

    enum Category {
        ORDINARY("Обычный",Material.LIGHT_BLUE_CONCRETE,Material.SNOWBALL,NamedTextColor.AQUA),
        RARE("Редкий",Material.PURPLE_CONCRETE,Material.AMETHYST_SHARD,NamedTextColor.LIGHT_PURPLE),
        RISKY("Рискованный",Material.CRIMSON_PLANKS,Material.MAGMA_CREAM,NamedTextColor.RED);

        final String label;
        final Material body;
        final Material emblem;
        final NamedTextColor color;

        Category(String label,Material body,Material emblem,NamedTextColor color) {
            this.label=label;
            this.body=body;
            this.emblem=emblem;
            this.color=color;
        }
    }

    final String prefix;
    final int number;
    final String district;
    final Material material;
    final NamedTextColor color;

    LuckyStyle(String prefix, int number, String district, Material material, NamedTextColor color) {
        this.prefix = prefix;
        this.number = number;
        this.district = district;
        this.material = material;
        this.color = color;
    }

    static LuckyStyle forPoint(String id) {
        if (FestivalZones.RAID_REWARD.equals(id)) return RAID;
        for (LuckyStyle style : values()) if (id.startsWith(style.prefix + "-")) return style;
        return DEFAULT;
    }

    String title(String id) {
        if (this==RAID) return "Рейдовая добыча";
        return this == DEFAULT ? "ЛАКИ · " + id : "ЛАКИ " + number + "." + id.substring(prefix.length() + 1);
    }

    Reward reward(String id) {
        if (this == DEFAULT || this == RAID) return Reward.COINS;
        return switch (id) {
            case "berry-3", "pine-3" -> Reward.VOUCHER;
            case "star-3", "bell-3" -> Reward.FROST;
            case "fox-3" -> Reward.SUPPLIES;
            default -> id.endsWith("-2") ? Reward.SUPPLIES : Reward.COINS;
        };
    }

    Category category(String id) {
        if (this == RAID) return Category.RISKY;
        return switch (reward(id)) {
            case VOUCHER -> Category.RARE;
            case FROST -> Category.RISKY;
            default -> Category.ORDINARY;
        };
    }

    String detail(String id) {
        if (this == RAID) return "6–7 монет · открытый рейд · PvP";
        return switch (reward(id)) {
            case COINS -> "Монеты · "+minimumCoins(id)+"–"+(minimumCoins(id)+1);
            case SUPPLIES -> "Хлеб · "+bread(id)+" шт.";
            case VOUCHER -> "Талон · компас или подсказка";
            case FROST -> "5 монет · замедление на 6 с";
        };
    }

    boolean far(String id) {
        return switch (id) {
            case "berry-3", "pine-2", "fox-1", "fox-2" -> false;
            default -> this!=DEFAULT && this!=RAID;
        };
    }
    int minimumCoins(String id) { return this==RAID ? 6 : far(id) ? 3 : 2; }
    int bread(String id) { return far(id) ? 4 : 2; }
    static final int FROST_COINS = 5;
    static final int FROST_SECONDS = 6;
    String zone(String id) { return this==RAID ? "Рейд · риск PvP" : far(id) ? "Дальний район" : "Ближний маршрут"; }
}

