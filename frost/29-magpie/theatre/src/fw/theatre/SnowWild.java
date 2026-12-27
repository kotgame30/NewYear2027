package fw.theatre;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck;

/** Restrict only vanilla ambient hostile placement in the hand-carved interior.
 * No global gamerules, entity sweeps, chunk reads, or interception of scripted spawns. */
final class SnowWild {
    private SnowWild() {}

    static void prepare() {
        Theatre.LOG.info("SNOW NATURAL MONSTER MASK air={}", Interior.air.cardinality());
    }

    static void check(SpawnPlacementCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.getLevel() != Theatre.world) return;
        var type = event.getEntityType();
        if (type.getCategory() != MobCategory.MONSTER) return;
        var pos = event.getPos();
        var base = SnowPlay.BASE;
        int cell = index(pos.getX()-base.getX(), pos.getY()-base.getY(), pos.getZ()-base.getZ());
        if (cell >= 0 && Interior.air.get(cell)
                && BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft"))
            event.setResult(SpawnPlacementCheck.Result.FAIL);
    }

    // Relative export coordinates, world Z (not northing). The ticket office floor is dy=0.
    static boolean authored(BlockPos pos) {
        var base=SnowPlay.BASE;
        int cell=index(pos.getX()-base.getX(),pos.getY()-base.getY(),pos.getZ()-base.getZ());
        return cell>=0 && Interior.all.get(cell);
    }
    private static int index(int x, int y, int z) {
        if (y < -128 || y >= 32 || x < -32 || x >= 136 || z < -112 || z >= 48) return -1;
        return ((y+128)*168+x+32)*160+z+112;
    }

    // Decode once, including on an already built map. Skip the shell, rock, neighboring
    // uncut caves and the deliberate hole around the existing dungeon above the right box.
    private static final class Interior {
        static final BitSet all = new BitSet(160*168*160);
        static final BitSet air = load();
        static boolean below(int x,int y,int z) {
            return y<0 && x<128 && z<16 && !(y>=-3 && x>=-22 && x<=-8 && z>=-6 && z<=4);
        }
        // Newly opened balconies were rock in snow.bin. Register their authored air on
        // reload too, without reading chunks or extending the mask to the forest caves.
        private static void balconies(BitSet mask) throws IOException {
            try(var src=SnowWild.class.getResourceAsStream("/assets/frosttheatre/decor/vaults.tsv.gz")){
                if(src==null)throw new IOException("Missing theatre vaults");
                try(var in=new BufferedReader(new InputStreamReader(new GZIPInputStream(src),StandardCharsets.US_ASCII))){
                    for(String s;(s=in.readLine())!=null;){
                        if(!s.endsWith("\tair"))continue;
                        String[] r=s.split("\t");
                        int x=Integer.parseInt(r[0]),y=Integer.parseInt(r[1])-68,z=-Integer.parseInt(r[2]);
                        int id=index(x,y,z);
                        if(id<0||!all.get(id))throw new IOException("Balcony outside theatre shell");
                        if(below(x,y,z))mask.set(id);
                    }
                }
            }
        }
        static BitSet load() {
            BitSet mask = new BitSet(160*168*160);
            try (var stream = SnowWild.class.getResourceAsStream("/snow.bin.gz")) {
                if (stream == null) throw new IOException("Missing theatre mask");
                try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream, 32768)))) {
                    int n = in.readInt();
                    if (n <= 1 || n > 65536) throw new IOException("Bad theatre palette");
                    int airId = -1;
                    for (int i=0; i<n; i++) if (in.readUTF().equals("air")) airId=i;
                    int count = in.readInt();
                    if (airId <= 0 || count <= 0 || count > 4_000_000) throw new IOException("Bad theatre mask");
                    for (int i=0; i<count; i++) {
                        int x=in.readShort(),y=in.readShort(),z=in.readShort();
                        int cell=index(x,y,z), id=in.readUnsignedShort();
                        if (cell<0 || id==0 || id>=n) throw new IOException("Unbounded theatre cell");
                        all.set(cell);
                        if (id==airId && below(x,y,z)) mask.set(cell);
                    }
                    if (mask.isEmpty() || in.read()!=-1) throw new IOException("Incomplete theatre mask");
                    balconies(mask);
                    return mask;
                }
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }
}
