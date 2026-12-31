package fw.wander.client;

import static fw.wander.client.Performance.*;
import static fw.wander.Move.*;
import static java.lang.Math.*;

/** The rifle carries both grips. Positive pitch points down, +Z is the bore. */
final class OwlMotion {
    static void pose(Performance p,int hurt,int death,float part){
        boolean scope=p.a==SCOPE;
        double t=p.t,f=p.f,dead=death>0?death-1+part:0;
        double fold=step(0,14,dead),quiet=step(0,7,dead),alive=1-quiet;
        double pain=hurt>0?sin(PI*sat((hurt-part)/10))*alive:0;
        double breath=sin(t*.119)*alive,walk=p.speed*alive;
        double step=sin(p.stride)*walk,rock=cos(p.stride)*walk;
        double bob=.39*breath-.43*walk*cos(2*p.stride);
        double brace=p.span(SCOPE,0,14,55,70)*alive;
        double sight=p.span(SCOPE,4,22,42,52)*alive;
        double focus=p.span(SCOPE,14,26,39,45)*alive;
        double locked=p.span(SCOPE,24,27,38,39)*alive;
        double fired=scope&&p.charge==1?alive:0;
        double since=f-SCOPE.impact;
        double kick=bump(since,0,1.35,1.6,6.6)*fired;
        double recoil=ring(since,0,1.08,.32)*fired;
        double turn=p.span(SCOPE,43,48,54,59)*fired;
        double slide=p.span(SCOPE,48,51,52,55)*fired;
        double settle=ring(f,56,1.38,.47)*fired;
        double hand=p.span(SCOPE,42,46,57,62)*fired;
        double wind=p.span(BUTT,0,5,5,9)*alive;
        double strike=p.span(BUTT,5,9,10,26)*alive;
        double shock=p.a==BUTT?ring(f,9,.95,.25)*alive:0;
        double swing=p.span(BUTT,3,7,14,24)*alive;
        double drop=pulse(dead,11,2.4)*quiet;
        double sway=1-focus;
        double high=step(8,41,-p.aim),low=step(10,55,p.aim);
        double slope=low-.42*high;

        p.b("hips").shift(.51*rock-.71*brace, bob*sway-(3.04-2.71*slope)*brace-1.6*strike-4.9*fold-.56*drop,
            -.75*brace-1.32*wind+2.35*strike-1.12*pain)
            .rotate(0,-4*step+12*brace+15*wind-23*strike,1.35*rock-3.6*fold);
        p.b("chest").shift(0,0,1.53*high*sight).rotate(1.47*breath*sway+(6+5*low)*brace-5*kick-3*recoil+13*strike-7*wind-8*pain+34*fold+5*drop,
            4*step+16*brace+13*wind-23*strike-6*turn+8*pain,-1.7*rock-3.7*brace+6*turn+7*fold);
        p.b("pouch").rotate(-6*step-6*walk-9*brace-8*strike-3*recoil-14*fold,0,4*rock+2*breath);
        p.b("fir").rotate(3*step+7*recoil-6*strike,0,4*sin(.157*t)*sway-9*pain);

        // Align the chamber with the origin used by Tactics.shoot; keep
        // the eye on the optical axis until the shoulder absorbs the kick.
        double pitch=(8+2.8*rock+1.6*breath)*(1-sight)+p.aim*sight-8*kick+1.95*recoil
            +5*turn-9*wind-12*strike-5*pain-7*fold;
        double yaw=(-68+5*step+2*breath)*(1-sight)-15*turn+12*wind-83*strike+5*shock-16*fold;
        double roll=(3.7*step+1.45*breath)*(1-sight)-13*turn-13*wind+13*strike-6*shock+8*fold;
        var rifle=p.b("rifle");
        orientation(rifle,pitch,yaw,roll);
        V chamber=new V(-1.25*step-1.72*wind-7.63*strike-1.9*fold,
            25.44+.55*bob-1.68*brace+1.26*wind+.51*strike-12.14*fold+1.16*turn,
            12.57+1.23*brace-1.43*wind+4.8*strike+2.26*fold);
        V aim=new V(0,30.96,19.68).sub(Y.x(p.aim).times(.17)).plus(Z.x(p.aim).times(1.57*high));
        V center=chamber.times(1-sight).plus(aim.times(sight))
            .plus(new V(-.57*recoil,.39*kick+.22*settle,-3.15*kick-.72*recoil-1.38*pain));
        rifle.shift(center.x()-rifle.tx,center.y()-rifle.ty,center.z()-rifle.tz);
        var head=p.b("head");
        double glance=step(0,1,.5+.5*sin(.071*t));
        orientation(head,(p.pitch+2*breath)*(1-sight)+p.aim*(1-.82*low-1.02*high)*sight-2*recoil+7*hand+9*strike-6*pain+34*fold,
            (p.yaw+(glance-.5)*16)*(1-brace)+3.6*turn+7*pain-14*fold,
            (3.4*sin(.105*t)-7*strike)*(1-sight)-6.4*brace+8*turn-12*fold);
        V eye=new V(-3.21,.07,6.98).world(head);
        V exit=new V(0,3,-10.65+1.94*(low+high)).world(rifle);
        V shift=exit.sub(eye).times(sight).localAxis(head.parent);
        head.shift(Math.clamp(shift.x(),-5.,5.),Math.clamp(shift.y(),-7.15,6.1),Math.clamp(shift.z(),-5.,6.2));
        p.b("eye").scale(1,1-.94*max(max(pulse(t%91,4,1.17)*sway,kick),quiet),1);
        p.b("glint").fade((.13+.14*breath+.34*sight+.81*locked)*(1-quiet))
            .size(.45+.77*locked+(scope?.48*pulse(f,27,1.34):0)).rotate(0,0,21*locked);
        p.b("flash").scale(1,1,1-.56*low).fade(fired*bump(since,-.01,.12,.87,2.39)).rotate(0,0,47*since);

        // The trigger hand follows the rotating bolt handle, then slides
        // back with it. The supporting hand never detaches from the stock.
        var bolt=p.b("bolt").shift(0,0,-2.61*slide).rotate(0,0,-62*turn);
        var palm=p.b("handl");
        V knob=new V(-2.51,-1.87,.54).world(bolt);
        V toHandle=knob.sub(O.world(palm)).localAxis(rifle);
        palm.shift(hand*toHandle.x(),hand*toHandle.y(),hand*toHandle.z()).rotate(9*hand,0,29*turn);
        p.b("handr").shift(0,0,-(2.76+4.0*high)*sight-1.04*swing);
        // Roll the supporting shoulder up when tracking uphill.
        p.b("armr").shift(.51*sight,1.66*high*sight,1.07*sight);
        p.b("arml").shift(-1.09*high*sight,.42*high*sight,1.64*high*sight);
        p.reach("r",O.world(p.b("handr")),9.61,10.22,new V(-.43,-1,-.38));
        p.reach("l",O.world(p.b("handl")),9.61,10.22,new V(.94,-.83+.47*hand,-.35));

        p.b("cape").rotate(9*walk-6*brace+3*sin(.17*t)*sway+8*kick+8*strike+9*fold,0,-5*rock-4*shock);
        for(int i=0;i<9;i++){
            double lag=abs(i-4)*.43;
            double wave=ring(since,lag,1.1,.22)*fired+(p.a==BUTT?ring(f,9+lag,.78,.2):0);
            p.b("quill"+i).rotate(3*cos(.14*t-i*.62)*sway-3*brace+12*wave+5*walk+6*fold,0,
                1.7*sin(.12*t+i*.45)+(i-4)*(1.43*strike+.81*abs(wave)+1.2*fold));
        }
        for(int i=0;i<2;i++){
            int side=2*i-1;
            String k=SIDE[i];
            double beat=sin(p.stride+i*PI)*walk;
            double lift=max(0,cos(p.stride+i*PI))*walk;
            double plant=side<0?pulse(f,7,2.1)*brace*1.6+pulse(f,6,1.7)*swing*2.85:0;
            V foot=new V(side*(5.51+1.19*brace+1.22*strike+.98*fold),3.02+3.4*lift+plant,
                4.93*beat-side*(3.25*brace+3.9*strike)+1.5*fold);
            limb(p.b("thigh"+k),p.b("shin"+k),p.b("foot"+k),foot,new V(side*(.21+.46*fold),0,1),true);
            // The shin guard overlaps the ankle during the deepest crouch.
            // Raise its rim without unplanting the sole.
            if(high*brace>0){
                V off=Y.times(.47*high*brace);
                V a=off.localAxis(p.b("thigh"+k)),b=off.localAxis(p.b("shin"+k));
                p.b("shin"+k).shift(a.x(),a.y(),a.z());
                p.b("foot"+k).shift(-b.x(),-b.y(),-b.z());
            }
            orientation(p.b("foot"+k),lift*(14-16*beat),side*(10+6*brace+6*fold),-side*lift*3);
            p.b("ear"+k).rotate(-6*walk-13*brace+6*recoil+15*pain+17*fold,0,
                side*(2*breath+8*recoil-8*wind+12*strike+11*pulse((t+6*i)%87,6,1.8)*sway));
            p.b("wing"+k).rotate(7*walk+3*step-11*brace+11*kick-14*strike+14*fold,0,
                side*(3.46*breath*sway-14*brace+23*strike+13*kick+9*recoil+10*pain-9*fold));
        }
        p.b("root").fade(1-step(12,20,dead));
    }
}