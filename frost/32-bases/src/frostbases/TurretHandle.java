package frostbases;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Two real rear controls in the exposed face of the pedestal. Shared by
 * the server and the client's small corner marks. Series never change reach. */
public final class TurretHandle {
    private TurretHandle(){}
    private static final ControlFace.Target PIN=new ControlFace.Target(ControlFace.RETURN,4.7,5.3,1.8,4.5,4.8,0);
    private static final ControlFace.Target TRAY=new ControlFace.Target(ControlFace.RETURN,10.8,5.3,1.8,5.7,5.1,0);

    public static ControlFace.Target pick(PowerNode n,Vec3 eye,BlockHitResult hit){
        if(!n.type().turret() || hit==null || !hit.getBlockPos().equals(n.getBlockPos()))return null;
        var back=n.front().getOpposite();
        var out=Vec3.atLowerCornerOf(back.getNormal());
        var centre=Vec3.atCenterOf(n.getBlockPos());
        if(hit.getDirection()!=back && hit.getDirection()!=net.minecraft.core.Direction.UP ||
            eye.subtract(centre).dot(out)<.43 || hit.getLocation().subtract(centre).dot(out)<.22)return null;
        // The central cable plug sits between the controls on all six models.
        // Neither the interlock nor ammunition can be operated through it.
        var local=hit.getLocation().subtract(centre);
        if(local.dot(out)>.374 && local.y>=-.25 &&
            Math.abs(local.x*out.z-local.z*out.x)<=1.41/16.)return null;
        var pt=ControlFace.project(n.getBlockPos(),back,eye,hit.getLocation(),PIN.z());
        if(pt.y()<1 || pt.y()>8.7 || pt.x()<1 || pt.x()>15)return null;
        return pt.x()<7.65?PIN:TRAY;
    }

    // A connected cable may cover the centre line while both controls
    // remain in reach. Check the real casing, including the cable outline.
    static boolean reaches(PowerNode n,ServerPlayer p,double max){
        var eye=p.getEyePosition();
        var centre=n.getBlockPos().getCenter();
        var back=n.front().getOpposite();
        var out=Vec3.atLowerCornerOf(back.getNormal());
        if(eye.subtract(centre).dot(out)<.43)return false;
        var across=Vec3.atLowerCornerOf(back.getClockWise().getNormal());
        var panel=centre.add(out.scale(5.9/16.)).add(0,-2.7/16.,0);
        for(int sign=-1;sign<=1;sign+=2){
            var end=panel.add(across.scale(sign*.25));
            if(eye.distanceToSqr(end)>max*max)continue;
            var hit=p.level().clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            if(hit.getType()==HitResult.Type.BLOCK && pick(n,eye,hit)!=null)return true;
        }
        return false;
    }
}
