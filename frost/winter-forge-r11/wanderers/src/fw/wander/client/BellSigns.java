package fw.wander.client;

import fw.wander.*;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static fw.wander.client.Signs.*;

/** Directional cues use the damage tests' frame, gap, speed and height map.
 * Short-lived decorations only; no extra entities, packets, or collision. */
final class BellSigns {
    private static final int IVORY=0xfff3bd, AMBER=0xffaa29, TEAL=0x137f81;
    private static final double HALF=acos(Trails.GAP_COS);
    private final Walker m;
    private final Signs s;
    private final Vec3 front,right;
    private final double f;

    BellSigns(Walker m,Signs s,Vec3 front,double f){
        this.m=m;this.s=s;this.front=front;this.f=f;
        right=across(front);
    }
    private Vec3 place(V v){
        return right.scale(v.x()/24).add(0,v.y()/24,0).add(front.scale(v.z()/24));
    }
    private Vec3 ground(Vec3 v){return s.floorAt(m,v);}

    // Sparks leave the actual point of contact, not a random cloud at the feet.
    private void sparks(Vec3 center,double elapsed,int count,int color,double speed){
        if(elapsed<0||elapsed>10)return;
        double age=elapsed/10,alpha=1-smooth(age);
        for(int i=0;i<count;i++){
            double a=2.40*i;
            Vec3 axis=polar(a),lateral=across(axis);
            double upward=.14+.085*sin(17.3*i);
            double radial=speed*(.69+.3*cos(i*24));
            Vec3 pt=center.add(axis.scale(elapsed*radial)).add(0,elapsed*(upward-.019*elapsed),0);
            Vec3 line=axis.scale(radial).add(0,upward-.038*elapsed,0);
            if(pt.y()<.01)continue;
            s.kite(pt,line.scale(.93-.55*age),lateral.scale(.032*alpha),i%3==0?IVORY:color,alpha);
        }
    }

    private void gate(Vec3 gap,double radius,double alpha,double age){
        // Two waymarkers straddle, but never block, the open sector.
        double range=max(1.46,radius);
        for(int side=-1;side<=1;side+=2){
            Vec3 end=gap.yRot((float)(side*HALF)),across=across(end);
            Vec3 at=ground(end.scale(range));
            double h=.33+.07*sin(age*.57);
            s.strip(at,at.add(0,h,0),across.scale(.025),IVORY,alpha);
            s.kite(at.add(0,h+.085,0),UP.scale(.16),across.scale(.088),TEAL,alpha);
            s.kite(at.add(0,h+.085,0),UP.scale(.085),across.scale(.036),0x92fff3,alpha);
        }
        Vec3 point=ground(gap.scale(max(2.32,radius+1.03))).add(0,.026,0);
        for(int k=0;k<2;k++){
            Vec3 tip=point.subtract(gap.scale(.44*k));
            for(int side=-1;side<=1;side+=2){
                Vec3 end=tip.subtract(gap.scale(.34)).add(across(gap).scale(.36*side));
                Vec3 normal=across(end.subtract(tip)).normalize();
                s.strip(tip,end,normal.scale(.089),TEAL,alpha);
                s.strip(tip.add(0,.011,0),end.add(0,.011,0),normal.scale(.024),0x92fff3,alpha);
            }
        }
    }

