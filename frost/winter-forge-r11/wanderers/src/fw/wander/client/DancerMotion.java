package fw.wander.client;

import fw.wander.Move;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static java.lang.Math.*;

/** The eclipse is a right cut, a turn on the right toe, a left cut and a bow.
 * Angles are continuous through the turn. All distances in 24ths of a block. */
final class DancerMotion {
    private final Performance p;
    private final double t,f,alive,flinch,fall,fold,broken,pace,phase,beat,breath;
    private final double cross,quick,spin,pivot,wind,follow,drive,load,bow,answer;
    private final double lean,bank,yaw,hipYaw,whip;
    private final V hip;
    private Rig.Bone b(String key){return p.b(key);}
    private static double mix(double a,double b,double u){return a+(b-a)*u;}
    private static V mix(V a,V b,double u){return a.plus(b.sub(a).times(u));}

    static void pose(Performance p,int hurt,int death,float partial){
        double age=death==0?0:death-1+partial;
        double recoil=hurt==0?0:bump(10-hurt+partial,0,1.6,2,9);
        new DancerMotion(p,p.f,age,recoil).apply();
    }

    private DancerMotion(Performance p,double frame,double dying,double recoil){
        this.p=p;f=frame;t=p.t+f-p.f;
        fall=step(1,11,dying);fold=step(5,16,dying);broken=bump(dying,0,3,4,9);
        alive=1-step(0,7,dying);
        cross=p.a==CROSS?alive:0;quick=p.a==RIPOSTE?alive:0;
        double active=cross*bump(f,0,5,44,51)+quick*bump(f,0,3,15,24);
        flinch=recoil*alive*(1-.83*active);
        phase=p.stride*.98;
        pace=smooth(1.37*p.speed)*(1-active)*alive;
        beat=sin(phase)*pace;
        breath=(sin(t*.119)+.24*sin(t*.238))*(1-active)*alive;
        // Full turn on the way to the sun strike. Fade the turn in the
        // shortest direction when a death interrupts the pirouette.
        double angle=p.a==CROSS?360*step(14,23.5,f):0;
        spin=angle<=180?angle*alive:360+(angle-360)*alive;
        pivot=cross*bump(f,13,16.9,21.3,25);
        bow=cross*bump(f,31.5,39,43,51);
        answer=quick*bump(f,2,7,10,19);
        double prep=cross*bump(f,0,7,9,14)+quick*bump(f,0,3,4,8.5);
        double back=cross*bump(f,17,22,23,28);
        double first=cross*bump(f,9,15,15.5,19.5)+quick*bump(f,4,9.5,11,20);
        double second=cross*bump(f,23,29,30,36);
        wind=prep-back;follow=first-second;
        drive=first+second;load=prep+back;
        whip=cross*(ring(f,13,1.12,.28)-ring(f,27,1.12,.26))*step(49,43,f)
             +quick*ring(f,8,1.17,.31)*step(23,18,f);
        double sway=sin(t*.063)*(1-active)*alive;
        double crouch=.94+1.07*pace*(1+.86*cos(2*phase))+1.9*load+3.46*drive
                +1.25*answer+2.35*bow+10.9*fall+.63*flinch-.8*broken-.7*pivot;
        double weight=-1.24*beat+.84*sway+1.63*wind-1.42*follow+1.2*fall;
        V anchor=new V(2.82,0,0);
        hip=new V(weight,26.24-crouch+.48*breath,1.67*drive-1.62*bow+.85*answer-1.48*fall)
                .plus(anchor.y(spin).sub(anchor).times(pivot));
        hipYaw=spin-7*beat-13*wind+16*follow-8*bow+9*sway-14*fold;
        lean=1.7*breath+9*pace-9*load+18*drive+9*answer+60*bow-11*flinch-14*broken+53*fold;
        yaw=spin+10*beat-40*wind+45*follow-9*sway-12*bow+16*flinch-18*fold;
        bank=-4*beat+3*sway+8*wind-9*follow+3.6*whip-6*bow+7*flinch-17*fold;
    }
    private void apply(){
        b("hips").shift(hip.x(),hip.y()-26.24,hip.z()).rotate(0,hipYaw,0);
        orientation(b("chest"),lean,yaw,bank);
        feet();
        double cock=(bump(t%159,17,23,34,41)-bump(t%159,93,99,110,117))*alive*(1-cross-quick);
        // Spot the target before the shoulders finish turning.
        double spot=spin+46*sin(toRadians(spin))*-1;
        double headYaw=spot+.87*p.yaw*alive+12*cock-10*wind+11*follow+18*flinch-28*fold;
        orientation(b("head"),-5+p.pitch*alive+6*load-7*drive+65*bow-8*flinch+73*fold,
                    headYaw,7+2.8*breath+14*cock+6*beat+8*wind-12*follow+5*whip-10*bow-27*fold);
        double lag=6*beat+18*whip+12*wind-10*follow;
        b("stalk").rotate(-4*beat+4*whip-13*bow,5*beat-12*pivot,lag*.41-5*fold);
        double flip=cross*180*bump(f,15,21,30,38);
        orientation(b("sun"),8*sin(t*.19)+7*beat-9*drive+19*fold,headYaw+flip+4*breath,
                12*sin(.136*t)+1.4*lag+19*pivot-9*fold);
        b("fringe").rotate(7*pace-40*bow-50*fold,0,lag+8*breath-25*pivot);
        for(int i=0;i<2;i++){
            int side=2*i-1;
            String k=SIDE[i];
            b("ear"+k).rotate(-48*bow-55*fold+13*beat+5*whip,8*pivot,-7+lag+5*breath);
            b("sash"+i).rotate(-14*pace-16*beat+12*drive-23*pivot+5*sin(.17*t+i),
                        -14*follow+34*pivot,11*beat+16*wind-21*follow-14*whip-(36-12*i)*pivot);
            arm(i,side,k);
        }
    }

