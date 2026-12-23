package frostbases;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-side prototype values. A registered volume, vault size and active raid cap are snapshots. */
final class Rules {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final ModConfigSpec.IntValue SMALL = number("hutRadius", 5, 2, 24, "Horizontal half-width of a hut in blocks.");
    static final ModConfigSpec.IntValue LARGE = number("bunkerRadius", 10, 2, 24, "Horizontal half-width of a bunker.");
    static final ModConfigSpec.IntValue HEIGHT = number("verticalRadius", 5, 2, 16, "Blocks above and below the core.");
    static final ModConfigSpec.IntValue SPAWN = number("spawnBuffer", 24, 0, 256, "Extra buffer around shared world spawn.");
    static final ModConfigSpec.IntValue PREVIEW = number("surveySeconds", 45, 5, 120, "Private in-world boundary overlay lifetime.");
    static final ModConfigSpec.IntValue REACH = number("reach", 5, 2, 7, "Upper bound for local actions in blocks.");
    static final ModConfigSpec.IntValue SLOTS = number("vaultSlots", 9, 1, 9, "Storage slots when a new vault is installed.");
    static final ModConfigSpec.IntValue SHORT = number("guestMinutes", 5, 1, 1440, "Short pass, active campaign minutes.");
    static final ModConfigSpec.IntValue LONG = number("longGuestMinutes", 30, 1, 1440, "Long pass, active campaign minutes.");
    static final ModConfigSpec.IntValue BREACH = number("breachSeconds", 15, 1, 600, "Uninterrupted on-site work with a pick.");
    static final ModConfigSpec.IntValue MOVEMENT = number("workRadius", 1, 1, 5, "Allowed movement from the initial breach position.");
    static final ModConfigSpec.IntValue WEAR = number("pickWear", 8, 1, 256, "Durability spent when starting, even on cancellation.");
    static final ModConfigSpec.IntValue CHOICE = number("choiceSeconds", 25, 2, 300, "Time to take permitted loot after opening.");
    static final ModConfigSpec.IntValue OFFERS = number("visibleOffers", 3, 1, 6, "Maximum number of stacks revealed to a successful raider.");
    static final ModConfigSpec.IntValue CAP = number("itemsPerWindow", 2, 1, 8, "Shared item count per vault. Each pick yields ONE item.");
    static final ModConfigSpec.IntValue WINDOW = number("raidWindowMinutes", 30, 1, 1440, "Shared cap starts with first successful withdrawal.");
    static final ModConfigSpec.IntValue REPAIR = number("repairIngots", 2, 1, 32, "Iron ingots in hand to repair the controller.");
    static final ModConfigSpec.IntValue CAPACITY = number("controllerCapacity", 1600, 1, 1000000, "Core input buffer in FE.");
    static final ModConfigSpec.IntValue RATE = number("inputPerTick", 32, 1, 100000, "Total FE input per tick across all faces.");
    static { B.push("power"); }
    static final ModConfigSpec.IntValue GENERATION = number("generatorRate", 64, 1, 8192, "Maximum FE per tick, shared between all generator outlets.");
    static final ModConfigSpec.IntValue COAL = number("coalEnergy", 144000, 100, 10000000, "FE per coal or charcoal. A coal block supplies nine charges.");
    static final ModConfigSpec.IntValue STORAGE = number("batteryCapacity", 432000, 1, 2000000, "FE per battery. Reducing this limits previously stored charge.");
    static final ModConfigSpec.IntValue CHARGE = number("batteryIn", 48, 1, 8192, "Maximum FE accepted per tick across all sockets.");
    static final ModConfigSpec.IntValue DISCHARGE = number("batteryOut", 32, 1, 8192, "Maximum FE delivered per tick across all sockets.");
    static final ModConfigSpec.IntValue LINE = number("lineRate", 128, 1, 32768, "FE per tick through each cable segment or switchboard.");
    static final ModConfigSpec.IntValue LIGHT = number("lampCost", 2, 1, 8192, "FE per tick for one lit work lamp.");
    static final ModConfigSpec.IntValue GRID = number("gridSize", 512, 16, 1024, "Maximum loaded devices including cable cells per continuous circuit. Split oversized lines.");
    static { B.pop(); }
    static final ModConfigSpec SPEC = B.build();

    private static ModConfigSpec.IntValue number(String name, int value, int min, int max, String desc) {
        return B.comment("PROTOTYPE / " + desc).defineInRange(name, value, min, max);
    }
    private Rules() {}
}
