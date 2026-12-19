package fw.lynx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix4f;

/** Floor warnings on the single level of Blue Watch. Vertices are supplied to
 * the ordinary depth-tested world buffer, so walls continue to hide them. */
final class LynxClientMarks {
    private static final int COLD = 0xff6edfff, HOT = 0xffffb052, FLASH = 0xffe6ffff;
    private static final int COOL_FILL = 0x5d088ae9, WARM_FILL = 0x77ff7914;
    private final VertexConsumer mesh;
    private final Matrix4f transform;

    private LynxClientMarks(PoseStack stack, VertexConsumer source) {
        mesh = source;
        transform = stack.last().pose();
    }

    static boolean visible(String clip, double ticks) {
        return switch (clip) {
            case "arc", "pendulum", "vault" -> ticks >= Combat.warn(clip) && ticks < Combat.off(clip);
            default -> false;
        };
    }

    static void draw(PoseStack stack, VertexConsumer source, String clip, float yaw, double ticks) {
        stack.pushPose();
        try {
            stack.mulPose(Axis.YP.rotationDegrees(-yaw));
            stack.translate(0, .026, 0);
            if ("vault".equals(clip)) stack.translate(0, 0, Combat.LAND_Z);
            var mark = new LynxClientMarks(stack, source);
            switch (clip) {
                case "arc" -> mark.sweep(ticks >= Combat.active(clip));
                case "pendulum" -> mark.lane(ticks >= Combat.active(clip));
                case "vault" -> mark.landing(ticks);
            }
        } finally {
            stack.popPose();
        }
    }

    private void vertex(double x, double z, int color) {
        mesh.addVertex(transform, (float)x, 0, (float)z).setColor(color);
    }

    /** Radial strip in preview space. Positive angle goes from forward to +X. */
    private void band(double inner, double outer, double start, double end, int steps, int color) {
        double x = Math.sin(start), z = Math.cos(start);
        for (int i = 1; i <= steps; i++) {
            double theta = start + (end - start) * i / steps;
            double nx = Math.sin(theta), nz = Math.cos(theta);
            vertex(inner*x, inner*z, color);
            vertex(outer*x, outer*z, color);
            vertex(outer*nx, outer*nz, color);
            vertex(inner*nx, inner*nz, color);
            x = nx; z = nz;
        }
    }

    private void sweep(boolean striking) {
        double core=Combat.ARC_CORE, o=Combat.ARC_R, a=Combat.ARC_A, b=Combat.ARC_B;
        int line = striking ? HOT : COLD, fill = striking ? WARM_FILL : COOL_FILL;
        // The entire disk at the paws is dangerous. Outline only its exposed
        // rear edge: a bright line across the sector would imply a safe pocket.
        band(0, core-.06, b, a+Math.TAU, 48, fill);
        band(core-.06, core, b, a+Math.TAU, 48, line);
        band(0, o-.065, a+.025, b-.025, 48, fill);
        band(o-.065, o, a, b, 48, line);
        band(0, core, a, a+.025, 1, fill);
        band(0, core, b-.025, b, 1, fill);
        band(core, o-.065, a, a+.025, 1, line);
        band(core, o-.065, b-.025, b, 1, line);
    }

    private void stripe(double left, double right, double near, double far, int color) {
        double s=Combat.LANE_SLOPE;
        vertex(left+s*near, near, color);
        vertex(left+s*far, far, color);
        vertex(right+s*far, far, color);
        vertex(right+s*near, near, color);
    }

    private void lane(boolean striking) {
        int line = striking ? HOT : COLD;
        double w = Combat.LANE_HALF, z = Combat.LANE_END;
        stripe(-w+.06, w-.06, .06, z-.06, striking ? WARM_FILL : COOL_FILL);
        stripe(-w, -w+.06, 0, z, line);
        stripe(w-.06, w, 0, z, line);
        stripe(-w+.06, w-.06, 0, .06, line);
        stripe(-w+.06, w-.06, z-.06, z, line);
    }

    private void landing(double ticks) {
        int warn = Combat.warn("vault"), active = Combat.active("vault");
        boolean striking = ticks >= active;
        boolean flash = ticks < warn+2;
        double radius = Combat.LAND_R, width = flash || striking ? .115 : .060;
        double countdown = (radius-width) * Math.clamp((ticks-warn)/(active-warn), 0, 1);
        band(0, Math.max(0, countdown-.035), 0, Math.TAU, 96, striking ? WARM_FILL : 0x680780ff);
        band(Math.max(0, countdown-.035), countdown, 0, Math.TAU, 96, FLASH);
        band(countdown, radius-width, 0, Math.TAU, 96, 0x33086dea);
        band(radius-width, radius, 0, Math.TAU, 96, striking ? HOT : flash ? FLASH : COLD);
        for (int i=0; i<8; i++) {
            double a = i * Math.PI/4;
            band(radius, radius+.125, a-.022, a+.022, 1, FLASH);
        }
    }
}
