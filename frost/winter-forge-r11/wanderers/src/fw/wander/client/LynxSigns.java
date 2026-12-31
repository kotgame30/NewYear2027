package fw.wander.client;

import fw.wander.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static fw.wander.client.Signs.*;

/** All ornaments are rendered locally. The aimed line follows the existing
 * projectile launch vector and disappears as the blade is released. */
final class LynxSigns {
    private static final int BLUE=0x2353ae, ICE=0x72eaff, WHITE=0xf5ffff;
    private static final int[] GLOW={0x69edff,0xa69bff,0xffd078};
    private final Walker m;
    private final Signs s;
    private final Rig rig;
    private final double f;
    private final Vec3 front,side;
    LynxSigns(Walker m,Signs s,Rig rig,float part){
        this.m=m;this.s=s;this.rig=rig;f=m.phase()+part;
        front=polar(toRadians(-Mth.rotLerp(part,m.yBodyRotO,m.yBodyRot)));
        side=across(front);
    }
    private Vec3 place(V v){
        return side.scale(v.x()/24).add(0,v.y()/24,0).add(front.scale(v.z()/24));
    }
    private void star(Vec3 pos,double r,int color,double a){
        s.kite(pos,UP.scale(r),side.scale(.26*r),color,a);
        s.kite(pos,side.scale(.87*r),UP.scale(.16*r),WHITE,a);
        s.kite(pos,front.scale(.84*r),UP.scale(.14*r),WHITE,a);
    }

