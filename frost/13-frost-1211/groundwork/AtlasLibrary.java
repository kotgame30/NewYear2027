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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.FluidTags;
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
    static final int NOTE_LIMIT = 96;
    static final int FOLIO_RADIUS = AtlasFolio.RADIUS, ROOM_LABEL_LIMIT = AtlasFolio.LABEL_LIMIT;
    static final int PRINT_PLAIN = 0, PRINT_CLUES = 1, PRINT_ALL = 2, PRINT_SEEN = 3;

    static boolean validPrintMode(int mode){return mode>=PRINT_PLAIN && mode<=PRINT_SEEN;}
    private static final String[] NOTE_FIELDS = {"seen","guess","answer"};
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
        byte[] relief; // Zero means no measured relief, never a guess.
        final ListTag pins;
        long revision;
        // A bookmark for the buyer. It never contains the original ID, the seller or the pin mask.
        Clip bookmark;
        // Server only. Empty means the last target is visible but has not yet been reached.
        ListTag pending;
        Page(byte[] terrain,ListTag pins){this.terrain=terrain;this.pins=pins;}

        Page snapshot(Clip clip,int noteMode,boolean includeFolios) {
            byte[] copy=new byte[CELLS];
            byte[] heightCopy=relief==null?null:new byte[CELLS];
            for(int z=clip.z;z<clip.z+clip.span;z++){
                int start=z*SIZE+clip.x;
                System.arraycopy(terrain,start,copy,start,clip.span);
                if(heightCopy!=null)System.arraycopy(relief,start,heightCopy,start,clip.span);
            }
            ListTag selected=new ListTag();
            for(int i=0;i<pins.size();i++){
                var pin=pins.getCompound(i);
                if(clip.includes(i,pin))selected.add(printPin(pin,noteMode,includeFolios));
            }
            if(noteMode!=PRINT_PLAIN){
                var visible=new HashSet<Integer>();
                for(int i=0;i<selected.size();i++)visible.add(pinKey(selected.getCompound(i)));
                for(int i=0;i<selected.size();i++){
                    var pin=selected.getCompound(i);
                    if(pin.contains("ref") && !visible.contains(pin.getInt("ref")))pin.remove("ref");
                }
            }
            var page=new Page(copy,selected);
            page.relief=heightCopy;
            if(clip.span<SIZE)page.bookmark=new Clip(clip.x,clip.z,clip.span,0);
            return page;
        }

        CompoundTag annotations(){return annotations(false);}

        CompoundTag annotations(boolean persist){
            var data=new CompoundTag();
            var published=pins.copy();
            if(!persist)for(var value:published){
                var pin=(CompoundTag)value;
                if(pin.contains("folio",Tag.TAG_COMPOUND))pin.getCompound("folio").remove("oy");
            }
            data.put("pins",published);
            data.putLong("revision",revision);
            if(bookmark!=null)data.putIntArray("area",new int[]{bookmark.x,bookmark.z,bookmark.span});
            if(pending!=null){
                data.putInt("stage",pins.size());
                data.putInt("stages",pins.size()+pending.size());
            }
            return data;
        }
    }

    /** A note belongs to its physical page, and can leave it only by an explicit print. */
    private static CompoundTag printPin(CompoundTag pin,int noteMode) {
        return printPin(pin,noteMode,false);
    }

    private static CompoundTag printPin(CompoundTag pin,int noteMode,boolean includeFolios) {
        var copy=pin.copy();
        if(noteMode==PRINT_PLAIN){
            copy.remove("seen");
            copy.remove("ref");
        }
        if(!includeFolios)copy.remove("folio");
        else if(copy.contains("folio",Tag.TAG_COMPOUND))AtlasFolio.filter(copy.getCompound("folio"),noteMode);
        if(noteMode!=PRINT_CLUES && noteMode!=PRINT_ALL)copy.remove("guess");
        if(noteMode!=PRINT_ALL)copy.remove("answer");
        return copy;
    }

    private static int pinKey(CompoundTag pin) {
        return pin.getInt("z")*SIZE+pin.getInt("x");
    }

    private static boolean hasNotes(ListTag pins) {
        for(int i=0;i<pins.size();i++){
            var pin=pins.getCompound(i);
            if(pin.contains("ref"))return true;
            for(String field:NOTE_FIELDS)if(pin.contains(field))return true;
        }
        return false;
    }

    private static int folios(ListTag pins){
        int count=0;
        for(var value:pins)if(((CompoundTag)value).contains("folio"))count++;
        return count;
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

    static byte[] decode(byte[] packed){return decodeLayer(packed,8);}

    static byte[] decodeRelief(byte[] packed){return decodeLayer(packed,193);}

    private static byte[] decodeLayer(byte[] packed,int max){
        var codec=new Inflater();
        try{
            if(packed.length==0 || packed.length>CELLS+1024)throw new IllegalStateException("Invalid atlas length");
            codec.setInput(packed);
            byte[] out=new byte[CELLS];
            if(codec.inflate(out)!=CELLS || !codec.finished() || codec.getRemaining()!=0)
                throw new IllegalStateException("Incomplete atlas");
            for(byte b:out)if(Byte.toUnsignedInt(b)>max)throw new IllegalStateException("Unknown atlas sample");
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

    /** Invalidate exactly this physical page; printed copies have different keys. */
    boolean destroy(UUID id) {
        if(readOnly || id==null || pages.remove(id)==null)return false;
        setDirty();
        return true;
    }

    // Visible spine mark. This is only a way to tell physical copies apart.
    static String stamp(UUID id) {
        return id.toString().substring(0,6).toUpperCase(java.util.Locale.ROOT);
    }

    private boolean stampTaken(UUID id) {
        String candidate = stamp(id);
        return pages.keySet().stream().anyMatch(old -> stamp(old).equals(candidate));
    }

    UUID create() { return insert(new Page(new byte[SIZE * SIZE], new ListTag())); }

    enum CopyIssue { NONE, UNAVAILABLE, SEALED, AREA, STALE, PATH, STORAGE }

    CopyIssue copyIssue(UUID id,Clip clip,long revision,boolean seal){
        var page=pages.get(id);
        if(page==null || readOnly)return CopyIssue.UNAVAILABLE;
        if(page.pending!=null)return CopyIssue.SEALED;
        if(clip!=null){
            if(!clip.valid())return CopyIssue.AREA;
            if(page.revision!=revision)return CopyIssue.STALE;
            if(seal){
                int selected=0;
                for(int i=0;i<page.pins.size();i++){
                    var pin=page.pins.getCompound(i);
                    if(pin.getInt("kind")==5 && clip.includes(i,pin))selected++;
                }
                if(selected<2)return CopyIssue.PATH;
            }
        }else if(seal)return CopyIssue.AREA;
        return pages.size()>=MAX_PAGES?CopyIssue.STORAGE:CopyIssue.NONE;
    }

    UUID duplicate(UUID id) {
        var original = pages.get(id);
        return original==null || original.pending!=null ? null
            : insert(original.snapshot(new Clip(0,0,SIZE,-1),PRINT_PLAIN,false));
    }

    UUID duplicate(UUID id, Clip clip, long revision) {
        return duplicate(id,clip,revision,PRINT_PLAIN);
    }

    UUID duplicate(UUID id, Clip clip, long revision, boolean includeNotes) {
        return duplicate(id,clip,revision,includeNotes?PRINT_ALL:PRINT_PLAIN);
    }

    UUID duplicate(UUID id, Clip clip, long revision, int noteMode) {
        return duplicate(id,clip,revision,noteMode,noteMode!=PRINT_PLAIN);
    }

    UUID duplicate(UUID id, Clip clip, long revision, int noteMode,boolean includeFolios) {
        var original=pages.get(id);
        if(!available(original,revision) || clip==null || !clip.valid()
                || !validPrintMode(noteMode))return null;
        return insert(original.snapshot(clip,noteMode,includeFolios));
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
            if(pin.getInt("kind")==5 && clip.includes(i,pin))targets.add(printPin(pin,PRINT_PLAIN));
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
            if(!clip.includes(i,pin))continue;
            var printed=printPin(pin,PRINT_PLAIN);
            boolean present=false;
            for(int j=0;j<to.pins.size();j++){
                var existing=to.pins.getCompound(j);
                if(existing.getInt("x")!=pin.getInt("x") || existing.getInt("z")!=pin.getInt("z"))continue;
                // The receiver's own observations are never overwritten by a chart trace.
                if(!printPin(existing,PRINT_PLAIN).equals(printed))return false;
                present=true;
                break;
            }
            if(present)continue;
            if(to.pins.size()+additions.size()>=MAX_PINS)return false;
            additions.add(printed);
        }
        boolean changed=!additions.isEmpty();
        for(int z=clip.z;z<clip.z+clip.span;z++){
            int start=z*SIZE+clip.x;
            for(int i=start;i<start+clip.span;i++){
                if(from.terrain[i]==0)continue;
                if(to.terrain[i]==0){to.terrain[i]=from.terrain[i];changed=true;}
                if(from.relief!=null && from.relief[i]!=0 && (to.relief==null || to.relief[i]==0)
                        && to.terrain[i]==from.terrain[i]){
                    if(to.relief==null)to.relief=new byte[CELLS];
                    to.relief[i]=from.relief[i];changed=true;
                }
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
        if(page.relief!=null)data.putByteArray("heightRaw",page.relief.clone());
        return data;
    }

    CompoundTag packet(UUID id,boolean includeMap){
        var page=pages.get(id);
        if(page==null)return null;
        var data=page.annotations();
        if(includeMap){
            data.putByteArray("chart",encode(page.terrain));
            if(page.relief!=null)data.putByteArray("relief",encode(page.relief));
        }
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
        int budget=40; // Bound noise work, even if a player teleports into a blank sheet.
        var chunkSource=level.getChunkSource();
        var generator=chunkSource.getGenerator();
        var randomState=chunkSource.randomState();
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
                if(page.relief!=null && page.relief[index]!=0 || budget<=0)continue;
                // Sample the original world-generation surface; player roofs and tower heights never enter the book.
                int generated=generator.getBaseHeight(bx,bz,Heightmap.Types.OCEAN_FLOOR_WG,level,randomState);
                var biome = chunk.getNoiseBiome(QuartPos.fromBlock(bx),QuartPos.fromBlock(80),QuartPos.fromBlock(bz));
                byte value=symbol(biome);
                if(generated<=level.getSeaLevel()+1 && generated>=level.getSeaLevel()-12){
                    var top=chunk.getBlockState(new BlockPos(bx,level.getSeaLevel(),bz));
                    if(top.is(Blocks.ICE) || top.is(Blocks.FROSTED_ICE))value=9;
                    else if(top.getFluidState().is(FluidTags.WATER) && value!=9)value=3;
                }
                if(page.relief==null)page.relief=new byte[CELLS];
                page.relief[index]=(byte)(1+Math.clamp((generated+64)/2,0,192));
                page.terrain[index]=value;
                budget--;
                changed=true;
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
        if (biome.is(Biomes.FROZEN_RIVER) || biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN))return 9;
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
        return x >= 0 && x < SIZE && z >= 0 && z < SIZE && kind >= 0 && kind <= 5 && validText(label,22);
    }

    static boolean validText(String text,int limit) {
        return text!=null && text.length()<=limit && text.codePoints().noneMatch(c -> switch (Character.getType(c)) {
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
            int erased=z*SIZE+x;
            for(int i=0;i<page.pins.size();i++){
                var pin=page.pins.getCompound(i);
                if(pin.contains("ref") && pin.getInt("ref")==erased)pin.remove("ref");
            }
        } else {
            var pin = new CompoundTag();
            pin.putInt("x", x);
            pin.putInt("z", z);
            pin.putInt("kind", kind);
            pin.putString("label", label.strip());
            if (index < page.pins.size()) {
                var old=page.pins.getCompound(index);
                for(String field:NOTE_FIELDS)if(old.contains(field))pin.putString(field,old.getString(field));
                if(old.contains("ref"))pin.putInt("ref",old.getInt("ref"));
                if(old.contains("folio",Tag.TAG_COMPOUND))pin.put("folio",old.getCompound("folio").copy());
                if (pin.equals(old)) return false;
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

    boolean annotate(UUID id,long revision,int x,int z,String seen,String guess,String answer) {
        return updateNotes(id,revision,x,z,seen,guess,answer,null);
    }

    boolean annotate(UUID id,long revision,int x,int z,String seen,String guess,String answer,int ref) {
        return updateNotes(id,revision,x,z,seen,guess,answer,ref);
    }

    /** Move saved text into a separate physical leaf. The original pin remains on its chart. */
    CompoundTag detach(UUID id,long revision,int x,int z){
        var page=pages.get(id);
        if(readOnly || !available(page,revision) || !valid(x,z,0,""))return null;
        for(int i=0;i<page.pins.size();i++){
            var pin=page.pins.getCompound(i);
            if(pin.getInt("x")!=x || pin.getInt("z")!=z)continue;
            var leaf=new CompoundTag();
            for(String field:NOTE_FIELDS)if(pin.contains(field))leaf.putString(field,pin.getString(field));
            if(leaf.isEmpty())return null;
            leaf.putString("label",pin.getString("label"));
            if(!updateNotes(id,revision,x,z,"","","",-1))return null;
            return leaf;
        }
        return null;
    }

    /** Null leaves a link untouched; -1 clears it; all other values must name a different pin. */
    private boolean updateNotes(UUID id,long revision,int x,int z,String seen,String guess,String answer,Integer ref) {
        var page=pages.get(id);
        if(!available(page,revision) || !valid(x,z,0,"") || !validText(seen,NOTE_LIMIT)
                || !validText(guess,NOTE_LIMIT) || !validText(answer,NOTE_LIMIT))return false;
        if(ref!=null){
            if(ref<-1 || ref>=CELLS || ref==z*SIZE+x)return false;
            if(ref>=0){
                boolean present=false;
                for(int i=0;i<page.pins.size();i++)
                    if(pinKey(page.pins.getCompound(i))==ref){present=true;break;}
                if(!present)return false;
            }
        }
        String[] inputs={seen.strip(),guess.strip(),answer.strip()};
        for(int i=0;i<page.pins.size();i++){
            var previous=page.pins.getCompound(i);
            if(previous.getInt("x")!=x || previous.getInt("z")!=z)continue;
            var edited=previous.copy();
            for(int n=0;n<NOTE_FIELDS.length;n++){
                String field=NOTE_FIELDS[n], value=inputs[n];
                if(value.isEmpty())edited.remove(field);
                else edited.putString(field,value);
            }
            if(ref!=null){
                if(ref<0)edited.remove("ref");
                else edited.putInt("ref",ref);
            }
            if(edited.equals(previous))return false;
            page.pins.set(i,edited);
            page.revision++;
            setDirty();
            return true;
        }
        return false;
    }

    record RoomResult(boolean changed,String status,int u,int v,int floor) {
        private static RoomResult fail(String status){return new RoomResult(false,status,0,0,0);}
        private static RoomResult at(boolean changed,String status,AtlasFolio.Cell cell){
            return new RoomResult(changed,status,cell.u(),cell.v(),cell.floor());
        }
    }

    record RoomLocation(int[] cell,String status) {}

    private static int folioX(int ax){return CX+(ax-SIZE/2)*STEP+STEP/2;}
    private static int folioZ(int az){return CZ+(az-SIZE/2)*STEP+STEP/2;}
    private static AtlasFolio.Cell folioPosition(int ax,int az,int oy,int bx,int by,int bz){
        return AtlasFolio.locate(folioX(ax),folioZ(az),oy,bx,by,bz);
    }

    boolean canSurvey(UUID id,long revision,int ax,int az,int bx,int by,int bz){
        var page=pages.get(id);
        if(readOnly || page==null || page.pending!=null || revision>=0 && page.revision!=revision
                || !AtlasFolio.validHeight(by))return false;
        var pin=anchor(page,ax,az);
        if(pin==null)return false;
        if(!pin.contains("folio",Tag.TAG_COMPOUND))
            return folios(page.pins)<AtlasFolio.MAX_FOLIOS
                && Math.abs((long)bx-folioX(ax))<=14 && Math.abs((long)bz-folioZ(az))<=14;
        return folioPosition(ax,az,pin.getCompound("folio").getInt("oy"),bx,by,bz)!=null;
    }

    int addSurvey(UUID id,int ax,int az,int bx,int by,int bz,int[] coords,int length){
        if(!canSurvey(id,-1,ax,az,bx,by,bz) || length<0 || length>coords.length || length%2!=0
                || length>2*(AtlasSurvey.RADIUS*2+1)*(AtlasSurvey.RADIUS*2+1))return 0;
        var page=pages.get(id);
        var pin=anchor(page,ax,az);
        var folio=pin.contains("folio",Tag.TAG_COMPOUND)?pin.getCompound("folio"):AtlasFolio.create(by);
        int floor=Math.floorDiv(by-folio.getInt("oy"),AtlasFolio.FLOOR_STEP);
        int[] previous=folio.getIntArray(AtlasSurvey.KEY),points=new int[length/2];
        for(int i=0;i<points.length;i++){
            int x=coords[2*i],z=coords[2*i+1];
            long dx=(long)x-bx,dz=(long)z-bz;
            points[i]=(Math.abs(dx)<=AtlasSurvey.RADIUS && Math.abs(dz)<=AtlasSurvey.RADIUS
                && dx*dx+dz*dz<=AtlasSurvey.RADIUS*AtlasSurvey.RADIUS)
                ?AtlasSurvey.point((long)x-folioX(ax),(long)z-folioZ(az),floor):-1;
        }
        int[] next=AtlasSurvey.merge(previous,points);
        if(next!=previous){
            folio.putIntArray(AtlasSurvey.KEY,next);
            pin.put("folio",folio);
            page.revision++;
            setDirty();
        }
        return next.length;
    }

    /** The holder's current relative cursor only. Nothing new is recorded in the physical book. */
    RoomLocation locateInFolio(UUID id,long revision,int ax,int az,int bx,int by,int bz){
        var page=pages.get(id);
        if(!available(page,revision))return new RoomLocation(null,"Лист изменился. Открой схему заново.");
        var pin=anchor(page,ax,az);
        if(pin==null || !pin.contains("folio",Tag.TAG_COMPOUND))
            return new RoomLocation(null,"Сначала отметь первое место на схеме.");
        var folio=pin.getCompound("folio");
        var cell=folioPosition(ax,az,folio.getInt("oy"),bx,by,bz);
        if(cell==null)return new RoomLocation(null,"Ты за пределами схемы.");
        boolean known=AtlasFolio.roomIndex(AtlasFolio.rooms(folio),cell)>=0;
        return new RoomLocation(cell.coordinates(),known?"Твоё положение отмечено крестиком."
            :"Крестик показывает тебя. Клетка ещё не записана.");
    }

    /** Exact relative player pixel, returned only on explicit locate; never stored or copied. */
    int pixelInFolio(UUID id,long revision,int ax,int az,int bx,int by,int bz){
        var page=pages.get(id);
        if(!available(page,revision))return -1;
        var pin=anchor(page,ax,az);
        if(pin==null || !pin.contains("folio",Tag.TAG_COMPOUND))return -1;
        var cell=folioPosition(ax,az,pin.getCompound("folio").getInt("oy"),bx,by,bz);
        return cell==null?-1:AtlasSurvey.point((long)bx-folioX(ax),(long)bz-folioZ(az),cell.floor());
    }

    private static CompoundTag anchor(Page page,int x,int z){
        if(!valid(x,z,0,""))return null;
        int key=z*SIZE+x;
        for(var value:page.pins){
            var pin=(CompoundTag)value;
            if(pinKey(pin)==key)return pin;
        }
        return null;
    }

    RoomResult captureRoom(UUID id,long revision,int ax,int az,int bx,int by,int bz){
        return captureRoom(id,revision,ax,az,bx,by,bz,1,"","","","");
    }

    RoomResult captureRoom(UUID id,long revision,int ax,int az,int bx,int by,int bz,int kind,
                           String label,String seen,String guess,String answer){
        if(!AtlasFolio.validRoomData(kind,label,seen,guess,answer))
            return RoomResult.fail("Проверь тип, длину и символы записи.");
        var page=pages.get(id);
        if(readOnly || !available(page,revision))return RoomResult.fail("Лист изменился. Повтори запись.");
        var pin=anchor(page,ax,az);
        if(pin==null)return RoomResult.fail("Сначала сохрани опорную метку входа.");
        if(!AtlasFolio.validHeight(by))return RoomResult.fail("Эту высоту нельзя занести в схему.");
        boolean fresh=!pin.contains("folio",Tag.TAG_COMPOUND);
        var folio=fresh?AtlasFolio.create(by):pin.getCompound("folio");
        var cell=folioPosition(ax,az,folio.getInt("oy"),bx,by,bz);
        if(cell==null)return RoomResult.fail("Ты слишком далеко от опорной метки или этажа схемы.");
        if(fresh && folios(page.pins)>=AtlasFolio.MAX_FOLIOS)
            return RoomResult.at(false,"В этой книге уже восемь схем.",cell);
        var rooms=AtlasFolio.rooms(folio);
        if(AtlasFolio.roomIndex(rooms,cell)>=0)return RoomResult.at(false,"Эта клетка уже нанесена.",cell);
        if(rooms.size()>=AtlasFolio.MAX_ROOMS)return RoomResult.at(false,"Схема заполнена: до 24 клеток.",cell);
        rooms.add(AtlasFolio.room(cell,kind,label,seen,guess,answer));
        if(fresh)pin.put("folio",folio);
        page.revision++;
        setDirty();
        return RoomResult.at(true,"Отмечено текущее место.",cell);
    }

    RoomResult editRoom(UUID id,long revision,int ax,int az,int u,int v,int floor,int kind,
                        String label,String seen,String guess,String answer,boolean delete){
        var page=pages.get(id);
        if(readOnly || !available(page,revision))return RoomResult.fail("Лист изменился. Повтори запись.");
        var pin=anchor(page,ax,az);
        var cell=new AtlasFolio.Cell(u,v,floor);
        if(pin==null || !pin.contains("folio",Tag.TAG_COMPOUND) || !cell.valid())
            return RoomResult.fail("На этой схеме нет такой клетки.");
        var rooms=AtlasFolio.rooms(pin.getCompound("folio"));
        int index=AtlasFolio.roomIndex(rooms,cell);
        if(index<0)return RoomResult.at(false,"Нельзя править ещё не посещённую клетку.",cell);
        if(delete){
            rooms.remove(index);
            for(var value:rooms){
                var room=(CompoundTag)value;
                if(cell.equals(AtlasFolio.Cell.target(room)))room.remove("to");
            }
            if(rooms.isEmpty() && !pin.getCompound("folio").contains(AtlasSurvey.KEY))pin.remove("folio");
        }else{
            if(!AtlasFolio.validRoomData(kind,label,seen,guess,answer))
                return RoomResult.at(false,"Проверь длину и символы записи.",cell);
            var edited=AtlasFolio.room(cell,kind,label,seen,guess,answer);
            var previous=rooms.getCompound(index);
            if(previous.contains("to",Tag.TAG_INT_ARRAY))edited.putIntArray("to",previous.getIntArray("to").clone());
            if(edited.equals(previous))return RoomResult.at(false,"Ничего не изменилось.",cell);
            rooms.set(index,edited);
        }
        page.revision++;
        setDirty();
        return RoomResult.at(true,delete?"Клетка удалена из схемы.":"Запись комнаты сохранена.",cell);
    }

    /** Move the handwritten room text out of one recorded room; keep its map and corridors. */
    CompoundTag detachRoom(UUID id,long revision,int ax,int az,int u,int v,int floor){
        var page=pages.get(id);
        var cell=new AtlasFolio.Cell(u,v,floor);
        if(readOnly || !available(page,revision) || !cell.valid())return null;
        var pin=anchor(page,ax,az);
        if(pin==null || !pin.contains("folio",Tag.TAG_COMPOUND))return null;
        var rooms=AtlasFolio.rooms(pin.getCompound("folio"));
        int i=AtlasFolio.roomIndex(rooms,cell);
        if(i<0)return null;
        var room=rooms.getCompound(i);
        var leaf=new CompoundTag();
        for(String field:NOTE_FIELDS)if(room.contains(field,Tag.TAG_STRING))leaf.putString(field,room.getString(field));
        if(leaf.isEmpty())return null;
        leaf.putString("label",room.getString("label"));
        for(String field:NOTE_FIELDS)room.remove(field);
        page.revision++;
        setDirty();
        return leaf;
    }

    RoomResult linkRoom(UUID id,long revision,int ax,int az,int su,int sv,int sf,int tu,int tv,int tf,boolean clear){
        var page=pages.get(id);
        if(readOnly || !available(page,revision))return RoomResult.fail("Лист изменился. Повтори запись.");
        var pin=anchor(page,ax,az);
        var source=new AtlasFolio.Cell(su,sv,sf);
        if(pin==null || !pin.contains("folio",Tag.TAG_COMPOUND) || !source.valid())
            return RoomResult.fail("На этой схеме нет такой клетки.");
        var rooms=AtlasFolio.rooms(pin.getCompound("folio"));
        int i=AtlasFolio.roomIndex(rooms,source);
        if(i<0)return RoomResult.at(false,"Сначала отметь исходную клетку.",source);
        var from=rooms.getCompound(i);
        if(clear){
            if(!from.contains("to"))return RoomResult.at(false,"Тут нет записанного перехода.",source);
            from.remove("to");
        }else{
            var target=new AtlasFolio.Cell(tu,tv,tf);
            if(!target.valid() || source.equals(target) || AtlasFolio.roomIndex(rooms,target)<0)
                return RoomResult.at(false,"Переход ведёт только в другую отмеченную клетку.",source);
            if(target.equals(AtlasFolio.Cell.target(from)))return RoomResult.at(false,"Такой переход уже записан.",source);
            from.putIntArray("to",target.coordinates());
        }
        page.revision++;
        setDirty();
        return RoomResult.at(true,clear?"Переход удалён.":"Переход нанесён на схему.",source);
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider provider) {
        var books = new ListTag();
        pages.forEach((id, page) -> {
            var entry = page.annotations(true);
            entry.putByteArray("chart",encode(page.terrain));
            if(page.relief!=null)entry.putByteArray("relief",encode(page.relief));
            if(page.pending!=null)entry.put("pending",page.pending.copy());
            entry.putUUID("id", id);
            books.add(entry);
        });
        // Old readers must fail closed instead of dropping routes, notes or folios on save.
        int format=2;
        for(var page:pages.values()){
            if(folios(page.pins)>0){
                format=Math.max(format,5);
                for(var spot:page.pins)
                    if(((CompoundTag)spot).getCompound("folio").contains(AtlasSurvey.KEY))format=6;
                if(format==6)break;
            }
            if(hasNotes(page.pins))format=Math.max(format,4);
            if(page.pending!=null)format=Math.max(format,3);
        }
        if(pages.values().stream().anyMatch(page->page.relief!=null))format=7;
        // Preserve the v7 write format unless a surveyed book contains the new ice symbol.
        boolean ice=false;
        for(var page:pages.values()){
            for(byte symbol:page.terrain)if(symbol==9){ice=true;break;}
            if(ice)break;
        }
        root.putInt("format",ice?8:format);
        root.put("books", books);
        return root;
    }

    private static AtlasLibrary load(CompoundTag root, HolderLookup.Provider provider) {
        var library = new AtlasLibrary();
        var books = root.getList("books", Tag.TAG_COMPOUND);
        int format=root.getInt("format");
        if (format<1 || format>8 || !root.contains("format",Tag.TAG_INT)
                || books.size() > MAX_PAGES || root.get("books") != books)
            throw new IllegalStateException("Unsupported atlas library");
        boolean hasRoutes=false, hasNotes=false, hasFolios=false, hasSurvey=false;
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
                if (value < 0 || value > (format>=8?9:8)) throw new IllegalStateException("Invalid atlas symbol");
            pins=pins.copy();
            int visible=pins.size();
            boolean route=entry.contains("pending") || entry.contains("stage") || entry.contains("stages");
            if(route){
                var queue=entry.getList("pending",Tag.TAG_COMPOUND);
                int count=visible+queue.size();
                if(format<3 || entry.get("pending")!=queue || visible==0 || count<2 || count>MAX_PINS
                        || !entry.contains("stage",Tag.TAG_INT) || entry.getInt("stage")!=visible
                        || !entry.contains("stages",Tag.TAG_INT) || entry.getInt("stages")!=count
                        || entry.contains("area"))throw new IllegalStateException("Invalid atlas route");
                hasRoutes=true;
                pins.addAll(queue.copy());
            }
            var occupied = new HashSet<Integer>();
            int folioCount=0;
            for (int j = 0; j < pins.size(); j++) {
                var pin = pins.getCompound(j);
                int x = pin.getInt("x"), z = pin.getInt("z"), kind = pin.getInt("kind");
                int fields=4;
                for(String field:NOTE_FIELDS){
                    if(!pin.contains(field))continue;
                    String value=pin.getString(field);
                    if(format<4 || route || !pin.contains(field,Tag.TAG_STRING)
                            || value.isEmpty() || !value.equals(value.strip()) || !validText(value,NOTE_LIMIT))
                        throw new IllegalStateException("Invalid atlas note");
                    fields++;
                    hasNotes=true;
                }
                if(pin.contains("ref")){
                    int ref=pin.getInt("ref");
                    if(format<4 || route || !pin.contains("ref",Tag.TAG_INT) || ref<0 || ref>=CELLS || ref==pinKey(pin))
                        throw new IllegalStateException("Invalid atlas link");
                    fields++;
                    hasNotes=true;
                }
                if(pin.contains("folio")){
                    if(format<5 || route || !pin.contains("folio",Tag.TAG_COMPOUND)
                            || ++folioCount>AtlasFolio.MAX_FOLIOS || !AtlasFolio.validSaved(pin.getCompound("folio")))
                        throw new IllegalStateException("Invalid atlas folio");
                    fields++;
                    hasFolios=true;
                    if(pin.getCompound("folio").contains(AtlasSurvey.KEY)){
                        if(format<6)throw new IllegalStateException("Atlas survey in old format");
                        hasSurvey=true;
                    }
                }
                if(pin.size()!=fields || !pin.contains("x",Tag.TAG_INT)||!pin.contains("z",Tag.TAG_INT)||!pin.contains("kind",Tag.TAG_INT)
                    ||!pin.contains("label",Tag.TAG_STRING))throw new IllegalStateException("Missing pin data");
                if(format==1){
                    if(x<0 || z<0 || x>=LEGACY || z>=LEGACY)throw new IllegalStateException("Invalid old pin");
                    x+=OFFSET; z+=OFFSET; pin.putInt("x",x); pin.putInt("z",z);
                }
                if (kind == 0 || (route && kind!=5) || !valid(x, z, kind, pin.getString("label")) || !occupied.add(z * SIZE + x))
                    throw new IllegalStateException("Invalid atlas pin");
            }
            for(int j=0;j<pins.size();j++){
                var pin=pins.getCompound(j);
                if(pin.contains("ref") && !occupied.contains(pin.getInt("ref")))
                    throw new IllegalStateException("Missing linked pin");
            }
            var page=new Page(terrain,pins);
            if(entry.contains("relief")){
                if(format<7 || !entry.contains("relief",Tag.TAG_BYTE_ARRAY))
                    throw new IllegalStateException("Invalid atlas relief");
                page.relief=decodeRelief(entry.getByteArray("relief"));
                for(int at=0;at<CELLS;at++)if(page.relief[at]!=0 && terrain[at]==0)
                    throw new IllegalStateException("Relief outside revealed atlas");
            }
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
        if(format==4 && !hasNotes)throw new IllegalStateException("Missing atlas notes");
        if(format==5 && !hasFolios)throw new IllegalStateException("Missing atlas folios");
        if(format==6 && !hasSurvey)throw new IllegalStateException("Missing atlas survey");
        if(format==1)library.setDirty();
        return library;
    }
}
