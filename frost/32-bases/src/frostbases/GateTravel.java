package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static frostbases.PowerType.*;

/** The same transform drives the renderer and both sides of the use ray.
 * Local x points to the viewer's left, z into the wall. The root cell is [0,1].
 * The second cell of a double gate is [-1,0]. Nothing is placed in neighbouring cells. */
public final class GateTravel {
    private GateTravel() {}
    public static final double AXLE_X=.88, AXLE_Z=.51;
    // The inside of a metal doorway cannot see the leaf that parks outside.
    // These dimensions are shared with the retracting ring, yoke and chain.
    public static final double PULL_X=.778, PULL_TOP=1.838, LOOP_HEIGHT=4.7/16;
    public static double drop(float progress) { return .534*ease((progress-.06)/.83); }
    public record Transform(double slide,double lift,float angle) {}
    public record Hit(PowerNode node,Vec3 point,float progress,double distance) {}

    private static double ease(double f) {
        double u=Math.clamp(f,0,1);
        return u*u*(3-2*u);
    }
    public static Transform transform(PowerType type,boolean mirror,boolean second,double t) {
        // Hold both faces against the keeper while the drawbar retracts.
        // This same travel is used for picking and for a moving leaf.
        double released=(t-.19)/.81;
        if (type==HATCH) return new Transform(0,0,(float)(88*ease(released)));
        if (type==SECRET) return new Transform((mirror?-.86:.86)*ease((t-.18)/.82),
            (second?.159:-.159)*ease(t/.29),0);
        boolean toRight=second || type==LOCK && mirror;
        return new Transform((toRight?-.899:.899)*ease((released-.065)/.935),-.808*ease(released/.37),0);
    }

    private static final AABB SINGLE=new AABB(.069,.024,.293,.931,1.9,.682);
    private static final AABB LEFT=new AABB(-.004,.024,.265,.88,1.9,.69);
    private static final AABB RIGHT=new AABB(-.88,.024,.265,.004,1.9,.69);
    // Keep the two veneers independent. The parked door cannot be used through the wall.
    private static final AABB FACE=new AABB(0,0,-.011,1,2,.125);
    private static final AABB BACK=new AABB(0,0,.875,1,2,1.011);
    private static final AABB[] PULLS={
        new AABB(.01,.70,-.139,.209,1.22,0), new AABB(.01,.70,1,.209,1.22,1.139),
        new AABB(.791,.70,-.139,.99,1.22,0), new AABB(.791,.70,1,.99,1.22,1.139)
    };
    // Stand-off pulls on the five replaceable facings sit forward of
    // the slab on both sides. A grazing click should land on the moving
    // grip, without enlarging the whole door or stealing clicks behind it.
    private static AABB handle(double x,boolean back) {
        return new AABB((x-.1)/16,11.47/16,(back?10.91:3.24)/16,(x+1.36)/16,
                16.85/16,(back?12.53:4.69)/16);
    }
    private static final AABB[] TRIM_HANDLES={
        handle(2.68,false),handle(2.68,true),
        handle(1.34,false),handle(1.34,true),
        handle(-2.6,false),handle(-2.6,true)
    };
    /** Untransformed solid used by the fitting guide and the actual close action. */
    public static AABB outline(PowerType type,boolean second) {
        if (type==SECRET) return second?BACK:FACE;
        return type==SHUTTER?(second?RIGHT:LEFT):SINGLE;
    }
    private static Vec3 local(Vec3 p,BlockPos origin,Direction front) {
        double x=p.x-origin.getX()-.5,z=p.z-origin.getZ()-.5;
        return new Vec3(.5-x*front.getStepZ()+z*front.getStepX(),p.y-origin.getY(),
            .5-x*front.getStepX()-z*front.getStepZ());
    }
    private static Vec3 unpose(Vec3 p,Transform t) {
        if (t.angle==0) return p.subtract(t.slide,0,t.lift);
        double a=Math.toRadians(t.angle), co=Math.cos(a), si=Math.sin(a);
        double x=p.x-AXLE_X,z=p.z-AXLE_Z;
        return new Vec3(AXLE_X+x*co-z*si,p.y,AXLE_Z+z*co+x*si);
    }
    private static double intersect(AABB box,Vec3 a,Vec3 b,double best) {
        if (box.contains(a)) return best; // never catch a ray leaving a panel at eye height
        var contact=box.clip(a,b);
        return contact.isPresent()?Math.min(best,a.distanceTo(contact.get())):best;
    }
    public static Hit trace(PowerNode n,float progress,Vec3 eye,Vec3 end) {
        if (!n.type().door() || n.isRemoved() || !GateBlock.open(n.getBlockState())) return null;
        Direction front=n.front();
        Vec3 start=local(eye,n.getBlockPos(),front),stop=local(end,n.getBlockPos(),front);
        double best=Double.POSITIVE_INFINITY;
        var type=n.type();
        int count=type==SHUTTER || type==SECRET?2:1;
        for (int i=0;i<count;i++) {
            Transform t=transform(type,n.mirrored(),i!=0,progress);
            Vec3 a=unpose(start,t),b=unpose(stop,t);
            best=intersect(outline(type,i!=0),a,b,best);
            if (type==SECRET) best=intersect(PULLS[(n.mirrored()?2:0)+i],a,b,best);
            else if (GateBlock.skin(n.getBlockState())!=0) {
                int grip=type==SHUTTER ? 2+i*2 : 0;
                best=intersect(TRIM_HANDLES[grip],a,b,best);
                best=intersect(TRIM_HANDLES[grip+1],a,b,best);
            }
        }
        if (type.electric()) {
            double top=PULL_TOP-drop(progress);
            for (int i=0;i<count;i++) {
                double x=i==0?PULL_X:-PULL_X;
                best=intersect(new AABB(x-.145,top-LOOP_HEIGHT,.805,x+.145,top,.938),start,stop,best);
                if (top<PULL_TOP)
                    best=intersect(new AABB(x-.069,top,.83,x+.069,PULL_TOP,.891),start,stop,best);
            }
        }
        if (!Double.isFinite(best)) return null;
        Vec3 contact=eye.add(end.subtract(eye).normalize().scale(best));
        return new Hit(n,contact,progress,best);
    }
}
