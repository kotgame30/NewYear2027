package fw.entracte;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** All collision boxes below are in model units (blocks, +z forward).
 * Clip to each owning cell: Minecraft may query an adjacent chunk first. */
final class TentGeometry {
    static final double HALF_GAP = .60, FRONT = 1.30, HEIGHT = 1.98;
    static final int NO_CURTAIN = -1;
    private static final ConcurrentHashMap<Integer,VoxelShape> CACHE = new ConcurrentHashMap<>();

    static int dx(int index) { return index % 3 - 1; }
    static int dy(int index) { return index / 9; }
    static int dz(int index) { return index / 3 % 3 - 1; }

    static double openAmount(double tick) {
        double s = Math.clamp(tick / TentState.SLIDE, 0.0, 1.0);
        return s * s * (3 - 2 * s);
    }

    static VoxelShape shape(Direction facing, int cell, int slide) {
        int front = dx(cell) * facing.getStepX() + dz(cell) * facing.getStepZ();
        // Neither the back, roof nor side cells need a new shape per frame.
        int pose = front == 1 && dy(cell) < 2 ? slide : NO_CURTAIN;
        int key = ((facing.get2DDataValue() * 27 + cell) * (TentState.SLIDE + 2)) + pose + 1;
        VoxelShape result = CACHE.get(key);
        if (result != null) return result;
        return CACHE.computeIfAbsent(key, k -> build(facing, cell, pose));
    }

    static AABB interior(BlockPos hub, Direction dir) {
        // Exclude the outer surfaces so someone touching a closed wall can still pack.
        return rotate(dir, -1.32, 0, -1.24, 1.32, 2.45, FRONT + .04)
            .move(hub.getX() + .5, hub.getY(), hub.getZ() + .5);
    }

    static AABB crossing(BlockPos hub, Direction dir) {
        // The narrow margin catches a player exactly touching a curtain edge.
        return rotate(dir, -.62, 0, FRONT - .08, .62, HEIGHT, FRONT + .08)
            .move(hub.getX() + .5, hub.getY(), hub.getZ() + .5);
    }

    private static AABB rotate(Direction d, double x1, double y1, double z1, double x2, double y2, double z2) {
        int dx = d.getStepX(), dz = d.getStepZ();
        return new AABB(dz*x1 + dx*z1, y1, dz*z1 - dx*x1, dz*x2 + dx*z2, y2, dz*z2 - dx*x2);
    }

    private static VoxelShape build(Direction facing, int cell, int slide) {
        TentGeometry g = new TentGeometry(facing, cell);
        double gap = HALF_GAP * openAmount(slide);
        for (int sign : new int[]{-1, 1}) {
            g.box(1.34*sign, 0, -1.35, 1.44*sign, 1.22, 1.35);
            // Sloped roof and the two A-frame gables, stepped in tenths of a block.
            for (int i = 0; i < 14; i++) {
                double x = i * .10, h = 2.50 - (i + .5) * 1.32 / 14;
                double eave = i < 6 ? Math.max(HEIGHT, h - .06) : h - .06;
                g.box(sign*x, eave, -1.39, sign*(x+.10), h+.09, 1.39);
                g.box(sign*x, 0, -1.35, sign*(x+.10), h, -1.25);
                g.box(sign*x, i < 6 ? HEIGHT : 0, FRONT-.05, sign*(x+.10), h, FRONT+.05);
            }
            if (slide >= 0 && gap < HALF_GAP)
                g.box(sign*gap, 0, FRONT-.05, sign*HALF_GAP, HEIGHT, FRONT+.05);
        }
        return g.shape.optimize();
    }

    private final Direction facing;
    private final AABB cell;
    private VoxelShape shape = Shapes.empty();

    private TentGeometry(Direction facing, int index) {
        this.facing = facing;
        double x = dx(index) - .5, y = dy(index), z = dz(index) - .5;
        cell = new AABB(x, y, z, x+1, y+1, z+1);
    }

    private void box(double a, double b, double c, double d, double e, double f) {
        AABB worldBox = rotate(facing, a,b,c,d,e,f);
        if (!worldBox.intersects(cell)) return;
        AABB local = worldBox.intersect(cell).move(-cell.minX, -cell.minY, -cell.minZ);
        shape = Shapes.joinUnoptimized(shape, Shapes.create(local), net.minecraft.world.phys.shapes.BooleanOp.OR);
    }
}
