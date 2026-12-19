package fw.lynx;

import java.util.List;
import java.util.function.Function;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.math.MathValue;

/** Seek the linear Bedrock channels at the synchronized server time. A newly
 * tracking viewer can see a vault halfway through, never a fresh windup.
 * GeckoLib has already converted the rotations to signed radians. */
final class LynxClientPose {
    private LynxClientPose() {}

    static void seek(Animation clip, double tick, Iterable<GeoBone> bones,
                     Function<String, GeoBone> lookup) {
        // This rig has no bind rotations or pose scale. Unkeyed channels are neutral.
        for (GeoBone b : bones) {
            b.updateRotation(0, 0, 0);
            b.updatePosition(0, 0, 0);
        }
        for (var track : clip.boneAnimations()) {
            GeoBone b = lookup.apply(track.boneName());
            if (b == null) continue;
            var r = track.rotationKeyFrames();
            var p = track.positionKeyFrames();
            if (!r.xKeyframes().isEmpty())
                b.updateRotation(value(r.xKeyframes(), tick), value(r.yKeyframes(), tick), value(r.zKeyframes(), tick));
            if (!p.xKeyframes().isEmpty())
                b.updatePosition(value(p.xKeyframes(), tick), value(p.yKeyframes(), tick), value(p.zKeyframes(), tick));
        }
    }

    private static float value(List<Keyframe<MathValue>> keys, double tick) {
        for (int i = 0; i < keys.size(); ++i) {
            var key = keys.get(i);
            if (key.length() > 0 && tick <= key.length()) {
                double from = key.startValue().get();
                double to = key.endValue().get();
                return (float)(from + (to - from) * Math.max(0, tick) / key.length());
            }
            tick -= key.length();
        }
        return keys.isEmpty() ? 0 : (float)keys.getLast().endValue().get();
    }
}
