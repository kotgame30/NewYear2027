package fw.aware;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;

/** Low-poly equipment drawn in the player's hand layer, with depth writes.
 * Nothing is added to the inventory. Coordinates are in blocks. */
final class DefenseGear {
    static final Vec3 Z=new Vec3(0,0,1);
    static final int COLD=0x516886,STEEL=0x95b0ce,EDGE=0xd7f6ff,BLACK=0x1b2239;
    static final int HIDE=0x682333,RED=0xb52638,BRASS=0xb96e24,LIGHT=0xffcc68,BONE=0xffe6bb;
    static final RenderType SOLID=RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));
    final VertexConsumer mesh;
    final PoseStack.Pose matrix;
    final int light;
    DefenseGear(PoseStack pose,MultiBufferSource src,int light){
        this.mesh=src.getBuffer(SOLID);this.matrix=pose.last();
        this.light=LightTexture.pack(max(10,LightTexture.block(light)),max(8,LightTexture.sky(light)));
    }
    static int shade(int rgb,double amount){
        return ((int)min(255,((rgb>>16)&255)*amount)<<16)|((int)min(255,((rgb>>8)&255)*amount)<<8)|(int)min(255,(rgb&255)*amount);
    }
    void v(Vec3 p,int rgb){
        mesh.addVertex(matrix.pose(),(float)p.x,(float)p.y,(float)p.z).setColor(rgb|0xff000000).setUv(.5f,.5f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0,1,0);
    }
    void flat(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb){v(a,rgb);v(b,rgb);v(c,rgb);v(d,rgb);}
    void tri(Vec3 a,Vec3 b,Vec3 c,int rgb){flat(a,b,c,c,rgb);}
    void ribbon(Vec3 a,Vec3 b,Vec3 w,int rgb){flat(a.add(w),b.add(w),b.subtract(w),a.subtract(w),rgb);}
    static Vec3 normal(Vec3 axis,Vec3 reference){
        Vec3 n=reference.subtract(axis.scale(axis.dot(reference)));
        return n.lengthSqr()<.0001?side(axis):n.normalize();
    }
    // A broad, clipped square profile fits the blocky hands and armor sleeves.
    static final double[] BX={-.74,.74,1,1,.74,-.74,-1,-1},BY={1,1,.74,-.74,-1,-1,-.74,.74};
    static final double[] TONE={1,.84,.69,.78,.62,.9,.82,1.18};
    static Vec3 point(Vec3 c,Vec3 a,Vec3 b,double w,double h,int s){
        return c.add(a.scale(BX[s]*w)).add(b.scale(BY[s]*h));
    }
    void band(Vec3 c,Vec3 arm,Vec3 across,Vec3 up,double d0,double d1,double r0,double r1,int metal){
        var a=c.add(arm.scale(d0));var b=c.add(arm.scale(d1));
        for(int i=0;i<8;i++){
            int n=(i+1)&7;
            flat(point(a,across,up,r0,r0,i),point(a,across,up,r0,r0,n),point(b,across,up,r1,r1,n),point(b,across,up,r1,r1,i),shade(metal,TONE[i]));
        }
    }
    void stud(Vec3 c,Vec3 along,Vec3 across,Vec3 normal,double r,int color){
        Vec3 a=along.scale(r),b=across.scale(r),top=c.add(normal.scale(r*.5));
        tri(c.add(a),c.add(b),top,shade(color,1.15));tri(c.add(b),c.subtract(a),top,color);
        tri(c.subtract(a),c.subtract(b),top,shade(color,.62));tri(c.subtract(b),c.add(a),top,shade(color,.84));
    }
    void spike(Vec3 c,Vec3 along,Vec3 across,Vec3 up,double len,double width){
        var apex=c.add(up.scale(len)).add(along.scale(len*.38));
        Vec3 a=along.scale(width),b=across.scale(width);
        tri(c.add(a),c.add(b),apex,EDGE);tri(c.add(b),c.subtract(a),apex,STEEL);
        tri(c.subtract(a),c.subtract(b),apex,COLD);tri(c.subtract(b),c.add(a),apex,0xacc7dd);
        var ridge=c.add(a);
        tri(apex,ridge,ridge.add(b.scale(.25)),WHITE);
    }
    void bracer(Vec3 hand,Vec3 towards,Vec3 top,double s,int id,double grow,double t){
        Vec3 a=towards.normalize(),b=normal(a,top),w=a.cross(b).normalize();
        boolean thorn=id==113,ward=id==111;
        int coat=thorn?HIDE:ward?0x483766:0x18385b;
        int trim=thorn?RED:ward?0xaf79ef:0x52caed;
        int metal=thorn?0x6a7397:ward?0x685489:0x617b9f;
        double[] y={-.37,-.35,-.32,-.297,-.28,-.228,-.21,-.19,-.141,-.122,-.102,-.052,-.038,-.014,.016,.027};
        double[] r={.116,.162,.162,.15,.154,.16,.148,.154,.16,.147,.152,.159,.16,.151,.149,.112};
        int[] c={BRASS,LIGHT,BRASS,BLACK,coat,COLD,BLACK,metal,STEEL,coat,metal,EDGE,BLACK,trim,BRASS};
        for(int i=0;i<c.length;i++)band(hand,a,w,b,y[i]*s,y[i+1]*s,r[i]*s,r[i+1]*s,c[i]);
        for(int i=-1;i<=1;i+=2){
            Vec3 n=w.scale(i);
            stud(hand.add(a.scale(-.258*s)).add(n.scale(.158*s)),a,b,n,.031*s,LIGHT);
            stud(hand.add(a.scale(-.073*s)).add(n.scale(.157*s)),a,b,n,.023*s,LIGHT);
        }
        if(thorn){
            for(int i=0;i<3;i++){
                double q=ease((grow-.11*i)/.77);
                Vec3 pos=hand.add(a.scale((-.283+.105*i)*s)).add(b.scale(.155*s));
                stud(pos,a,w,b,.054*s,BLACK);
                if(q>.01)spike(pos,a,w,b,(i==1?.242:.188)*q*s,.051*s);
            }
            for(int k:new int[]{-1,1}){
                var n=b.add(w.scale(.95*k)).normalize();
                Vec3 v=hand.add(a.scale(-.135*s)).add(n.scale(.18*s));
                spike(v,a,a.cross(n),n,.115*s*grow,.04*s);
            }
        }else{
            Vec3 pos=hand.add(a.scale(-.16*s)).add(b.scale(.17*s));
            stud(pos,a,w,b,.094*s,BLACK);
            stud(pos.add(b.scale(.021*s)),a,w,b,.078*s,LIGHT);
            stud(pos.add(b.scale(.044*s)),a,w,b,.06*s,ward?0xc579ff:CYAN);
            stud(pos.add(b.scale(.062*s)),a,w,b,.034*s,WHITE);
        }
    }
    // Curved centerline of the sounding horn. Tangent frames are shared at
    // adjacent rings so the ivory, grip, brass bindings and bell meet cleanly.
    static Vec3 spine(Vec3 origin,Vec3 f,Vec3 up,double t,double s){
        return origin.add(f.scale((t-.34)*.83*s)).add(up.scale((.64*t*t-.45*t+.06)*s));
    }
    static Vec3 bellPoint(Vec3 pos,Vec3 f,Vec3 up,double t,double radius,double angle,double s){
        Vec3 center=spine(pos,f,up,t,s),w=f.cross(up);
        var n=w.cross(f.scale(.83).add(up.scale(1.28*t-.45))).normalize();
        return center.add(n.scale(s*radius*cos(angle))).add(w.scale(s*radius*sin(angle)));
    }
    // Extend only the first-person throat out of frame towards the mouth.
    // The side view uses the short mouthpiece at the avatar's face instead.
    void mouthpiece(Vec3 grip,Vec3 forward,Vec3 up,double s){
        Vec3 f=forward.normalize();up=normal(f,up);
        Vec3 lip=spine(grip,f,up,0,s);
        var end=lip.add(-lip.x*.98,-.167,.271);
        Vec3 w=f.cross(up),n=w.cross(f.scale(.83).add(up.scale(-.45))).normalize();
        double[] steps={0,.17,.22,.59,.63,.94,1};
        int[] tones={BRASS,LIGHT,BONE,BRASS,0x854423,LIGHT};
        for(int i=0;i<10;i++){
            double a=PI*.2*i,aa=a+PI*.2;
            Vec3 l=n.scale(cos(a)).add(w.scale(sin(a))),r=n.scale(cos(aa)).add(w.scale(sin(aa)));
            for(int j=0;j<tones.length;j++){
                double p=steps[j],q=steps[j+1];
                var v=lip.lerp(end,p).add(0,.028*p*(1-p),0);
                var u=lip.lerp(end,q).add(0,.028*q*(1-q),0);
                double start=(.037-.019*p)*s,finish=(.037-.019*q)*s;
                flat(v.add(l.scale(start)),v.add(r.scale(start)),u.add(r.scale(finish)),u.add(l.scale(finish)),
                     shade(tones[j],.82+.19*cos(a+.28)-.1*sin(3*a)));
            }
        }
    }
    void horn(Vec3 grip,Vec3 forward,Vec3 up,double s,int side,double time){
        var f=forward.normalize();up=normal(f,up);
        var cross=f.cross(up);
        double[] d={0,.018,.08,.102,.136,.185,.21,.23,.29,.34,.39,.45,.48,.51,.53,.59,.63,.74,.78,.81,.85,.86,.89,.95,.98,1,1,.952,.84,.817};
        double[] r={.037,.048,.045,.04,.05,.058,.068,.064,.071,.074,.076,.085,.097,.097,.092,.093,.10,.118,.123,.132,.14,.151,.154,.173,.187,.18,.146,.143,.097,.001};
        int[] c={LIGHT,BRASS,0x593120,BONE,0xd19c65,BRASS,LIGHT,HIDE,RED,HIDE,RED,BRASS,LIGHT,BRASS,
            0xffddaa,BONE,0xecd2a2,BONE,0x794025,BONE,BRASS,0xffdc83,BRASS,LIGHT,BRASS,0xffdd87,0x955335,0x58312a,0x221b28};
        for(int i=0;i<c.length;i++){
            for(int k=0;k<10;k++){
                double a=(k+.5)*PI/5,b=a+PI/5;
                double amount=.79+.23*cos(a+.28)-.1*sin(3*a);
                flat(bellPoint(grip,f,up,d[i],r[i],a,s),bellPoint(grip,f,up,d[i],r[i],b,s),
                     bellPoint(grip,f,up,d[i+1],r[i+1],b,s),bellPoint(grip,f,up,d[i+1],r[i+1],a,s),shade(c[i],amount));
            }
        }
        // Inlaid brass scales on the outside of the bell. Shared ring frames
        // keep the decoration flush while the instrument turns in either hand.
        for(int i=0;i<10;i++){
            double a=PI*.2*i;
            Vec3 rim=bellPoint(grip,f,up,.716,.119,a,s);
            Vec3 tail=bellPoint(grip,f,up,.541,.096,a,s);
            var left=bellPoint(grip,f,up,.632,.104,a-.19,s);
            var right=bellPoint(grip,f,up,.632,.104,a+.19,s);
            tri(rim,left,tail,shade(BRASS,.92+.21*cos(a)));
            tri(rim,right,tail,shade(LIGHT,.91+.11*cos(a)));
            var band=bellPoint(grip,f,up,.824,.141,a+.32,s);
            var tangent=f.cross(up).scale(cos(a)).subtract(up.scale(sin(a)));
            stud(band,f,tangent,band.subtract(spine(grip,f,up,.824,s)).normalize(),.017*s,0x762d23);
        }
        var anchor=spine(grip,f,up,.5,s).subtract(up.scale(.09*s));
        var across=cross.scale(.097*s);
        Vec3 prev=anchor;
        for(int i=1;i<=5;i++){
            var mid=anchor.add(0,-i*.053*s,0).subtract(f.scale((.038*sin(.42*time-i*.7)+.018*i)*s));
            var width=across.scale(i==5?.84:1);
            if(i==5){
                Vec3 tip=mid.add(0,-.074*s,0);
                tri(prev.add(width),mid.add(width),tip,RED);tri(prev.subtract(width),mid.subtract(width),tip,HIDE);
                tri(prev.add(width),prev.subtract(width),tip,RED);
                ribbon(mid.add(width),tip,f.scale(.009*s),LIGHT);ribbon(mid.subtract(width),tip,f.scale(.009*s),LIGHT);
            }else flat(prev.add(width),prev.subtract(width),mid.subtract(width),mid.add(width),i==1?BRASS:RED);
            if(i==3)stud(mid.add(f.scale(-.008*s)),Y,cross,f.scale(-1),.061*s,LIGHT);
            prev=mid;
        }
    }
}