    private void feet(){
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            double stride=(phase/PI+i+.5)%2;
            double swing=max(0,stride-1),lift=sin(PI*swing)*sin(PI*swing)*pace;
            double travel=(stride<1?1-2*stride:2*smooth(swing)-1)*pace;
            double spread=cross*(i==0?bump(f,3,10,12,16):bump(f,20,26,31,37));
            double stepUp=cross*(i==0?bump(f,3,6,6,10)+bump(f,30,33,33,37)
                                      :bump(f,13,17,21,26)+bump(f,31,34,34,38));
            double heel=stepUp*(i==1?7.2:3.3)+lift*6.4+quick*(i==0?bump(f,2,4,5,8):bump(f,4,7,9,15))*4;
            double x=s*(4.25+.84*lift+2.5*spread+1.45*answer-.96*bow+1.5*fall);
            double z=-1.9*s+10.2*travel+spread*(i==0?5.8:8.7)-s*5.2*answer-5.8*fall;
            V ankle=new V(x,5.15+heel+.53*fall,z);
            V pivotLeg=i==0?new V(-2.82,5.15,0):new V(7.5,5.15+heel,-6).y(spin).plus(new V(-2.82,0,0));
            ankle=mix(ankle,pivotLeg,pivot);
            V pole=new V(.56*s,0,1).y(spin);
            limb(b("thigh"+k),b("shin"+k),b("foot"+k),ankle,pole,true);
            orientation(b("foot"+k),lift*(26-35*swing)+min(22,heel*3)+8*fall,
                    spin+s*(22+11*spread-13*pace-8*bow),-s*lift*5);
        }
    }

    // Shoulder to wrist in polar coordinates, then the blade's own sweep.
    // These frames are also sampled by the light ribbons between render ticks.
    private record Reach(double length,double az,double height,double edge,double tip){
        Reach to(Reach other,double u){
            if(u<=0)return this;
            if(u>=1)return other;
            return new Reach(mix(length,other.length,u),mix(az,other.az,u),
                    mix(height,other.height,u),mix(edge,other.edge,u),mix(tip,other.tip,u));
        }
    }
    private static final Reach WIND=new Reach(13.45,-16,45,-23,76);
    private static final Reach CUTTING=new Reach(15.56,72,-14,90,-10);
    private static final Reach FOLLOW=new Reach(14.5,118,-31,121,-32);
    private static final Reach FREE=new Reach(14.9,-46,5,-56,31);
    private static final Reach TURN=new Reach(15,1,13,-8,17);
    private static final Reach POINT=new Reach(15.55,59,-14,61,-10);
    private static final Reach READY=new Reach(11.25,4,16,16,56);

    private Reach reach(int i){
        int side=i*2-1;
        double flourish=(i==0?bump(t%159,13,22,29,44):bump(t%159,86,96,102,116))*(1-pace);
        Reach q=new Reach(12.9+side*1.35+breath,24-9*side+5*breath,
                -25+side*13+5*breath+47*flourish,19-12*side+6*breath-26*flourish,
                41-14*side+7*breath+22*flourish);
        q=q.to(new Reach(12.9,14-side*51*sin(phase),-35+10*side*cos(phase),
                    -26-side*49*sin(phase),22+side*18*cos(phase)),pace);
        if(cross>0){
            double d=f-CROSS.impact-i*14;
            Reach attack=WIND.to(CUTTING,step(-3.9,1.42,d))
                                .to(FOLLOW,step(-.4,2.95,d));
            double striking=i==0?bump(f,0,6.6,15,19):bump(f,18,22.7,30,36.7);
            double off=i==0?bump(f,19,23,29,35):bump(f,0,7,14,19);
            q=q.to(FREE,off*cross).to(TURN,pivot).to(attack,striking*cross);
            // Both blades spread back to reveal the vulnerable mask.
            q=q.to(new Reach(14.45,-51,-25,-68,-17),bow);
        }
        if(quick>0){
            Reach thrust=READY.to(POINT,step(4,8,f)).to(new Reach(14.3,103,-21,101,-19),step(8,11,f));
            q=q.to(i==0?thrust:FREE,quick*bump(f,0,3.8,11,21));
        }
        return q.to(new Reach(12.4,0,9,-12,28),flinch)
                .to(new Reach(13.1,-13,28,2,68),broken)
                .to(new Reach(14.1,14,-62,-6,-18),fall)
                .to(new Reach(13.4,16,-53,7,-11),fold);
    }

    private record Blade(V wrist,V pole,double bank,double yaw){
        V axis(V p){return p.z(bank).y(yaw);}
        V point(V local){return wrist.plus(axis(local.plus(Z.times(.4))));}
    }
    private Blade blade(int i){
        int s=2*i-1;
        Reach a=reach(i);
        V shoulder=hip.plus(new V(s*5.62,11.2,0).rot(lean,yaw,bank));
        V delta=X.times(s*a.length).z(s*a.height).y(yaw-s*a.az);
        V pole=new V(0,-1,-.72).z(s*a.height).y(yaw-s*a.az);
        return new Blade(shoulder.plus(delta),pole,s*(a.tip-51.43),yaw-s*a.edge);
    }
    private void arm(int i,int s,String k){
        Blade grip=blade(i);
        limb(b("arm"+k),b("fore"+k),b("hand"+k),grip.wrist,grip.pole,false);
        frame(b("hand"+k),grip.axis(X),grip.axis(Y),grip.axis(Z));
        b("arc"+k).show(false);
        double lit=cross*bump(f-i*14,1,8,15,20)+(i==0?quick*bump(f,0,4,10,15):0);
        b("edge"+k).fade((.52+.13*sin(t*.17+i)+.63*lit)*(1-.9*bow)*(1-fold));
    }
    static V tip(int i){return new V(i==0?-11.56:11.56,14.5,0);}
    static V[] path(Performance p,double when,int i){
        Blade blade=new DancerMotion(p,when,0,0).blade(i);
        return new V[]{blade.point(tip(i)),blade.point(new V(i==0?-8:8,4,0))};
    }
}
