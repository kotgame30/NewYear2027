package fw.wander.client;

import fw.wander.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static fw.wander.client.Signs.*;

/** Eclipsing blades. The moving steel follows the rendered body, while the
 * ground marks use the exact focus and direction checked by Tactics.cross. */
final class DancerSigns {
    private static final int[] INK={0x8529cf,0xeb740b}, LIGHT={0xdba1ff,0xffcf48};
    private static final int PEARL=0xfff6e2;
    private final Walker m;
    private final Signs s;
    private final Rig rig;
    private final Vec3 front,side;
    private final double f;
    private final Performance pose;
    DancerSigns(Walker m,Signs s,Rig rig,float part){
        this.m=m;this.s=s;this.rig=rig;
        f=m.phase()+part;
        front=polar(toRadians(-Mth.rotLerp(part,m.yBodyRotO,m.yBodyRot)));
        side=across(front);
        pose=new Performance(rig,m.motion(),m.tickCount+part+(m.getId()&63)*4.37,f,
                Mth.lerp(part,m.prevPace,m.pace),Mth.lerp(part,m.prevStride,m.stride),0,0,0,0,0,false);
    }
    private Vec3 place(V v){
        return side.scale(v.x()/24).add(0,v.y()/24,0).add(front.scale(v.z()/24));
    }
    private void star(Vec3 pos,double r,int color,double a){
        if(a<.018)return;
        s.kite(pos,UP.scale(r),side.scale(.29*r),color,a);
        s.kite(pos,side.scale(.84*r),UP.scale(.21*r),PEARL,a);
        s.kite(pos,UP.scale(.69*r),front.scale(.21*r),color,a*.88);
    }
    void farewell(double age){
        if(age>18)return;
        double alpha=bump(age,0,2,9,18);
        for(int i=0;i<16;i++){
            double phi=i*2.4+.12*age;
            double radius=.23+age*(.044+.014*sin(3.21*i));
            double y=1.1+.36*cos(i*4.77)+age*(.21+.047*sin(i*3.17)-age*.011);
            if(y>.08)star(polar(phi).scale(radius).add(0,y,0),(.05+.065*abs(cos(i+.26*age)))*alpha,LIGHT[i%2],alpha);
        }
    }

    private void ribbon(int i,double a,double length){
        if(a<.015)return;
        var knife=rig.b(i==0?"knifer":"knifel");
        Vec3 last=place(DancerMotion.tip(i).world(knife));
        Vec3 inner=place(new V(i==0?-8:8,4,0).world(knife));
        // Sample the motion, not previous render frames. Culling, pauses and
        // varying frame rates must never leave a streak from a different mob.
        for(int j=1;j<=13;j++){
            double u=j/13.;
            V[] blade=DancerMotion.path(pose,max(0,f-u*length),i);
            Vec3 edge=place(blade[0]),base=place(blade[1]);
            double opacity=(1-u*u)*a;
            s.sheet(last,edge,base,inner,INK[i],opacity*.76,0);
            s.sheet(last,edge,edge.lerp(base,.56),last.lerp(inner,.56),LIGHT[i],opacity*.94,0);
            s.sheet(last,edge,edge.lerp(base,.091),last.lerp(inner,.091),PEARL,opacity,opacity*.7);
            if(j%4==0)star(edge.add(0,.15*u,0),.064,LIGHT[i],opacity);
            last=edge;inner=base;
        }
    }
    private void glint(int i,double a){
        if(a<.012)return;
        V jewel=new V(i==0?-12.94:12.94,10.52,.46).world(rig.b(i==0?"knifer":"knifel"));
        star(place(jewel),.21*a,LIGHT[i],a);
    }
    void cast(){
        if(m.motion()==RIPOSTE){
            double age=f-RIPOSTE.impact;
            glint(0,pulse(age,-4,1.35));
            ribbon(0,bump(age,-4,-1,1,6),2.95);
            double flash=pulse(age,.21,.97);
            star(Trails.forward(m).scale(1.48).add(0,1.04,0),.41*flash,LIGHT[0],flash);
            return;
        }
        for(int i=0;i<2;i++){
            double age=f-CROSS.impact-14*i;
            glint(i,pulse(age,-5,1.72));
            double spin=bump(f,15,17,21,24);
            ribbon(i,max(bump(age,-4,-1.7,1.6,6),.61*spin),2.51+.7*spin);
            if(age>=-12&&age<7)lane(i,age);
        }
    }