    private void wave(Vec3 gap,int index,double age,double radius,double alpha){
        int color=index==0?0xff9c28:index==1?0x579cf6:0xff601c;
        int core=index==1?0xc0f7ff:IVORY;
        int count=36+2*(int)floor(radius*2);
        Vec3 prev=null,inner=null,crest=null;
        for(int j=0;j<=count;j++){
            double a=HALF+(2*PI-2*HALF)*j/count;
            Vec3 normal=gap.yRot((float)a);
            Vec3 at=ground(normal.scale(radius));
            double rise=.18+.17*pow(sin(8*a+age*.25),2)+.09*index;
            Vec3 high=at.add(0,rise,0);
            Vec3 foot=at.subtract(normal.scale(.27));
            if(prev!=null&&abs(at.y-prev.y)<1.17){
                s.sheet(prev,at,foot,inner,color,.84*alpha,0);
                s.sheet(prev,at,high,crest,color,.87*alpha,.035*alpha);
                s.strip(prev.add(0,.028,0),at.add(0,.028,0),UP.scale(.029),core,alpha);
            }
            if(j%4==2&&radius>1.3){
                s.kite(high,UP.scale(.104),across(normal).scale(.039),color,alpha);
                s.kite(high,UP.scale(.044),across(normal).scale(.021),core,alpha);
            }
            prev=at;inner=foot;crest=high;
        }
    }
    void toll(Rig rig){
        for(int i=0;i<3;i++){
            double age=f-TOLL.impact-20*i;
            if(age< -11||age>=14)continue;
            Vec3 gap=Trails.passage(m,i);
            double radius=Trails.wave(Math.clamp(age,0.,13.));
            double alpha=bump(age,-11,-7,13,14);
            gate(gap,radius,alpha,age);
            if(age<0)continue;
            wave(gap,i,age,radius,alpha);
            if(age<=7){
                Vec3 contact=place(new V(-14,8,13.8).world(rig.b("rim")));
                int hue=i==1?0x83ceff:AMBER;
                sparks(contact,age,11,hue,.095);
                double glow=pulse(age,.57,1.08);
                s.kite(contact,UP.scale(.41*glow),right.scale(.069),IVORY,glow);
                s.kite(contact,UP.scale(.052),right.scale(.29*glow),hue,glow);
            }
        }
    }

    void crush(Rig rig){
        double age=f-CRUSH.impact;
        if(age< -10||age>14)return;
        Vec3 at=ground(front.scale(1.48));
        if(age<0){
            double light=bump(age,-10,-6,-1,0);
            // Inward ticks predict the hammer contact, not a radial blast.
            for(int i=0;i<4;i++){
                Vec3 d=front.yRot((float)(i*PI*.5));
                Vec3 v=at.add(d.scale(.49-.22*step(-6,0,age)));
                s.kite(v,d.scale(.18),across(d).scale(.062),AMBER,light);
            }
        }
        if(age>=-5&&age<3){
            double alpha=bump(age,-5,-3,.5,3);
            Vec3 last=null,lower=null;
            for(int j=0;j<=14;j++){
                double u=j/14.;
                var pose=BellMotion.crushAt(Math.clamp(f-2.7*u,12.,17.));
                Vec3 point=j==0&&age<0?place(new V(-12,0,0).world(rig.b("hammer"))):place(pose.head());
                Vec3 tail=point.subtract(right.scale(.29*(1-u)));
                Vec3 base=point.add(right.scale(.16*(1-u)));
                if(j>0){
                    s.sheet(last,tail,base,lower,AMBER,alpha*(1-u)*.74,0);
                    s.strip(last,tail,right.scale(.016),IVORY,alpha*(1-u));
                }
                last=tail;lower=base;
            }
        }
        if(age<0)return;
        sparks(at.add(0,.12,0),age,20,AMBER,.16);
        // Fractures propagate away from the hammer and fade in the snow.
        double hot=1-step(4,14,age),grow=step(-.4,4,age);
        for(int i=-3;i<=3;i++){
            Vec3 dir=front.yRot((float)(i*.52));
            Vec3 last=at;
            for(int k=1;k<=4;k++){
                double d=k*(.34+.055*cos(i*12))*grow;
                Vec3 next=ground(front.scale(1.48).add(dir.scale(d))
                    .add(across(dir).scale(.1*sin(4.5*k+i)*grow)));
                if(abs(last.y-next.y)>.68)break;
                Vec3 normal=across(dir);
                s.strip(last,next,normal.scale(.062-.008*k),0xe17818,hot);
                s.strip(last.add(0,.012,0),next.add(0,.012,0),normal.scale(.024-.003*k),IVORY,hot);
                last=next;
            }
        }
    }
}
