package groundwork;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** The book carries only its key. Copies share neither terrain nor annotations. */
final class AtlasLibrary extends SavedData {
    private static final String FILE = "luckygroundwork_atlases";
    private static final Factory<AtlasLibrary> FACTORY = new Factory<>(AtlasLibrary::new, AtlasLibrary::load);
    private static final int SIZE = 128, STEP = 14, RADIUS = 48, CX = 1680, CZ = -1576;
    private static final int MAX_PAGES = 512, MAX_PINS = 32;
    private final Map<UUID,Page> pages = new HashMap<>();
    private boolean readOnly;

    static AtlasLibrary get(ServerLevel level) {
        var server = level.getServer();
        var storage = server.overworld().getDataStorage();
        var library = storage.get(FACTORY, FILE);
        if (library != null) return library;
        library = new AtlasLibrary();
        // Vanilla also returns null after a read failure. Never overwrite an unreadable library.
        if (!Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data/" + FILE + ".dat"))) {
            library.readOnly = true;
            System.err.println("FROST ATLAS failed to read " + FILE + ".dat, new books disabled");
        }
        storage.set(FILE, library);
        return library;
    }

    private record Page(byte[] terrain, ListTag pins) {
        Page snapshot() { return new Page(terrain.clone(), pins.copy()); }

        CompoundTag export() {
            var data = new CompoundTag();
            data.putByteArray("terrain", terrain.clone());
            data.put("pins", pins.copy());
            return data;
        }
    }

    static int cellX(int blockX) { return SIZE / 2 + Math.floorDiv(blockX - CX, STEP); }
    static int cellZ(int blockZ) { return SIZE / 2 + Math.floorDiv(blockZ - CZ, STEP); }

    boolean exists(UUID id) { return pages.containsKey(id); }

    // Visible spine mark. This is only a way to tell physical copies apart.
    static String stamp(UUID id) {
        return id.toString().substring(0,6).toUpperCase(java.util.Locale.ROOT);
    }

    private boolean stampTaken(UUID id) {
        String candidate = stamp(id);
        return pages.keySet().stream().anyMatch(old -> stamp(old).equals(candidate));
    }

    UUID create() { return insert(new Page(new byte[SIZE * SIZE], new ListTag())); }

    UUID duplicate(UUID id) {
        var original = pages.get(id);
        return original == null ? null : insert(original.snapshot());
    }

    private UUID insert(Page page) {
        if (readOnly || pages.size() >= MAX_PAGES) return null;
        UUID id;
        do id = UUID.randomUUID(); while (stampTaken(id));
        pages.put(id, page);
        setDirty();
        return id;
    }

    CompoundTag view(UUID id) {
        var page = pages.get(id);
        return page == null ? null : page.export();
    }

    boolean reveal(UUID id, ServerLevel level, BlockPos viewer) {
        var page = pages.get(id);
        if (page == null || level.dimension() != Level.OVERWORLD ||
                !level.getWorldBorder().isWithinBounds(viewer)) return false;
        int x0 = Math.max(0, cellX(viewer.getX() - RADIUS));
        int x1 = Math.min(SIZE - 1, cellX(viewer.getX() + RADIUS));
        int z0 = Math.max(0, cellZ(viewer.getZ() - RADIUS));
        int z1 = Math.min(SIZE - 1, cellZ(viewer.getZ() + RADIUS));
        boolean changed = false;
        for (int z = z0; z <= z1; z++) {
            int bz = CZ + (z - SIZE / 2) * STEP + STEP / 2;
            for (int x = x0; x <= x1; x++) {
                int index = z * SIZE + x;
                if (page.terrain[index] != 0) continue;
                int bx = CX + (x - SIZE / 2) * STEP + STEP / 2;
                int dx = bx - viewer.getX(), dz = bz - viewer.getZ();
                if (dx * dx + dz * dz > RADIUS * RADIUS || !level.getWorldBorder().isWithinBounds(bx, bz)) continue;
                var chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
                if (chunk == null) continue;
                // Fixed biome slice avoids reading buildings or revealing a new tower by its height.
                var biome = chunk.getNoiseBiome(QuartPos.fromBlock(bx), QuartPos.fromBlock(80), QuartPos.fromBlock(bz));
                page.terrain[index] = symbol(biome);
                changed = true;
            }
        }
        if (changed) setDirty();
        return changed;
    }