    private void lane(int i,double age){
        Vec3 center=m.focus().subtract(s.origin);
        Vec3 line=Trails.slash(m,i==1),normal=across(line);
        double alpha=bump(age,-12,-9,1,5.6);
        double hot=pulse(age,.38,1.19);
        double pinch=step(-10,0,age);
        // Rounded endpoints are the intersection with the server's 3.5 block
        // circle. Sample the floor separately on each side on stairs and snow.
        Vec3 prev=null,left=null,right=null;
        double lastHeight=0;
        for(int j=-16;j<=16;j++){
            double d=Trails.CROSS_RADIUS*sin(j*PI/32.);
            double half=min(Trails.CROSS_HALF,sqrt(max(0,Trails.CROSS_RADIUS*Trails.CROSS_RADIUS-d*d)));
            double u=d/Trails.CROSS_RADIUS;
            double height=(1.34+.59*u)*pow(max(0,1-u*u),.69)*hot;
            Vec3 mid=center.add(line.scale(d));
            Vec3 point=s.floorAt(m,mid),a=s.floorAt(m,mid.add(normal.scale(half))),b=s.floorAt(m,mid.subtract(normal.scale(half)));
            if(prev!=null&&abs(prev.y-point.y)<1.17){
                if(abs(a.y-left.y)<1.17&&abs(a.y-point.y)<1.17)border(i,prev,point,left,a,normal,alpha,hot);
                if(abs(b.y-right.y)<1.17&&abs(b.y-point.y)<1.17)border(i,prev,point,right,b,normal,alpha,hot);
                s.strip(prev,point,normal.scale(.045+.044*pinch+.082*hot),INK[i],alpha);
                s.strip(prev.add(0,.016,0),point.add(0,.016,0),normal.scale(.012+.031*hot),PEARL,alpha);
                if(hot>.035){
                    // Two tapered curves rise together. Leave the centre
                    // translucent so the player beyond the cut is visible.
                    Vec3 peak=point.add(0,height,0),tail=prev.add(0,lastHeight,0);
                    Vec3 low=point.add(0,.66*height,0),back=prev.add(0,.66*lastHeight,0);
                    s.sheet(prev,point,low,back,LIGHT[i],.69*hot,0);
                    s.sheet(tail,peak,low,back,LIGHT[i],.67*hot,0);
                    s.strip(tail,peak,UP.scale(.024*hot),PEARL,hot);
                    s.strip(back,low,UP.scale(.012*hot),LIGHT[i],.7*hot);
                }
            }
            if(abs(j)%4==2&&age>=0&&age<6){
                Vec3 spark=point.add(normal.scale((j%3-1)*age*.072)).add(0,age*(.43+.14*cos(j*2.4)-.048*age),0);
                star(spark,.14*alpha,LIGHT[i],alpha);
            }
            prev=point;left=a;right=b;lastHeight=height;
        }
        for(int k=-1;k<=1;k+=2){
            Vec3 p=s.floorAt(m,center.add(line.scale(k*(3.23-2.95*pinch)))).add(0,.028,0);
            s.kite(p,line.scale(.29),normal.scale(.18),INK[i],alpha);
            s.kite(p.add(0,.009,0),line.scale(.19),normal.scale(.093),PEARL,alpha);
        }
        emblem(i,s.floorAt(m,center).add(0,.043,0),alpha,hot);
    }

    private void border(int i,Vec3 p,Vec3 q,Vec3 a,Vec3 b,Vec3 n,double opacity,double hot){
        s.sheet(p,q,b,a,INK[i],(.31+.31*hot)*opacity,.095*opacity);
        s.strip(a,b,n.scale(.025+.017*hot),INK[i],opacity);
        s.sheet(a,b,b.add(0,.12+.25*hot,0),a.add(0,.12+.25*hot,0),LIGHT[i],.68*opacity,0);
    }
    // A slim moon, then a rayed sun. Both sit at the actual crossing.
    private void emblem(int i,Vec3 center,double alpha,double hot){
        double r=.44+.1*hot;
        Vec3 prev=null,inner=null;
        for(int j=0;j<=32;j++){
            double angle=2*PI*j/32.;
            Vec3 d=polar(angle);
            Vec3 edge=center.add(d.scale(r)),base=center.add(d.scale(i==0?r*(.60-.39*sin(angle)):r*.76));
            if(j>0){
                s.sheet(prev,edge,base,inner,i==0?0x611693:0xd96100,alpha,alpha);
                s.strip(prev.add(0,.009,0),edge.add(0,.009,0),d.scale(.018),LIGHT[i],alpha);
            }
            if(i==1&&j%4==0&&j<32)s.kite(center.add(d.scale(r+.125)),d.scale(.119),across(d).scale(.062),INK[i],alpha);
            prev=edge;inner=base;
        }
        star(center.add(0,.39,0),.47*hot,LIGHT[i],hot);
    }
}
