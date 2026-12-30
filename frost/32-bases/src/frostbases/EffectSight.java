package frostbases;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Opaque cover and unloaded chunks, shared by transient visual packets.
 * Callers already restrict distance. Never acquire a chunk for an effect. */
final class EffectSight {
    private EffectSight(){}
    static boolean clear(ServerPlayer p,Vec3 eye,Vec3 point){
        int x0=p.getBlockX()>>4,z0=p.getBlockZ()>>4;
        int x1=net.minecraft.util.Mth.floor(point.x)>>4,z1=net.minecraft.util.Mth.floor(point.z)>>4;
        var level=p.serverLevel();
        for(int x=Math.min(x0,x1);x<=Math.max(x0,x1);x++)
            for(int z=Math.min(z0,z1);z<=Math.max(z0,z1);z++)if(!level.hasChunk(x,z))return false;
        var hit=level.clip(new ClipContext(eye,point,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS || hit.getLocation().distanceToSqr(point)<.0025;
    }
}
