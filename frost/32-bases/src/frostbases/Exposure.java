package frostbases;

import net.minecraft.core.*;
import net.minecraft.world.level.*;
import static frostbases.PowerNode.State.*;

/** Once per second per machine, staggered across ticks. An unloaded horizon is not free wind. */
record Exposure(int available, PowerNode.State status) {
    static Exposure measure(PowerNode node) {
        var world = node.getLevel();
        var pos = node.getBlockPos();
        boolean wind = node.type() == PowerType.WIND;
        var origin = wind ? pos.above(3) : pos;
        var sky = origin.above();
        if (!world.dimensionType().hasSkyLight() || !world.canSeeSky(sky))
            return new Exposure(0, COVERED);
        float rain = world.getRainLevel(1), thunder = world.getThunderLevel(1);
        int peak = node.type().output();
        if (!wind) {
            double sun = Math.cos(world.getSunAngle(1));
            if (sun <= .04) return new Exposure(0, NIGHT);
            double sunlight = world.getBrightness(LightLayer.SKY, sky)/15d * sun;
            double efficiency = sunlight * (1 - .63*rain) * (1 - .65*thunder);
            return new Exposure(Math.max(1, (int)Math.round(peak * efficiency)), READY);
        }
        // The rotor must turn freely. Beyond it each independent clear approach improves output.
        var cursor = new BlockPos.MutableBlockPos();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            cursor.setWithOffset(origin, x, 0, z);
            if (!world.hasChunkAt(cursor) || !world.isEmptyBlock(cursor)) return new Exposure(0, JAMMED);
        }
        int open = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int steps = 2;
            for (; steps <= 5; steps++) {
                cursor.setWithOffset(origin, side.getStepX()*steps, 0, side.getStepZ()*steps);
                if (!world.hasChunkAt(cursor) || !world.isEmptyBlock(cursor)) break;
            }
            if (steps > 5) open++;
        }
        if (open == 0) return new Exposure(0, SHELTERED);
        double height = Math.clamp((origin.getY()-40d)/(Rules.WIND_HEIGHT.get()-40d), 0, 1);
        double efficiency = (.27 + .73*height) * (.68 + .2*rain + .12*thunder) * (open/4d);
        return new Exposure(Math.max(1, (int)Math.round(peak * efficiency)), open < 3 ? SHELTERED : READY);
    }
}