    // Three angular marks rise out of the three collars on the sword.
    // The local basis faces the viewer even from the tip of the blade.
    private static final double[][][] MARK={
        {{0,-1,0,1},{0,.95,.8,.24},{.8,.24,0,-.36}},
        {{0,-1,0,1},{-.81,.67,0,-.08},{0,-.08,.81,.67}},
        {{-.69,1,.69,-1},{.69,1,-.69,-1},{-.69,0,.69,0}}
    };
    private void mark(int i,double age){
        if(age< -2||f>=24)return;
        double a=step(-2,0,age)*step(24,22.7,f),flash=pulse(age,.18,1.52);
        Vec3 at=place(O.world(rig.b("ring"+i)));
        Vec3 hub=place(O.world(rig.b("ring1")));
        Vec3 eye=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera()
                .getPosition().subtract(s.origin).subtract(hub);
        Vec3 u=across(eye).normalize();
        if(u.lengthSqr()<.01)u=side;
        Vec3 up=eye.normalize().cross(u).normalize();
        Vec3 center=hub.add(up.scale(.585+.062*flash+.085*(i==1?1:0))).add(u.scale((i-1)*.68));
        Vec3 end=center.subtract(up.scale(.225));
        s.strip(at,end,u.scale(.012),GLOW[i],.77*a);
        double r=.16+.041*flash;
        int color=GLOW[i];
        Vec3 last=null;
        for(int j=0;j<=16;j++){
            double theta=j*PI/8;
            Vec3 offset=u.scale(cos(theta)).add(up.scale(sin(theta)));
            Vec3 pt=center.add(offset.scale(r*1.49));
            if(last!=null){
                s.sheet(last,pt,center,center,DARK,.79*a,.63*a);
                s.strip(last,pt,offset.scale(.013),color,a);
            }
            last=pt;
        }
        Vec3 near=center.add(eye.normalize().scale(.012));
        for(double[] line:MARK[i]){
            Vec3 from=near.add(u.scale(line[0]*r)).add(up.scale(line[1]*r));
            Vec3 to=near.add(u.scale(line[2]*r)).add(up.scale(line[3]*r));
            Vec3 n=u.scale(line[3]-line[1]).add(up.scale(line[0]-line[2])).normalize();
            s.strip(from,to,n.scale(.025),color,a);
            s.strip(from,to,n.scale(.008),WHITE,a);
        }
        star(at,.10+.29*flash,color,a);
        if(flash>.02)for(int j=0;j<12;j++){
            double theta=j*PI/6+age*.25;
            Vec3 ray=u.scale(cos(theta)).add(up.scale(sin(theta)));
            s.kite(center.add(ray.scale(.38+.042*age)),ray.scale(.076),up.scale(.018).add(u.scale(.017)),color,flash);
        }
    }
    private static final int DARK=0x142444;
    private void launch(){
        for(int i=0;i<3;i++)mark(i,f-5-7*i);
        double a=bump(f,5,11,24,27);
        if(a<=.01)return;
        Vec3 delta=m.focus().subtract(s.origin);
        Vec3 dir=Trails.forward(m),cross=across(dir);
        double lock=step(17,19,f);
        int n=(int)Math.clamp(ceil(delta.horizontalDistance()/.39),4.,42.);
        Vec3 prev=null;
        for(int i=0;i<=n;i++){
            double u=(double)i/n;
            Vec3 at=s.floorAt(m,delta.scale(u));
            if(prev!=null&&abs(prev.y-at.y)<1.07){
                s.strip(prev,at,cross.scale(.045+.026*lock),BLUE,.85*a);
                s.strip(prev.add(0,.012,0),at.add(0,.012,0),cross.scale(.014),ICE,a);
            }
            if(i%3==1){
                double bright=.59+.41*cos(f*.85-i*.58);
                s.kite(at.add(0,.016,0),dir.scale(.18),cross.scale(.102),BLUE,a);
                s.kite(at.add(0,.025,0),dir.scale(.116),cross.scale(.059),WHITE,a*bright);
            }
            prev=at;
        }
        for(int i=0;i<3;i++){
            double radius=.49-.19*lock;
            s.belt(m,delta,dir.yRot((float)(i*2*PI/3+f*.08)),1.6,radius,7,BLUE,a,.16,.028);
        }
        if(f>21){
            Vec3 fire=dir.scale(.17).add(0,1.99,0);
            double flash=pulse(f,24,.92);
            star(fire,.68*flash,ICE,flash);
            for(int i=0;i<12;i++){
                double angle=i*PI/6;
                Vec3 ray=cross.scale(cos(angle)).add(UP.scale(sin(angle)));
                Vec3 pt=fire.add(ray.scale(.55+.16*(f-24))).add(dir.scale(.46*(f-23)));
                s.kite(pt,dir.scale(.41*flash),ray.scale(.053*flash),i%2==0?ICE:WHITE,flash);
            }
        }
    }
    private void claws(double age){
        double alpha=bump(age,1,3,7,10);
        if(alpha<.01)return;
        for(int i=0;i<2;i++){
            var bone=rig.b("paw"+SIDE[i]+"0");
            for(int k=-1;k<=1;k++){
                Vec3 tip=place(new V(k*2.23,-2.53,5.97-.46*abs(k)).world(bone));
                Vec3 last=tip;
                for(int n=1;n<=7;n++){
                    double u=n/7.;
                    Vec3 pt=tip.subtract(front.scale(.74*u)).add(0,.45*u*(1.8-u),0)
                            .add(side.scale((2*i-1)*.21*u));
                    double a=alpha*(1-u*.97);
                    s.strip(last,pt,UP.scale(.042*a),BLUE,a);
                    s.strip(last,pt,UP.scale(.021*a),ICE,a);
                    s.strip(last,pt,side.scale(.018*a),WHITE,a);
                    last=pt;
                }
            }
        }
    }
    private void powder(double age){
        if(age<0||age>9)return;
        double fade=step(9,3,age);
        for(int i=0;i<24;i++){
            Vec3 dir=polar(i*2.4);
            Vec3 base=front.scale(.46).add(dir.scale(.35+age*(.13+.057*sin(i*7.5))));
            Vec3 at=s.floorAt(m,base);
            double h=age*(.21+.088*cos(i*3.35)-age*.031);
            if(h<=0)continue;
            Vec3 center=at.add(0,h,0);
            s.kite(center,dir.scale(.095*fade).add(0,.057,0),across(dir).scale(.052*fade),i%3==0?ICE:WHITE,fade);
            s.kite(center,UP.scale(.072*fade),side.scale(.051*fade),i%4==0?BLUE:WHITE,fade);
        }
    }
    void cast(float part){
        if(!m.isAlive()){
            double t=m.deathTime-1+part;
            double a=bump(t,2,6,12,19);
            for(int i=0;i<18;i++){
                Vec3 ray=polar(i*2.4+t*.12);
                star(ray.scale(.23+.061*t).add(0,1.96+.64*sin(i*7.1)+.09*t-.009*t*t,0),
                     a*(.086+.06*cos(i)),GLOW[i%3],a);
            }
            return;
        }
        if(m.motion()==SCRIPT)launch();
        if(m.charge()>0){
            double age=f-(m.motion()==LEAP?LEAP.impact:SCRIPT.impact+9);
            if(m.charge()==1)claws(age);
            else powder(f-m.charge());
        }
    }
}
