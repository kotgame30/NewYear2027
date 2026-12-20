package fw.entracte;

import java.util.Arrays;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** Uses the actual renderer rig and the game's clipped VoxelShapes.
 * Compare the innermost edge of each leaf at thigh height, in both directions. */
public final class TentRigContactTest {
    private static double hitEdge(int step, int side) {
        double edge = Double.POSITIVE_INFINITY;
        for (int c = 0; c < 27; c++) {
            var part = TentGeometry.shape(Direction.SOUTH, c, step);
            for (AABB local : part.toAabbs()) {
                var b = local.move(TentGeometry.dx(c)-.5,TentGeometry.dy(c),TentGeometry.dz(c)-.5);
                if (b.minZ >= 1.3 || b.maxZ <= 1.3 || b.minY >= .75 || b.maxY <= .75) continue;
                if ((side < 0 ? -b.minX : b.maxX) <= 0) continue;
                edge = Math.min(edge, Math.max(0,side < 0 ? -b.maxX : b.minX));
            }
        }
        return edge;
    }

    private static double leafEdge(TentRig rig, float[] pose, int side) {
        int i = Arrays.asList(rig.bones).indexOf(side<0 ? "curtain_left" : "curtain_right");
        if (i < 0) throw new AssertionError("Missing animated curtain");
        int idx = i * 12;
        float[] mesh = rig.faces[i];
        double edge = Double.POSITIVE_INFINITY;
        for (int k = 0; k < mesh.length; k += 9) {
            double x = pose[idx]*mesh[k]+pose[idx+1]*mesh[k+1]+pose[idx+2]*mesh[k+2]+pose[idx+3];
            edge = Math.min(edge,side*x);
        }
        return edge;
    }

    public static void main(String[] args) {
        var rig = TentRig.INSTANCE;
        float[] temp = new float[12 * rig.bones.length];
        int n = 0;
        double max = 0, interpolated = 0;
        for (String clip : new String[]{"open","close"}) {
            for (int frame = 0; frame <= 14*12; frame++) {
                double tick = frame / 12d, position = clip.equals("open") ? tick : 14-tick;
                var pose = rig.pose(clip, tick, temp);
                for (int side : new int[]{-1,1}) {
                    double visual = leafEdge(rig,pose,side);
                    interpolated = Math.max(interpolated, Math.abs(visual-.6 * TentGeometry.openAmount(position)));
                    if (frame % 12 != 0) continue;
                    double edge = hitEdge((int)position,side);
                    double difference = Math.abs(edge-visual);
                    max = Math.max(max, difference);
                    n++;
                    if (!(difference < 0.00005)) throw new AssertionError(clip+" tick="+tick+" side="+side+
                        " visible="+visual+" physical="+edge);
                }
            }
        }
        if (!(interpolated < .001)) throw new AssertionError("Subtick curve drift " + interpolated);
        System.out.println("PASS "+n+" curtain edge contacts, max rig/voxel error="+max+
            " blocks; sub-tick rig vs smoothstep sampled at 240 Hz max error="+interpolated+" blocks");
    }
}
