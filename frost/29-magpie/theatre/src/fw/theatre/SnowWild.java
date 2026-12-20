package fw.theatre;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.BitSet;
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
    // Leave the separate surface trial booth and everything at or above street level alone.
    private static int index(int x, int y, int z) {
        if (y >= 0 || y < -128 || x < -32 || x >= 128 || z < -112 || z >= 16) return -1;
        if (y >= -3 && x >= -22 && x <= -8 && z >= -6 && z <= 4) return -1;
        return ((y+128)*160+x+32)*128+z+112;
    }

    // Decode once, including on an already built map. Skip the shell, rock, neighboring
    // uncut caves and the deliberate hole around the existing dungeon above the right box.
    private static final class Interior {
        static final BitSet air = load();
        static BitSet load() {
            BitSet mask = new BitSet(128*160*128);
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
                        int cell = index(in.readShort(), in.readShort(), in.readShort());
                        if (in.readUnsignedShort() == airId && cell >= 0) mask.set(cell);
                    }
                    if (mask.isEmpty() || in.read()!=-1) throw new IOException("Incomplete theatre mask");
                    return mask;
                }
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }
}
