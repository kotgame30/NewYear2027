package groundwork;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Separate courtyard in the void dimension, west of the sprint lanes. */
final class WinterLodge {
    private static final ResourceLocation DIMENSION = ResourceLocation.parse("luckygroundwork:arena");
    private static final int CENTER_X = -48;
    private static final int FLOOR = 100;
    private static final int EDGE = 15;
    private static final int ROOF = 14;
    private static final BlockState NEEDLES = Blocks.SPRUCE_LEAVES.defaultBlockState()
        .setValue(BlockStateProperties.PERSISTENT, true);
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();

    static void build(ServerLevel level) {
        if (!level.dimension().location().equals(DIMENSION)) throw new IllegalArgumentException("Expected arena");
        var lodge = new WinterLodge();
        lodge.courtyard();
        lodge.tree();
        lodge.chalet();
        lodge.iceTrail();
        // Resolve decorations before writing so subsequent calls leave the finished structure intact.
        lodge.blocks.forEach((pos, state) -> {
            if (level.getBlockState(pos) != state) {
                level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        });
    }

    static void enter(ServerPlayer player, ServerLevel level) throws IOException {
        var spawn = new BlockPos(CENTER_X, FLOOR + 1, 0);
        if (!level.dimension().location().equals(DIMENSION) || !level.getBlockState(spawn.below()).isSolidRender(level,spawn.below())
                || !level.isEmptyBlock(spawn) || !level.isEmptyBlock(spawn.above())) {
            throw new IOException("Winter lodge entrance unavailable");
        }
        if (!player.teleportTo(level, CENTER_X + .5, FLOOR + 1, .5, Set.of(), 180, -14)) {
            throw new IOException("Could not enter winter lodge");
        }
        player.resetFallDistance();
    }

    static boolean contains(ServerPlayer player) {
        var pos = player.blockPosition();
        return player.level().dimension().location().equals(DIMENSION)
            && Math.abs(pos.getX() - CENTER_X) < EDGE && Math.abs(pos.getZ()) < EDGE
            && pos.getY() > FLOOR && pos.getY() < FLOOR + ROOF;
    }

    private void put(int x, int y, int z, Block block) {
        put(x, y, z, block.defaultBlockState());
    }

    private void put(int x, int y, int z, BlockState state) {
        blocks.put(new BlockPos(CENTER_X + x, FLOOR + y, z), state);
    }

    private void courtyard() {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                boolean path = Math.abs(x) <= 1 || Math.abs(z) <= 1;
                put(x, 0, z, path ? Blocks.SPRUCE_PLANKS : Blocks.SNOW_BLOCK);
                put(x, ROOF, z, Blocks.BARRIER);
                if (Math.max(Math.abs(x), Math.abs(z)) != EDGE) continue;
                boolean post = (x + z) % 5 == 0;
                put(x, 1, z, post ? Blocks.SPRUCE_LOG : Blocks.STONE_BRICKS);
                put(x, 2, z, post ? Blocks.OCHRE_FROGLIGHT : Blocks.LIGHT_BLUE_STAINED_GLASS);
                put(x, 3, z, post ? Blocks.SNOW_BLOCK : Blocks.BARRIER);
                for (int y = 4; y < ROOF; y++) put(x, y, z, Blocks.BARRIER);
            }
        }
        for (int x : new int[]{-3, 3}) {
            for (int z : new int[]{-3, 4, 11}) {
                put(x, 1, z, Blocks.SPRUCE_LOG);
                put(x, 2, z, Blocks.LANTERN);
            }
        }
        // Frozen pond and seats opposite the chalet.
        for (int x = 5; x <= 13; x++) {
            for (int z = 4; z <= 12; z++) {
                if ((x - 9) * (x - 9) + (z - 8) * (z - 8) <= 20) put(x, 0, z, Blocks.PACKED_ICE);
            }
        }
        for (int x = 7; x <= 11; x++) {
            put(x, 1, 13, Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        }
        for (int x : new int[]{6, 12}) {
            put(x, 1, 13, Blocks.STRIPPED_SPRUCE_LOG);
            put(x, 2, 13, Blocks.SOUL_LANTERN);
        }
        put(0, 1, 0, Blocks.AIR);
        put(0, 2, 0, Blocks.AIR);
    }