    private static byte symbol(Holder<Biome> biome) {
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) return 3;
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL)) return 4;
        if (biome.is(BiomeTags.IS_TAIGA) || biome.is(Biomes.GROVE)) return 8;
        if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_JUNGLE)) return 2;
        if (biome.is(Biomes.SNOWY_PLAINS) || biome.is(Biomes.ICE_SPIKES) || biome.is(Biomes.SNOWY_BEACH)) return 5;
        if (biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS)) return 6;
        if (biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) return 7;
        return 1;
    }

    private static boolean valid(int x, int z, int kind, String label) {
        return x >= 0 && x < SIZE && z >= 0 && z < SIZE && kind >= 0 && kind <= 5 &&
            label != null && label.length() <= 22 && label.codePoints().noneMatch(c -> switch (Character.getType(c)) {
                case Character.CONTROL, Character.FORMAT, Character.LINE_SEPARATOR,
                     Character.PARAGRAPH_SEPARATOR, Character.SURROGATE -> true;
                default -> c == '§';
            });
    }

    boolean edit(UUID id, int x, int z, int kind, String label) {
        var page = pages.get(id);
        if (page == null || !valid(x, z, kind, label)) return false;
        int index = 0;
        while (index < page.pins.size()) {
            var pin = page.pins.getCompound(index);
            if (pin.getInt("x") == x && pin.getInt("z") == z) break;
            index++;
        }
        if (kind == 0) {
            if (index == page.pins.size()) return false;
            page.pins.remove(index);
        } else {
            var pin = new CompoundTag();
            pin.putInt("x", x);
            pin.putInt("z", z);
            pin.putInt("kind", kind);
            pin.putString("label", label.strip());
            if (index < page.pins.size()) {
                if (pin.equals(page.pins.get(index))) return false;
                page.pins.set(index, pin);
            } else {
                if (index >= MAX_PINS) return false;
                page.pins.add(pin);
            }
        }
        setDirty();
        return true;
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider provider) {
        var books = new ListTag();
        pages.forEach((id, page) -> {
            var entry = page.export();
            entry.putUUID("id", id);
            books.add(entry);
        });
        root.putInt("format", 1);
        root.put("books", books);
        return root;
    }

    private static AtlasLibrary load(CompoundTag root, HolderLookup.Provider provider) {
        var library = new AtlasLibrary();
        var books = root.getList("books", Tag.TAG_COMPOUND);
        if (root.getInt("format") != 1 || books.size() > MAX_PAGES || root.get("books") != books)
            throw new IllegalStateException("Unsupported atlas library");
        for (int i = 0; i < books.size(); i++) {
            var entry = books.getCompound(i);
            UUID id = entry.getUUID("id");
            var terrain = entry.getByteArray("terrain");
            var pins = entry.getList("pins", Tag.TAG_COMPOUND);
            if (terrain.length != SIZE * SIZE || library.exists(id) || pins.size() > MAX_PINS || entry.get("pins") != pins)
                throw new IllegalStateException("Invalid atlas page");
            for (byte value : terrain)
                if (value < 0 || value > 8) throw new IllegalStateException("Invalid atlas symbol");
            var occupied = new HashSet<Integer>();
            for (int j = 0; j < pins.size(); j++) {
                var pin = pins.getCompound(j);
                int x = pin.getInt("x"), z = pin.getInt("z"), kind = pin.getInt("kind");
                if (kind == 0 || !valid(x, z, kind, pin.getString("label")) || !occupied.add(z * SIZE + x))
                    throw new IllegalStateException("Invalid atlas pin");
            }
            library.pages.put(id, new Page(terrain, pins));
        }
        return library;
    }
}
