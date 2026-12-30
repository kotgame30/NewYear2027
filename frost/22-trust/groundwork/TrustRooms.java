package groundwork;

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
import net.minecraft.world.level.block.state.properties.Half;

/** Six private observatories in the empty part of the ice sprint dimension. */
final class TrustRooms {
    private static final ResourceLocation DIMENSION = ResourceLocation.parse("luckygroundwork:arena");
    private static final int FLOOR = 100;
    private static final int RADIUS = 7;
    private static final int ROOF = 10;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private final Map<BlockPos,BlockState> plan = new LinkedHashMap<>();

    // Each 15 × 15 plan stays in one chunk. No transparent wall faces another player.
    static BlockPos desk(int index) {
        if (index < 0 || index >= 6) throw new IllegalArgumentException("Invalid trust chamber");
        return new BlockPos(-472 + index * 192, FLOOR + 1, 328);
    }

    static BlockPos door(int index) {return desk(index).north(5);}
    static boolean doorHit(BlockPos hit,int i){return hit.equals(door(i))||hit.equals(door(i).above());}
    static boolean close(ServerPlayer p,int i) {
        var door=door(i);
        return p.distanceToSqr(door.getX()+.5,door.getY(),door.getZ()+.5)<2.65*2.65
            && p.onGround() && !p.isPassenger() && p.isShiftKeyDown()
            && p.getLookAngle().dot(net.minecraft.world.phys.Vec3.atCenterOf(door).add(0,.5,0)
                .subtract(p.getEyePosition()).normalize())>.73;
    }
    static void build(ServerLevel arena, int count) {
        if (!arena.dimension().location().equals(DIMENSION) || count < 1 || count > 6)
            throw new IllegalArgumentException("Invalid trust trial site");
        var observatory = new TrustRooms();
        observatory.shell();
        observatory.roseWindow();
        observatory.galleries();
        observatory.altar();
        observatory.gate();
        for (int i = 0; i < count; i++) {
            var origin = desk(i).below();
            observatory.plan.forEach((offset,state) -> {
                var pos = origin.offset(offset);
                if (arena.getBlockState(pos) != state) arena.setBlock(pos,state,FLAGS);
            });
        }
    }

    static void enter(ServerPlayer player, ServerLevel arena, int index) {
        var lectern = desk(index);
        var spawn = lectern.south(3);
        if (!arena.dimension().location().equals(DIMENSION)
                || !arena.getBlockState(lectern).is(Blocks.LECTERN)
                || !arena.getBlockState(spawn.below()).isSolidRender(arena,spawn.below())
                || !arena.isEmptyBlock(spawn) || !arena.isEmptyBlock(spawn.above()))
            throw new IllegalStateException("Trust chamber unavailable");
        // Aim at the lectern's central column, clear of the sloped lip even during landing.
        if (!player.teleportTo(arena,spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,Set.of(),180,19))
            throw new IllegalStateException("Could not enter trust chamber");
        player.resetFallDistance();
    }

    static boolean contains(ServerPlayer player, int index) {
        var pos = player.blockPosition();
        var center = desk(index);
        return player.level().dimension().location().equals(DIMENSION)
            && Math.abs(pos.getX()-center.getX()) < RADIUS && Math.abs(pos.getZ()-center.getZ()) < RADIUS
            && pos.getY() > FLOOR && pos.getY() < FLOOR + ROOF;
    }

    private void put(int x, int y, int z, Block block) {
        put(x,y,z,block.defaultBlockState());
    }

    private void put(int x, int y, int z, BlockState state) {
        plan.put(new BlockPos(x,y,z),state);
    }

    private static Block metal(int x) {
        return x < 0 ? Blocks.WAXED_OXIDIZED_CUT_COPPER : Blocks.WAXED_CUT_COPPER;
    }

    private static Block lamp(int x) {
        return x < 0 ? Blocks.SEA_LANTERN : Blocks.OCHRE_FROGLIGHT;
    }