    private void tree() {
        int[] widths = {0, 0, 3, 2, 3, 2, 1, 2, 1, 1, 0};
        Block[] baubles = {Blocks.RED_WOOL, Blocks.SHROOMLIGHT, Blocks.GOLD_BLOCK, Blocks.SEA_LANTERN};
        for (int y = 1; y <= 10; y++) {
            int width = widths[y];
            for (int x = -width; x <= width; x++) {
                for (int dz = -width; dz <= width; dz++) {
                    if (Math.abs(x) + Math.abs(dz) > width + 1) continue;
                    put(x, y, dz - 9, NEEDLES);
                    if (width > 0 && Math.max(Math.abs(x), Math.abs(dz)) == width
                            && (x + dz + y) % 3 == 0) {
                        put(x, y, dz - 9, baubles[Math.floorMod(x - dz + y, baubles.length)]);
                    }
                }
            }
            if (y < 8) put(0, y, -9, Blocks.SPRUCE_LOG);
        }
        for (int dx = -1; dx <= 1; dx++) put(dx, 11, -9, Blocks.OCHRE_FROGLIGHT);
        put(0, 12, -9, Blocks.GOLD_BLOCK);
        put(0, 10, -9, Blocks.GOLD_BLOCK);
        gift(-4, -7, Blocks.RED_WOOL, Blocks.YELLOW_WOOL);
        gift(2, -6, Blocks.GREEN_WOOL, Blocks.RED_WOOL);
        gift(-1, -5, Blocks.BLUE_WOOL, Blocks.WHITE_WOOL);
    }

    private void gift(int x, int z, Block wrap, Block ribbon) {
        for (int dx = 0; dx < 3; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                put(x + dx, 1, z + dz, dx == 1 || dz == 1 ? ribbon : wrap);
            }
        }
        put(x + 1, 2, z + 1, ribbon);
    }

    private void chalet() {
        for (int x = 5; x <= 13; x++) {
            for (int z = -12; z <= -3; z++) {
                put(x, 0, z, Blocks.DARK_OAK_PLANKS);
                boolean side = x == 5 || x == 13;
                boolean gable = z == -12 || z == -3;
                if (!side && !gable) continue;
                for (int y = 1; y <= 4; y++) {
                    boolean window = (y == 2 || y == 3) && (side && z >= -9 && z <= -6
                        || gable && Math.abs(x - 9) == 3);
                    Block block = side && gable ? Blocks.SPRUCE_LOG : Blocks.STRIPPED_SPRUCE_WOOD;
                    if (window) block = Blocks.YELLOW_STAINED_GLASS;
                    if (z == -3 && Math.abs(x - 9) <= 1 && y <= 3) block = Blocks.AIR;
                    put(x, y, z, block);
                }
            }
        }
        for (int dx = -5; dx <= 5; dx++) {
            int ridge = 9 - Math.abs(dx);
            for (int z = -13; z <= -2; z++) {
                put(9 + dx, ridge, z, Blocks.DARK_OAK_PLANKS);
                put(9 + dx, ridge + 1, z, Blocks.SNOW_BLOCK);
            }
            for (int y = 5; y < ridge; y++) {
                put(9 + dx, y, -12, Blocks.SPRUCE_PLANKS);
                put(9 + dx, y, -3, Blocks.SPRUCE_PLANKS);
            }
        }
        for (int x = 6; x <= 12; x++) {
            put(x, 4, -2, x % 3 == 0 ? Blocks.SHROOMLIGHT.defaultBlockState() : NEEDLES);
        }
        put(9, 6, -3, Blocks.OCHRE_FROGLIGHT);
        // A lit stone hearth without fire, smoke entities or collectable items.
        for (int x = 7; x <= 11; x++) {
            for (int y = 1; y <= 3; y++) put(x, y, -11, Blocks.STONE_BRICKS);
        }
        for (int x = 8; x <= 10; x++) {
            put(x, 1, -11, Blocks.SHROOMLIGHT);
            put(x, 2, -11, Blocks.ORANGE_STAINED_GLASS);
        }
        for (int z = -9; z <= -6; z++) {
            put(6, 1, z, Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
            put(12, 1, z, Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
            for (int x = 8; x <= 10; x++) put(x, 1, z, Blocks.RED_CARPET);
        }
        for (int x : new int[]{6, 12}) {
            put(x, 1, -10, Blocks.BOOKSHELF);
            put(x, 2, -10, Blocks.LANTERN);
        }
    }

    private void iceTrail() {
        // A missed jump lands on snow. No timed rewards or dependencies on survival inventories.
        int[][] steps = {{-9, 1, 10}, {-11, 1, 7}, {-9, 2, 4}, {-11, 2, 1},
            {-9, 3, -2}, {-11, 3, -5}, {-9, 2, -8}, {-11, 2, -11}};
        for (int i = 0; i < steps.length; i++) {
            int[] step = steps[i];
            Block surface = i == 0 ? Blocks.VERDANT_FROGLIGHT : Blocks.PACKED_ICE;
            if (i == steps.length - 1) surface = Blocks.GOLD_BLOCK;
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) put(step[0] + dx, step[1], step[2] + dz, surface);
            }
            put(step[0], 0, step[2], Blocks.SEA_LANTERN);
        }
    }
}
