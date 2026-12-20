package fw.entracte;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Run with javac/java @build/cp.args plus compiled production classes, no game startup. */
public final class TentGeometryTest {
    private static AABB world(Direction d, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (d) {
            case SOUTH -> new AABB(x1,y1,z1,x2,y2,z2);
            case NORTH -> new AABB(-x1,y1,-z1,-x2,y2,-z2);
            case WEST -> new AABB(-z1,y1,x1,-z2,y2,x2);
            case EAST -> new AABB(z1,y1,-x1,z2,y2,-x2);
            default -> throw new AssertionError(d);
        };
    }

    private static boolean intersects(Direction d, int slide, AABB area) {
        for (int c = 0; c < 27; c++) {
            VoxelShape part = TentGeometry.shape(d,c,slide);
            for (AABB b : part.toAabbs()) {
                if (b.minX < -1e-8 || b.minY < -1e-8 || b.minZ < -1e-8 ||
                    b.maxX > 1+1e-8 || b.maxY > 1+1e-8 || b.maxZ > 1+1e-8)
                    throw new AssertionError("Out of cell: " + c + " " + b);
                if (b.move(TentGeometry.dx(c)-.5,TentGeometry.dy(c),TentGeometry.dz(c)-.5).intersects(area)) return true;
            }
        }
        return false;
    }

    private static void require(boolean value, String test) {
        if (!value) throw new AssertionError(test);
    }

    public static void main(String[] args) {
        for (Direction d : new Direction[]{Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST}) {
            AABB body = world(d,-.30,0,-.8,.30,1.8,2.1);
            require(!intersects(d,-1,body), d + " before curtain");
            require(!intersects(d,14,body), d + " open");
            require(intersects(d,0,body), d + " closed");
            require(!intersects(d,14,world(d,-.599,0,-.85,.599,1.979,1.9)), d + " clear dimensions");
            require(intersects(d,14,world(d,-.3,1.99,1.22,.3,2.18,1.39)), d + " lintel");
            require(intersects(d,14,world(d,-.3,0,-1.7,.3,1.8,.0)), d + " back");
            for (int side : new int[]{1,-1}) {
                require(intersects(d,14,world(d,side*1.24,.21,-.3,side*1.6,.89,.3)), d + " side " + side);
            }
            AABB crossing = TentGeometry.crossing(BlockPos.ZERO,d).move(-.5,0,-.5);
            require(crossing.intersects(body), d + " passage guard");
            require(!crossing.intersects(world(d,-.30,0,-.3,.30,1.8,.3)), d + " inside clear");
            for (int i=0; i<=14; i++) {
                double s = i / 14.0, gap = .60*s*s*(3-2*s);
                for (int side : new int[]{1,-1}) {
                    if (gap > 0) require(!intersects(d,i,world(d,side*(gap-.009),.05,1.29,side*(gap-.003),1.89,1.31)),
                        d + " should be open at " + gap + ", tick " + i);
                    require(intersects(d,i,world(d,side*(gap+.003),.2,1.29,side*(gap+.009),1.85,1.31)),
                        d + " should be closed at " + gap + ", tick " + i);
                }
            }
        }
        System.out.println("PASS TentGeometry 4 directions x 27 clipped cells x 15 samples, 1.20 x 1.98 opening, both edges, roof, rear and passage guard");
    }
}