    private void shell() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                int a = Math.abs(x), b = Math.abs(z);
                int ring = Math.max(Math.max(a,b),a+b-3);
                if (ring > RADIUS) continue;
                // Inlaid brass and verdigris octagons meet on a white compass axis.
                Block floor = ring == 4 ? metal(x) : ring > 4 ? Blocks.DARK_OAK_PLANKS : Blocks.POLISHED_DEEPSLATE;
                if (a+b == 2) floor = x == 0 ? Blocks.SMOOTH_QUARTZ : metal(x);
                if (a == 0 && b > 2) floor = Blocks.BLUE_WOOL;
                if (a == 1 && b > 2) floor = Blocks.DARK_PRISMARINE;
                put(x,0,z,floor);
                if (ring == RADIUS) {
                    for (int y = 1; y <= 7; y++) {
                        boolean pier = a == 3 || b == 3;
                        Block material = pier ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DEEPSLATE_BRICKS;
                        if (y == 1 || y == 7) material = Blocks.POLISHED_BLACKSTONE_BRICKS;
                        put(x,y,z,material);
                    }
                }
                // A stepped dome with eight ribs and a small, backlit star overhead.
                int top = Math.min(ROOF,14-ring);
                boolean rib = x == 0 || z == 0 || a == b;
                Block roof = rib ? Blocks.DARK_OAK_WOOD : Blocks.DEEPSLATE_TILES;
                if (ring == 3 && rib) roof = metal(x);
                if (a+b <= 1) roof = Blocks.PEARLESCENT_FROGLIGHT;
                put(x,top,z,roof);
                if (a+b <= 1) put(x,top-1,z,Blocks.LIGHT_BLUE_STAINED_GLASS);
                if (ring >= 4 && ring <= 6) put(x,top-1,z,rib ? metal(x) : Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
        }
    }

    /** A split polar star. Opaque backing keeps the sky dark even at noon. */
    private void roseWindow() {
        String[] panes = {
            "##..*..##",
            "#.+.o.+.#",
            "..x.O.x..",
            ".*oO@Oo*.",
            "..x.O.x..",
            "#.+.o.+.#",
            "##..*..##"
        };
        for (int row = 0; row < panes.length; row++) {
            for (int x = -4; x <= 4; x++) {
                char c = panes[row].charAt(x+4);
                int y = 7-row;
                Block back = switch (c) {
                    case '#' -> Blocks.DEEPSLATE_BRICKS;
                    case '.' -> Blocks.BLACK_CONCRETE;
                    case 'x' -> metal(x);
                    case '@' -> Blocks.PEARLESCENT_FROGLIGHT;
                    default -> lamp(x);
                };
                Block pane = switch (c) {
                    case '#' -> Blocks.POLISHED_BLACKSTONE_BRICKS;
                    case '.' -> Blocks.BLUE_STAINED_GLASS;
                    case '+' -> Blocks.PURPLE_STAINED_GLASS;
                    case '@' -> Blocks.WHITE_STAINED_GLASS;
                    case 'O' -> x == 0 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.GLASS;
                    default -> x < 0 ? Blocks.CYAN_STAINED_GLASS : Blocks.ORANGE_STAINED_GLASS;
                };
                put(x,y,-7,back);
                put(x,y,-6,pane);
            }
        }
        for (int x = -3; x <= 3; x++) {
            put(x,1,-5,Blocks.DARK_OAK_PLANKS);
            if (x != 0) candles(x,2,-5,4-Math.abs(x));
        }
    }

    private void galleries() {
        for (int side : new int[]{-1,1}) {
            for (int z : new int[]{-4,0,4}) {
                int x = 5*side;
                put(x,1,z,Blocks.CHISELED_TUFF_BRICKS);
                for (int y = 2; y <= 5; y++) put(x,y,z,Blocks.STRIPPED_SPRUCE_LOG);
                put(x,6,z,metal(side));
                put(x,7,z,Blocks.DARK_OAK_WOOD);
                var corbel = Blocks.DARK_OAK_STAIRS.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING,side < 0 ? Direction.WEST : Direction.EAST)
                    .setValue(BlockStateProperties.HALF,Half.TOP);
                put(4*side,6,z,corbel);
                put(4*side,5,z,Blocks.CHAIN);
                put(4*side,4,z,(side < 0 ? Blocks.SOUL_LANTERN : Blocks.LANTERN)
                    .defaultBlockState().setValue(BlockStateProperties.HANGING,true));
            }
            for (int z = -4; z <= 4; z++) {
                int x = 6*side;
                put(x,1,z,Blocks.DARK_OAK_PLANKS);
                for (int y = 2; y <= 4; y++) put(x,y,z,Blocks.BOOKSHELF);
                put(x,5,z,Blocks.SPRUCE_SLAB);
                if (Math.abs(z) == 2) {
                    put(5*side,1,z,Blocks.SPRUCE_PLANKS);
                    candles(5*side,2,z,3);
                }
            }
            for (int x = 1; x <= 4; x++) {
                put(side*x,1,6,Blocks.DARK_OAK_PLANKS);
                if (x == 2) put(side*x,2,6,side < 0 ? Blocks.SOUL_LANTERN : Blocks.LANTERN);
                if (x == 3) candles(side*x,2,6,2);
            }
        }
        for (int x = -3; x <= 3; x++) {
            int height = 6-Math.abs(x);
            put(x,height,6,Blocks.CHISELED_TUFF_BRICKS);
            if (x == 0) {
                put(x,5,6,Blocks.CHAIN);
                put(x,4,6,Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true));
            }
        }
    }

    private void candles(int x, int y, int z, int count) {
        put(x,y,z,(x < 0 ? Blocks.LIGHT_BLUE_CANDLE : Blocks.CANDLE).defaultBlockState()
            .setValue(BlockStateProperties.CANDLES,count).setValue(BlockStateProperties.LIT,true));
    }

    private void gate(){
        // Solid backing. This handle never opens a passage, plays a level sound or moves a player.
        for(int x:new int[]{-1,1}){
            for(int y=1;y<=3;y++)put(x,y,-5,Blocks.STRIPPED_DARK_OAK_LOG);
            put(x,4,-5,metal(x));
        }
        put(0,3,-5,Blocks.CHISELED_COPPER);
        put(0,4,-5,Blocks.OCHRE_FROGLIGHT);
        put(0,0,-4,Blocks.WAXED_CUT_COPPER);
        put(0,0,-3,Blocks.WAXED_CUT_COPPER);
        for(int y=1;y<=2;y++)put(0,y,-5,Blocks.WAXED_COPPER_DOOR.defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH)
            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,y==1?
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER:
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
    }
    private void altar() {
        put(0,0,0,Blocks.OCHRE_FROGLIGHT);
        put(0,1,0,Blocks.LECTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH));
        for (int side : new int[]{-1,1}) {
            put(side,1,0,Blocks.DARK_OAK_SLAB);
            put(2*side,1,0,metal(side));
            candles(2*side,2,0,4);
            put(3*side,1,-2,Blocks.CHISELED_TUFF_BRICKS);
            put(3*side,2,-2,Blocks.POLISHED_DEEPSLATE_WALL);
            put(3*side,3,-2,side < 0 ? Blocks.SOUL_LANTERN : Blocks.LANTERN);
            put(side,1,-2,Blocks.BOOKSHELF);
            candles(side,2,-2,2);
        }
        put(0,1,3,Blocks.AIR);
        put(0,2,3,Blocks.AIR);
        put(0,1,4,Blocks.AIR);
        put(0,2,4,Blocks.AIR);
    }
}
