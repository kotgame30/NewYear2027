package groundwork;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Minecraft's own collision ray, not a flood-fill through connected fog. */
final class AtlasSight {
    private static final AABB STEP=new AABB(.25,0,.25,.75,.98,.75);

    static int[] sampleVisible(BlockGetter level,BlockPos from,Vec3 eyes,CollisionContext context,
                               java.util.function.Predicate<BlockPos> permitted){
        int r=AtlasSurvey.RADIUS,n=0;
        var positions=new int[(r*2+1)*(r*2+1)*2];
        for(int dist=0;dist<=r*r;dist++)for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){
            if(dx*dx+dz*dz!=dist)continue;
            var at=from.offset(dx,0,dz);
            if(!permitted.test(at) || !exposed(level,from,at,eyes,context))continue;
            positions[n++]=at.getX();positions[n++]=at.getZ();
        }
        return java.util.Arrays.copyOf(positions,n);
    }

    static boolean exposed(BlockGetter level,BlockPos from,BlockPos at,Vec3 eyes,CollisionContext context){
        if(at.equals(from))return true;
        if(obstructs(level,at,context) || obstructs(level,at.above(),context)
                || level.getBlockState(at.below()).getCollisionShape(level,at.below(),context).isEmpty())return false;
        if(!level.getFluidState(at).isEmpty())return false;
        var end=new Vec3(at.getX()+.5,at.getY()+.65,at.getZ()+.5);
        return level.clip(new ClipContext(eyes,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,context)).getType()
            ==HitResult.Type.MISS;
    }
    private static boolean obstructs(BlockGetter level,BlockPos p,CollisionContext context){
        for(var box:level.getBlockState(p).getCollisionShape(level,p,context).toAabbs())
            if(box.intersects(STEP))return true;
        return false;
    }
    private AtlasSight(){}
}
