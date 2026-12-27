package fw.theatre;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import static fw.theatre.SnowPlay.at;

/** Finish only known, non-interactive cells in the original build mask. */
final class House {
    static final int EDITION = 14;
    private static final Set<Block> APRON = Set.of(AIR, SPRUCE_PLANKS, SPRUCE_STAIRS, STONE_BRICKS,
            SNOW_BLOCK, LANTERN, STRIPPED_SPRUCE_LOG, WAXED_CUT_COPPER, RED_WOOL, STRIPPED_SPRUCE_WOOD);
    private House() {}

    private static Block material(String name) throws IOException {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(name))
                .filter(b -> b != AIR && !b.defaultBlockState().hasBlockEntity())
                .orElseThrow(() -> new IOException("Unknown finish " + name));
    }
    private static void apron(ServerLevel level, Map<BlockPos, BlockState> work) {
        var stair = SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        for (int d = 7; d <= 15; d++) {
            int tread = 67 + (d - 7) / 2;
            boolean rise = d > 7 && (d & 1) != 0;
            for (int x = -3; x <= 3; x++) {
                int edge = Math.abs(x);
                boolean lamp = edge == 3 && (d == 8 || d == 13);
                int verge = Math.max(70,tread+1);
                int top = edge < 3 ? tread : lamp ? verge+2 : verge;
                for (int y = 65; y <= top; y++) {
                    var pos = at(x,y,-d);
                    BlockState old = level.getBlockState(pos);
                    if (!SnowWild.authored(pos) || !APRON.contains(old.getBlock()) || old.hasBlockEntity())
                        throw new IllegalStateException("Foreign block on the theatre steps at " + pos);
                    BlockState state = STONE_BRICKS.defaultBlockState();
                    if (edge < 3 && y==tread) {
                        Block wood = edge == 0 ? RED_WOOL : edge == 1 ? STRIPPED_SPRUCE_WOOD : SPRUCE_PLANKS;
                        state = rise ? stair : wood.defaultBlockState();
                    } else if (lamp && y>=tread) {
                        state = (y == top ? LANTERN : y == top-1 ? WAXED_CUT_COPPER : STRIPPED_SPRUCE_LOG).defaultBlockState();
                    } else if (edge == 3) {
                        if(y==top)state=SNOW_BLOCK.defaultBlockState();
                        else if(y>=tread+1)state=STRIPPED_SPRUCE_WOOD.defaultBlockState();
                    }
                    if (old!=state) work.put(pos,state);
                }
            }
        }
    }
    static void finish(ServerLevel level) {
        Map<BlockPos,BlockState> work = new LinkedHashMap<>();
        apron(level,work);
        int kept=0;
        var registry=level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
        Map<String,BlockState> palette=new HashMap<>();
        try (var stream = House.class.getResourceAsStream("/assets/frosttheatre/decor/vaults.tsv.gz");
             var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(Objects.requireNonNull(stream)),StandardCharsets.US_ASCII))) {
            for (String line; (line=in.readLine())!=null;) {
                String[] row=line.split("\t");
                var pos=at(Integer.parseInt(row[0]),Integer.parseInt(row[1]),Integer.parseInt(row[2]));
                if(!SnowWild.authored(pos)||work.containsKey(pos))throw new IOException("Unmapped or repeated vault cell "+pos);
                var state=level.getBlockState(pos);
                var old=BuiltInRegistries.BLOCK.getKey(state.getBlock());
                if (state.hasBlockEntity()||!old.equals(ResourceLocation.withDefaultNamespace(row[3]))) { kept++; continue; }
                var replacement=palette.get(row[4]);
                if(replacement==null){
                    replacement=net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(registry,row[4],false).blockState();
                    if(replacement.hasBlockEntity()||!replacement.getFluidState().isEmpty())
                        throw new IOException("Interactive block in vaults");
                    palette.put(row[4],replacement);
                }
                work.put(pos,replacement);
            }
        } catch(com.mojang.brigadier.exceptions.CommandSyntaxException|IOException e){
            throw new IllegalStateException("Invalid theatre vault patch",e);
        }
        try (var stream = House.class.getResourceAsStream("/assets/frosttheatre/decor/inlay.tsv.gz");
             var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(Objects.requireNonNull(stream)),StandardCharsets.US_ASCII))) {
            for (String line; (line=in.readLine())!=null;) {
                String[] row=line.split("\t");
                var pos=at(Integer.parseInt(row[0]),Integer.parseInt(row[1]),Integer.parseInt(row[2]));
                if (!SnowWild.authored(pos)) throw new IOException("Unmapped inlay "+pos);
                var state=level.getBlockState(pos);
                if (state.hasBlockEntity() || !state.is(material(row[3]))) { kept++; continue; }
                var replacement=material(row[4]).defaultBlockState();
                if (!state.isCollisionShapeFullBlock(level,pos) || !replacement.isCollisionShapeFullBlock(level,pos))
                    throw new IOException("Changes collision at "+pos);
                work.put(pos,replacement);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Booth.plan(level,work);
        work.forEach((p,state)->{
            if (!level.setBlock(p,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS) && level.getBlockState(p)!=state)
                throw new IllegalStateException("Cannot finish "+p);
        });
        Theatre.LOG.info("SNOW FINISH edition={} applied={} preserved={}",EDITION,work.size(),kept);
    }
}
