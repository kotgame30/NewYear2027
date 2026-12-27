package fw.witchvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Short-lived, camera-safe geometry in model coordinates. All facets share the white
 * texel reserved by pack_witch.py. No particle entities or client tick handlers. */
final class WitchFrost {
    static final int DEEP=0x14356D, BLUE=0x2F86CE, TEAL=0x45DFE9, SKY=0x8DEFFF;
    static final int ICE=0xDEFFFF, WHITE=0xF5FFFF, HOAR=0xB9B8FF;
    static final double TAU = Math.PI * 2;
    private static final float UV = 1.5f/1024;
    private static final Vec3 UP = new Vec3(0,1,0), EAST = new Vec3(1,0,0);
    private final Matrix4f matrix;
    private final VertexConsumer out;

    static WitchFrost open(PoseStack pose, MultiBufferSource buffers) {
        return new WitchFrost(pose.last().pose(), buffers.getBuffer(RenderType.entityTranslucentEmissive(WitchRender.ATLAS)));
    }

    WitchFrost(Matrix4f matrix, VertexConsumer out) {
        this.matrix = matrix;
        this.out = out;
    }

    static double sat(double x) { return Math.min(1,Math.max(0,x)); }
    static double ease(double x) { x=sat(x); return x*x*(3-2*x); }
    static double gate(double f,double a,double b,double c,double d) {
        return ease((f-a)/(b-a))*ease((d-f)/(d-c));
    }
    static Vec3 radial(Vec3 c,double angle,double radius,double height) {
        return c.add(Math.sin(angle)*radius,height,Math.cos(angle)*radius);
    }
    static Vec3 vertical(Vec3 c,double angle,double radius) {
        return c.add(Math.sin(angle)*radius,Math.cos(angle)*radius,0);
    }

    /** Place a small glint on the near surface of its prop. The current entity
     * transform is rigid, so its rotation transpose maps the eye ray back to local axes. */
    Vec3 front(Vec3 p,double offset) {
        double x=p.x+matrix.m00()*matrix.m30()+matrix.m01()*matrix.m31()+matrix.m02()*matrix.m32();
        double y=p.y+matrix.m10()*matrix.m30()+matrix.m11()*matrix.m31()+matrix.m12()*matrix.m32();
        double z=p.z+matrix.m20()*matrix.m30()+matrix.m21()*matrix.m31()+matrix.m22()*matrix.m32();
        double w=-offset/Math.max(.4,Math.sqrt(x*x+y*y+z*z));
        return p.add(x*w,y*w,z*w);
    }

    private void vertex(Vec3 p,int rgb,double opacity) {
        float x=(float)p.x,y=(float)p.y,z=(float)p.z;
        // Already in camera space after the model matrix. Taper each vertex, including
        // close-range melee and first-person particles, before crossing the near plane.
        float a=matrix.m00()*x+matrix.m10()*y+matrix.m20()*z+matrix.m30();
        float b=matrix.m01()*x+matrix.m11()*y+matrix.m21()*z+matrix.m31();
        float c=matrix.m02()*x+matrix.m12()*y+matrix.m22()*z+matrix.m32();
        double alpha=opacity*ease((a*a+b*b+c*c-.055)/.95);
        out.addVertex(a,b,c).setColor(rgb>>16,(rgb>>8)&255,rgb&255,(int)(255*sat(alpha)+.5))
            .setUv(UV,UV).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
    }

    void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,int end,double start,double finish) {
        if (Math.max(start,finish)<.01 || !Double.isFinite(a.y+b.y+c.y+d.y)) return;
        vertex(a,rgb,start);vertex(b,rgb,start);vertex(c,end,finish);vertex(d,end,finish);
    }

    void floor(Vec3 a,Vec3 b,double w0,double w1,int color,double alpha) {
        if (alpha<.01 || !Double.isFinite(a.y+b.y)) return;
        Vec3 n=new Vec3(a.z-b.z,0,b.x-a.x).normalize();
        Vec3 s=n.scale(w0/2), e=n.scale(w1/2);
        quad(a.subtract(s),a.add(s),b.add(e),b.subtract(e),color,color,alpha,alpha);
    }

    /** Tapered needle of light visible from either side. Width is the full across-axis span. */
    void ray(Vec3 a,Vec3 b,double w0,double w1,int color,int end,double alpha,double fade) {
        if (Math.max(alpha,fade)<.01 || !Double.isFinite(a.y+b.y)) return;
        Vec3 dir=b.subtract(a).normalize();
        Vec3 r=dir.cross(Math.abs(dir.y)<.8 ? UP : EAST).normalize();
        Vec3 s=r.scale(w0/2), e=r.scale(w1/2);
        quad(a.subtract(s),a.add(s),b.add(e),b.subtract(e),color,end,alpha,fade);
        Vec3 u=r.cross(dir);
        s=u.scale(w0*.5); e=u.scale(w1*.5);
        quad(a.subtract(s),a.add(s),b.add(e),b.subtract(e),color,end,alpha*.8,fade*.8);
    }

    /** Fluted dark base and a white knife-edge: also legible against snowy terrain. */
    void thorn(Vec3 start,Vec3 tip,double radius,double alpha) {
        if (alpha<.01 || radius<.001 || !Double.isFinite(start.y+tip.y)) return;
        Vec3 dir=tip.subtract(start).normalize();
        Vec3 u=dir.cross(Math.abs(dir.y)<.8 ? UP : EAST).normalize().scale(radius);
        Vec3 v=u.cross(dir).scale(.76), middle=start.lerp(tip,.22);
        Vec3 a=middle.add(u), b=middle.add(v), c=middle.subtract(u), d=middle.subtract(v);
        quad(a,b,tip,tip,DEEP,BLUE,alpha,alpha);
        quad(b,c,tip,tip,BLUE,SKY,alpha,alpha);
        quad(c,d,tip,tip,TEAL,WHITE,alpha,alpha);
        quad(d,a,tip,tip,DEEP,ICE,alpha,alpha);
        quad(a,b,start,start,BLUE,DEEP,alpha,.65*alpha);
        quad(b,c,start,start,SKY,DEEP,alpha,.65*alpha);
        quad(c,d,start,start,TEAL,BLUE,alpha,.65*alpha);
        quad(d,a,start,start,DEEP,BLUE,alpha,.65*alpha);
    }

    void star(Vec3 p,double size,int tint,double alpha) {
        if (alpha<.01 || size<.001) return;
        Vec3 top=p.add(0,size,0), bottom=p.add(0,-size,0);
        Vec3 left=p.add(-size*.67,0,0), right=p.add(size*.67,0,0);
        ray(p,top,size*.32,0,WHITE,tint,alpha,0);
        ray(p,bottom,size*.32,0,WHITE,tint,alpha,0);
        ray(p,left,size*.2,0,ICE,tint,.9*alpha,0);
        ray(p,right,size*.2,0,ICE,tint,.9*alpha,0);
    }

    /** Vertical interrupted iris with an inward-pointing cut on alternating ribs. */
    void iris(Vec3 p,double r,double angle,int sides,int color,double alpha) {
        if (alpha<.01 || r<.005) return;
        for (int i=0;i<sides;i++) {
            double a=angle+i*TAU/sides,b=a+.88*TAU/sides;
            double gap=(i%2==0 ? .8 : .93);
            quad(vertical(p,a,r),vertical(p,a,r*gap),vertical(p,b,r*.98),vertical(p,b,r),
                 color,ICE,alpha,alpha*.75);
        }
    }
}
