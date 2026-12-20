package groundwork;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import java.util.zip.DataFormatException;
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
    // Keep the old 14-block lattice. Adding 133 rows on every side preserves every old cell exactly.
    static final int SIZE = 394, STEP = 14;
    private static final int RADIUS = 48, CX = 1680, CZ = -1576, LEGACY = 128;
    private static final int OFFSET = (SIZE - LEGACY) / 2;
    static final int CELLS = SIZE * SIZE;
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

    /** Rectangular print area in world-aligned cells. The mask refers to the current ordered pin list. */
    record Clip(int x,int z,int span,int mask) {
        boolean valid() {
            return span>=1 && span<=SIZE && x>=0 && z>=0 && x<=SIZE-span && z<=SIZE-span;
        }
        boolean contains(int px,int pz) {
            return px>=x && px<x+span && pz>=z && pz<z+span;
        }
        boolean includes(int index,CompoundTag pin) {
            return (mask & (1<<index))!=0 && contains(pin.getInt("x"),pin.getInt("z"));
        }
    }

    private static final class Page {
        final byte[] terrain;
        final ListTag pins;
        long revision;
        // A bookmark for the buyer. It never contains the original ID, the seller or the pin mask.
        Clip bookmark;
        // Server only. Empty means the last target is visible but has not yet been reached.
        ListTag pending;
        Page(byte[] terrain,ListTag pins){this.terrain=terrain;this.pins=pins;}

        Page snapshot(Clip clip) {
            byte[] copy=new byte[CELLS];
            for(int z=clip.z;z<clip.z+clip.span;z++){
                int start=z*SIZE+clip.x;
                System.arraycopy(terrain,start,copy,start,clip.span);
            }
            ListTag selected=new ListTag();
            for(int i=0;i<pins.size();i++){
                var pin=pins.getCompound(i);
                if(clip.includes(i,pin))selected.add(pin.copy());
            }
            var page=new Page(copy,selected);
            if(clip.span<SIZE)page.bookmark=new Clip(clip.x,clip.z,clip.span,0);
            return page;
        }

        CompoundTag annotations(){
            var data=new CompoundTag();
            data.put("pins",pins.copy());
            data.putLong("revision",revision);
            if(bookmark!=null)data.putIntArray("area",new int[]{bookmark.x,bookmark.z,bookmark.span});
            if(pending!=null){
                data.putInt("stage",pins.size());
                data.putInt("stages",pins.size()+pending.size());
            }
            return data;
        }
    }

    // One bounded stream per page. Almost blank books should not cost 155 KB each on disk or on login.
    static byte[] encode(byte[] cells) {
        Deflater codec=new Deflater(Deflater.BEST_SPEED);
        try{
            codec.setInput(cells);
            codec.finish();
            byte[] out=new byte[CELLS+1024];
            int len=codec.deflate(out);
            if(!codec.finished())throw new IllegalStateException("Oversized atlas");
            return java.util.Arrays.copyOf(out,len);
        }finally{codec.end();}
    }

    static byte[] decode(byte[] packed){
        var codec=new Inflater();
        try{
            if(packed.length==0 || packed.length>CELLS+1024)throw new IllegalStateException("Invalid atlas length");
            codec.setInput(packed);
            byte[] out=new byte[CELLS];
            if(codec.inflate(out)!=CELLS || !codec.finished() || codec.getRemaining()!=0)
                throw new IllegalStateException("Incomplete atlas");
            for(byte b:out)if(b<0||b>8)throw new IllegalStateException("Unknown terrain");
            return out;
        }catch(DataFormatException bad){
            throw new IllegalStateException("Corrupt atlas",bad);
        }finally{codec.end();}
    }

    static int cellX(int blockX) { return SIZE / 2 + Math.floorDiv(blockX - CX, STEP); }
    static int cellZ(int blockZ) { return SIZE / 2 + Math.floorDiv(blockZ - CZ, STEP); }

    boolean current(UUID id,long revision) {
        var page=pages.get(id);
        return page!=null && page.revision==revision;
    }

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
        return original==null || original.pending!=null ? null : insert(original.snapshot(new Clip(0,0,SIZE,-1)));
    }

    UUID duplicate(UUID id, Clip clip, long revision) {
        var original=pages.get(id);
        if(!available(original,revision) || clip==null || !clip.valid())return null;
        return insert(original.snapshot(clip));
    }

    private static boolean available(Page page,long revision) {
        return page!=null && page.pending==null && page.revision==revision;
    }

    boolean sealed(UUID id) {
        var page=pages.get(id);
        return page!=null && page.pending!=null;
    }

    UUID seal(UUID source,Clip clip,long revision) {
        var original=pages.get(source);
        if(!available(original,revision) || clip==null || !clip.valid())return null;
        var targets=new ListTag();
        for(int i=0;i<original.pins.size();i++){
            var pin=original.pins.getCompound(i);
            if(pin.getInt("kind")==5 && clip.includes(i,pin))targets.add(pin.copy());
        }
        if(targets.size()<2)return null;
        var page=new Page(new byte[CELLS],new ListTag());
        page.pins.add(targets.remove(0));
        page.pending=targets;
        return insert(page);
    }

    boolean arrive(UUID id,int cellX,int cellZ) {
        var page=pages.get(id);
        if(page==null || page.pending==null)return false;
        var goal=page.pins.getCompound(page.pins.size()-1);
        if(goal.getInt("x")!=cellX || goal.getInt("z")!=cellZ)return false;
        if(page.pending.isEmpty())page.pending=null;
        else page.pins.add(page.pending.remove(0));
        page.revision++;
        setDirty();
        return true;
    }

    boolean merge(UUID dest,long revision,UUID source,long sourceRevision,Clip clip) {
        var to=pages.get(dest);
        var from=pages.get(source);
        if(to==from || !available(to,revision) || !available(from,sourceRevision)
                || clip==null || !clip.valid())return false;

        // Check the whole selection before copying even a single terrain cell.
        var additions=new ListTag();
        for(int i=0;i<from.pins.size();i++){
            var pin=from.pins.getCompound(i);
            if(!clip.includes(i,pin) || to.pins.contains(pin))continue;
            if(to.pins.size()+additions.size()>=MAX_PINS)return false;
            for(int j=0;j<to.pins.size();j++){
                var existing=to.pins.getCompound(j);
                if(existing.getInt("x")==pin.getInt("x") && existing.getInt("z")==pin.getInt("z"))
                    return false;
            }
            additions.add(pin.copy());
        }
        boolean changed=!additions.isEmpty();
        for(int z=clip.z;z<clip.z+clip.span;z++){
            int start=z*SIZE+clip.x;
            for(int i=start;i<start+clip.span;i++){
                if(to.terrain[i]!=0 || from.terrain[i]==0)continue;
                to.terrain[i]=from.terrain[i];
                changed=true;
            }
        }
        if(!changed)return false;
        to.pins.addAll(additions);
        to.revision++;
        setDirty();
        return true;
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
        if(page==null)return null;
        var data=page.annotations();
        data.putByteArray("terrain",page.terrain.clone());
        return data;
    }

    CompoundTag packet(UUID id,boolean includeMap){
        var page=pages.get(id);
        if(page==null)return null;
        var data=page.annotations();
        if(includeMap)data.putByteArray("chart",encode(page.terrain));
        return data;
    }

    boolean reveal(UUID id, ServerLevel level, BlockPos viewer) {
        var page = pages.get(id);
        if (page == null || level.dimension() != Level.OVERWORLD ||
                !level.getWorldBorder().isWithinBounds(viewer)) return false;
        int x0 = Math.max(0, cellX(viewer.getX() - RADIUS));
        int x1 = Math.min(SIZE - 1, cellX(viewer.getX() + RADIUS));
        int z0 = Math.max(0, cellZ(viewer.getZ() - RADIUS));
        int z1 = Math.min(SIZE - 1, cellZ(viewer.getZ() + RADIUS));
        // Partial cells along the actual border must sample inside the playable world.
        var border=level.getWorldBorder();
        int west=(int)Math.ceil(border.getMinX()),east=(int)Math.ceil(border.getMaxX())-1;
        int north=(int)Math.ceil(border.getMinZ()),south=(int)Math.ceil(border.getMaxZ())-1;
        if(west>east || north>south)return false;
        boolean changed = false;
        for (int z = z0; z <= z1; z++) {
            int bz = sample(CZ,z,north,south);
            if(bz==Integer.MIN_VALUE)continue;
            for (int x = x0; x <= x1; x++) {
                int index = z * SIZE + x;
                int bx = sample(CX,x,west,east);
                if(bx==Integer.MIN_VALUE)continue;
                int dx = bx - viewer.getX(), dz = bz - viewer.getZ();
                if (dx * dx + dz * dz > RADIUS * RADIUS || !level.getWorldBorder().isWithinBounds(bx, bz)) continue;
                var chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
                if (chunk == null) continue;
                // Fixed biome slice avoids reading buildings or revealing a new tower by its height.
                var biome = chunk.getNoiseBiome(QuartPos.fromBlock(bx), QuartPos.fromBlock(80), QuartPos.fromBlock(bz));
                byte value=symbol(biome);
                if(page.terrain[index]==value)continue;
                page.terrain[index] = value;
                changed = true;
            }
        }
        if (changed) { page.revision++; setDirty(); }
        return changed;
    }

    static int sample(int origin,int cell,int min,int max) {
        int start=origin+(cell-SIZE/2)*STEP;
        return start>max || start+STEP<=min ? Integer.MIN_VALUE : Math.clamp(start+STEP/2,min,max);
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
        if (page == null || page.pending != null || !valid(x, z, kind, label)) return false;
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
        page.revision++;
        setDirty();
        return true;
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider provider) {
        var books = new ListTag();
        pages.forEach((id, page) -> {
            var entry = page.annotations();
            entry.putByteArray("chart",encode(page.terrain));
            if(page.pending!=null)entry.put("pending",page.pending.copy());
            entry.putUUID("id", id);
            books.add(entry);
        });
        // Old readers must fail closed instead of silently dropping unopened targets on save.
        root.putInt("format",pages.values().stream().anyMatch(page->page.pending!=null)?3:2);
        root.put("books", books);
        return root;
    }

    private static AtlasLibrary load(CompoundTag root, HolderLookup.Provider provider) {
        var library = new AtlasLibrary();
        var books = root.getList("books", Tag.TAG_COMPOUND);
        int format=root.getInt("format");
        if (format<1 || format>3 || books.size() > MAX_PAGES || root.get("books") != books)
            throw new IllegalStateException("Unsupported atlas library");
        boolean hasRoutes=false;
        for (int i = 0; i < books.size(); i++) {
            var entry = books.getCompound(i);
            if(!entry.hasUUID("id"))throw new IllegalStateException("Missing atlas ID");
            UUID id = entry.getUUID("id");
            byte[] terrain;
            if(format==1){
                var old=entry.getByteArray("terrain");
                if(old.length!=LEGACY*LEGACY)throw new IllegalStateException("Invalid old atlas");
                terrain=new byte[CELLS];
                for(int z=0;z<LEGACY;z++)
                    System.arraycopy(old,z*LEGACY,terrain,(z+OFFSET)*SIZE+OFFSET,LEGACY);
            }else terrain=decode(entry.getByteArray("chart"));
            var pins = entry.getList("pins", Tag.TAG_COMPOUND);
            if (terrain.length != SIZE * SIZE || library.exists(id) || pins.size() > MAX_PINS || entry.get("pins") != pins)
                throw new IllegalStateException("Invalid atlas page");
            for (byte value : terrain)
                if (value < 0 || value > 8) throw new IllegalStateException("Invalid atlas symbol");
            pins=pins.copy();
            int visible=pins.size();
            boolean route=entry.contains("pending") || entry.contains("stage") || entry.contains("stages");
            if(route){
                var queue=entry.getList("pending",Tag.TAG_COMPOUND);
                int count=visible+queue.size();
                if(format!=3 || entry.get("pending")!=queue || visible==0 || count<2 || count>MAX_PINS
                        || !entry.contains("stage",Tag.TAG_INT) || entry.getInt("stage")!=visible
                        || !entry.contains("stages",Tag.TAG_INT) || entry.getInt("stages")!=count
                        || entry.contains("area"))throw new IllegalStateException("Invalid atlas route");
                hasRoutes=true;
                pins.addAll(queue.copy());
            }
            var occupied = new HashSet<Integer>();
            for (int j = 0; j < pins.size(); j++) {
                var pin = pins.getCompound(j);
                int x = pin.getInt("x"), z = pin.getInt("z"), kind = pin.getInt("kind");
                if(pin.size()!=4 || !pin.contains("x",Tag.TAG_INT)||!pin.contains("z",Tag.TAG_INT)||!pin.contains("kind",Tag.TAG_INT)
                    ||!pin.contains("label",Tag.TAG_STRING))throw new IllegalStateException("Missing pin data");
                if(format==1){
                    if(x<0 || z<0 || x>=LEGACY || z>=LEGACY)throw new IllegalStateException("Invalid old pin");
                    x+=OFFSET; z+=OFFSET; pin.putInt("x",x); pin.putInt("z",z);
                }
                if (kind == 0 || (route && kind!=5) || !valid(x, z, kind, pin.getString("label")) || !occupied.add(z * SIZE + x))
                    throw new IllegalStateException("Invalid atlas pin");
            }
            var page=new Page(terrain,pins);
            if(route){
                page.pending=new ListTag();
                while(pins.size()>visible)page.pending.add(pins.remove(visible));
            }
            if(format>=2 && entry.contains("area")){
                int[] a=entry.getIntArray("area");
                if(a.length!=3)throw new IllegalStateException("Invalid atlas bookmark");
                page.bookmark=new Clip(a[0],a[1],a[2],0);
                if(!page.bookmark.valid())throw new IllegalStateException("Invalid atlas area");
            }
            page.revision=entry.getLong("revision");
            if(format>=2 && (!entry.contains("revision",Tag.TAG_LONG) || page.revision<0
                    || page.revision==Long.MAX_VALUE || (route && page.revision<visible-1)))
                throw new IllegalStateException("Invalid atlas revision");
            library.pages.put(id,page);
        }
        if(format==3 && !hasRoutes)throw new IllegalStateException("Missing atlas routes");
        if(format==1)library.setDirty();
        return library;
    }
}
