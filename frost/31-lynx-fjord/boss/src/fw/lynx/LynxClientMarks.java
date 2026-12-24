package fw.lynx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;

/** Floor warnings on the floor and raised surfaces of E2. Vertices are supplied to
 * the ordinary depth-tested world buffer, so walls continue to hide them. */
final class LynxClientMarks {
    private static final int COLD = 0xc693e8ff, HOT = 0xf5ffc882, FLASH = 0xffe6ffff;
    private static final int COOL_FILL = 0x322c86bc, WARM_FILL = 0x50f18a30;
    private final VertexConsumer mesh;
    private final Matrix4f transform;

    private final Vec3 origin;
    private final double cos,sin,forward;
    private final List<TopProjection.Face> tops=new ArrayList<>(2);
    private final TopProjection projection=new TopProjection();
    private int index;

    private LynxClientMarks(PoseStack stack,VertexConsumer source,String clip,float yaw,Level level,Vec3 start){
        mesh=source;
        transform=stack.last().pose();
        origin=start;
        cos=Math.cos(Math.toRadians(yaw));sin=Math.sin(Math.toRadians(yaw));
        forward="vault".equals(clip)?Combat.LAND_Z:0;
        double x=start.x-forward*sin,z=start.z+forward*cos;
        double r=Night.rush(clip)?8.4:clip.equals("bell")?6:forward>0?Combat.LAND_R+.15:4;
        var pos=new BlockPos.MutableBlockPos();
        for(int i=(int)Math.floor(x-r);i<=x+r;i++)for(int j=(int)Math.floor(z-r);j<=z+r;j++){
            pos.set(i,Arena.Y,j);
            var state=level.getBlockState(pos);
            if(state.isAir())continue;
            var shape=state.getCollisionShape(level,pos);
            if(shape.isEmpty())continue;
            var above=pos.above();
            if(!level.getBlockState(above).getCollisionShape(level,above).isEmpty())continue;
            var box=shape.bounds();
            if(box.maxY>1.001)continue;
            tops.add(new TopProjection.Face(i+box.minX,j+box.minZ,i+box.maxX,j+box.maxZ,box.maxY));
        }
    }

    static boolean visible(String clip, double ticks) {
        return switch (clip) {
            case "rush" -> ticks<27;
            case "retrace" -> ticks<46;
            case "bell" -> ticks<44;
            case "brace" -> ticks<18;
            case "riposte" -> ticks<16;
            case "arc", "pendulum", "vault" -> ticks >= Combat.warn(clip) && ticks < Combat.off(clip);
            default -> false;
        };
    }

    static void draw(PoseStack stack, VertexConsumer source, String clip, float yaw, double ticks, Level level, Vec3 start,Night.Charge path) {
        stack.pushPose();
        try {
            stack.translate(0, Arena.Y-start.y+.026, 0);
            var mark=new LynxClientMarks(stack,source,clip,yaw,level,start);
            switch (clip) {
                case "arc" -> mark.sweep(ticks >= Combat.active(clip));
                case "pendulum" -> mark.lane(ticks >= Combat.active(clip));
                case "vault" -> mark.landing(ticks);
                case "rush","retrace" -> mark.trail(ticks,path,"retrace".equals(clip));
                case "bell" -> {
                    if(ticks<Night.BELL+1)mark.pulse(Night.INNER,Night.OUTER,ticks/Night.BELL);
                    else mark.pulse(0,Night.INNER,(ticks-Night.BELL-1)/(Night.CORE-Night.BELL-1.));
                }
                case "riposte" -> mark.pulse(0,Night.SPIN,ticks/Night.RIPOSTE);
                case "brace" -> {
                    for(int i=0;i<12;i++)
                        mark.band(1.0,1.14,i*Math.PI/6,i*Math.PI/6+.30,5,HOT);
                }
            }
        } finally {
            stack.popPose();
        }
    }

    private void pulse(double inner,double outer,double fraction){
        double u=Math.clamp(fraction,0,1),p=inner+(outer-inner-.11)*(1-u);
        int color=u>=1?HOT:COLD;
        band(inner,outer,0,Math.TAU,68,u>=1?WARM_FILL:COOL_FILL);
        band(outer-.075,outer,0,Math.TAU,68,color);
        if(inner>0)band(inner,inner+.075,0,Math.TAU,52,color);
        band(p,p+.1,0,Math.TAU,68,FLASH);
    }
    private void rect(double a,double b,double from,double to,int color){
        if(to<=from)return;
        vertex(a,from,color);vertex(a,to,color);vertex(b,to,color);vertex(b,from,color);
    }
    private void trail(double t,Night.Charge path,boolean second){
        boolean echo=second&&t>=Night.BRAKE+1;
        if(!echo&&!path.live(t))return;
        double w=echo?Night.RETURN:Night.HALF,far=path.limit()+Night.TIP;
        double past=echo?0:Math.max(0,path.at(t-1)-.38);
        int color=echo?0xfff6b36a:COLD;
        rect(-w,w,past,far,echo?0x34ed9438:COOL_FILL);
        for(int i:new int[]{-1,1})rect(i*w-.04,i*w+.04,past,far,color);
        for(double z:new double[]{past,far})rect(-w,w,z-.035,z+.035,color);
        if(echo){
            double u=Math.clamp((t-27)/(Night.ECHO-27.),0,1);
            rect(-w,w,0,far*u,u>=1?WARM_FILL:0x46ffc679);
            rect(-w,w,far*u-.1,far*u,FLASH);
        }else if(t>=Night.RUN){
            rect(-w,w,past,Math.min(far,path.at(t)+Night.TIP),WARM_FILL);
        }else{
            for(double z=far*t/Night.RUN;z<far-.3;z+=far+1)for(int i:new int[]{-1,1}){
                vertex(0,z+.29,FLASH);vertex(i*.37,z,FLASH);
                vertex(i*.37,z+.10,FLASH);vertex(0,z+.39,FLASH);
            }
            rect(-w,w,0,far*t/Night.RUN,0x305cbade);
        }
    }

    private void vertex(double x, double z, int color) {
        double dx=x*cos-(z+forward)*sin,dz=x*sin+(z+forward)*cos;
        mesh.addVertex(transform,(float)dx,0,(float)dz).setColor(color);
        if(tops.isEmpty())return;
        projection.corner(index++,origin.x+dx,origin.z+dz);
        if(index<4)return;
        index=0;
        for(int f=0;f<tops.size();f++){
            var face=tops.get(f);
            int n=projection.clip(face);
            for(int i=1;i+1<n;i++){
                raised(0,face.h(),color);
                raised(i,face.h(),color);
                raised(i+1,face.h(),color);
                raised(i+1,face.h(),color);
            }
        }
    }
    private void raised(int i,double h,int color){
        mesh.addVertex(transform,(float)(projection.x(i)-origin.x),(float)h,
                       (float)(projection.z(i)-origin.z)).setColor(color);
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
        band(0, Math.max(0, countdown-.035), 0, Math.TAU, 96, striking ? WARM_FILL : 0x38389ab8);
        band(Math.max(0, countdown-.035), countdown, 0, Math.TAU, 96, FLASH);
        band(countdown, radius-width, 0, Math.TAU, 96, 0x19348aa9);
        band(radius-width, radius, 0, Math.TAU, 96, striking ? HOT : flash ? FLASH : COLD);
        for (int i=0; i<8; i++) {
            double a = i * Math.PI/4;
            band(radius, radius+.125, a-.022, a+.022, 1, FLASH);
        }
    }
}
