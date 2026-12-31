package fw.wander.client;

import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static java.lang.Math.*;

/** The roof is fixed to a yoke, the casting and clapper swing on separate
 * pivots. All positions are in rig units (24 per block), +Z towards target. */
final class BellMotion {
    private final Performance p;
    private final double t,f,walk,stepPhase,sway,roll,load,drop,settle,shake,flinch,collapse,kneel,alive;
    private final double toll,open,crush,inhale;
    private double pull,peal,kick,after,clapper;
    private Rig.Bone b(String name){return p.b(name);}
    private static double lerp(double a,double b,double n){return a+(b-a)*n;}
    private static V mix(V a,V b,double n){return a.plus(b.sub(a).times(n));}

    record Grip(V pos,double bearing,double tilt){
        Grip(double x,double y,double z,double bearing,double tilt){
            this(new V(x,y,z),bearing,tilt);
        }
        Grip towards(Grip g,double u){
            return new Grip(mix(pos,g.pos,u),lerp(bearing,g.bearing,u),lerp(tilt,g.tilt,u));
        }
        V head(){return pos.plus(new V(-12,0,.1).z(tilt).y(bearing));}
    }

    // Hammer travels in a vertical arc over the right shoulder, with a pause
    // at target lock. The gilded lower edge is tangent to the snow at contact.
    private static final Grip REST = new Grip(-25.5,23.5,8,19,17);
    private static final Grip GATHER = new Grip(-30,29,4,36,-13);
    private static final Grip HIGH = new Grip(-23.7,58,2.7,67,-64);
    private static final Grip STRIKE = new Grip(-6,12.52,27,125.26439,30);
    private static final Grip BOUNCE = new Grip(-7,15.2,26,121,26);
    private static final Grip RETURN = new Grip(-23,19.5,18,67,22);
    static Grip crushAt(double tick){
        if(tick<4)return REST.towards(GATHER,step(0,4,tick));
        if(tick<11)return GATHER.towards(HIGH,step(4,11,tick));
        if(tick<12)return HIGH;
        if(tick<=17){
            // Short initial acceleration. No easing out just before contact.
            double u=(tick-12)/5;
            u=u*u*(1.60-.60*u);
            double bow=sin(PI*u);
            return new Grip(lerp(HIGH.pos.x(),STRIKE.pos.x(),u)-3.4*bow,lerp(HIGH.pos.y(),STRIKE.pos.y(),u)+1.4*bow,
                    lerp(HIGH.pos.z(),STRIKE.pos.z(),u)+9*bow,lerp(HIGH.bearing,STRIKE.bearing,u),lerp(HIGH.tilt,STRIKE.tilt,u));
        }
        if(tick<19)return STRIKE.towards(BOUNCE,step(17,19,tick));
        if(tick<23)return BOUNCE.towards(STRIKE,step(19,23,tick));
        if(tick<25)return STRIKE;
        if(tick<32)return STRIKE.towards(RETURN,step(25,32,tick));
        return RETURN.towards(REST,step(32,38,tick));
    }

    static void pose(Performance p,int hurt,int death,float partial){
        new BellMotion(p,hurt,death,partial).apply();
    }

    private BellMotion(Performance p,int hurt,int death,float partial){
        this.p=p;t=p.t;f=p.f;
        double dying=death==0?0:death-1+partial;
        kneel=step(1,11,dying);
        collapse=step(6,17,dying);
        alive=1-step(0,9,dying);
        flinch=hurt==0?0:bump(10-hurt+partial,0,1.8,2,9)*alive;
        toll=p.span(TOLL,0,9,57,76)*alive;
        open=p.span(TOLL,59,65,68,78)*alive;
        crush=p.span(CRUSH,0,4,32,38)*alive;
        load=p.span(CRUSH,2,11,12,16.9)*alive;
        drop=p.span(CRUSH,12,17,25,34)*alive;
        settle=p.span(CRUSH,0,3.8,4.2,8)*alive;
        shake=p.a==CRUSH?ring(f,17,1.26,.36)*step(30,26,f)*alive:0;
        stepPhase=p.stride*1.22;
        walk=smooth(1.63*p.speed)*(1-max(crush,max(toll,open)))*alive;
        sway=sin(stepPhase)*walk;
        roll=cos(stepPhase)*walk;
        inhale=(sin(t*.084)+.24*sin(t*.168))*(1-max(crush,toll))*alive;
        if(p.a==TOLL)for(int n=0;n<3;n++){
            double d=f-TOLL.impact-20*n;
            double power=.85+.14*n;
            pull+=power*bump(d,-14,-6,-4,0)*alive;
            peal+=power*bump(d,-4,0,.22,6)*alive;
            kick+=power*ring(d,0,1.18,.40)*step(13,9,d)*alive;
            after+=power*ring(d,0,.51,.19)*step(17,12,d)*alive;
            // Relative to the moving cup: 43 degrees brings the 6.8-unit
            // bob just inside the inner casting. It immediately swings back.
            clapper+=(n==1?-1:1)*(43*bump(d,-5,0,0,5)-25*bump(d,4,8,8,14))*alive;
        }
    }

    private void apply(){
        double weight=-1.52*sway+1.24*pull-.8*peal-.76*after+1.54*load-.6*settle;
        double squat=2.04+walk*(1.4+.84*cos(2*stepPhase))+.72*toll+1.16*peal+
            2.64*open+2.01*settle+4.96*drop-.76*load+7.6*kneel+.6*flinch-.42*shake;
        double hipYaw=-4.5*sway-5.8*pull+4*peal-9*load+12*drop;
        b("hips").shift(weight,.25*inhale-squat,1.8*open-1.6*load+1.2*kneel)
                .rotate(0,hipYaw,0);
        feet();

        double lean=1.35*inhale+2.6*walk+2.6*pull-2.2*peal-2.4*after+
                    11*open+4.2*settle-8.5*load+30*drop-3*shake-6*flinch+23*collapse;
        double turn=4*sway-15*pull+9*peal+6*after-23*load+30*drop+8*flinch-12*collapse;
        double bank=2.74*sway-5.8*pull+2*peal+4*kick+3.4*open-7*load+
                    22*drop-2.41*shake+5*flinch-9*collapse;
        // The chest pivot sits above the waist; place it on the rotated spine.
        V spine=Y.times(31.22).rot(lean,turn,bank).y(-hipYaw);
        b("chest").shift(spine.x(),spine.y()-31.22,spine.z());
        orientation(b("chest"),lean,turn,bank);
        orientation(b("bell"),.46*lean+2.33*roll-2.5*after+9*drop-3*shake-5*collapse,
                    .72*turn+2*inhale,bank*.17+2.41*roll+7*after+1.8*kick-3*shake+4*flinch);
        double tongue=clapper+(1-toll)*(sin(t*.129)*5+12*sway)+5*shake;
        b("tongue").rotate((1-toll)*(4*sin(t*.114)+9*roll+12*load-18*drop)+9*collapse,0,
                          Math.clamp(tongue,-43.,43.));
        double scan=(bump(t%174,19,26,39,45)-bump(t%174,86,94,105,114))*(1-max(crush,toll))*alive;
        orientation(b("head"),p.pitch*.68+1.14*inhale+6*pull-3*peal-4*flinch+19*drop+23*open+26*collapse,
                    .65*p.yaw+17*scan-13*pull+2*peal+7*drop-6*open,bank*.36+4*scan);
        b("head").shift(0,-1.12*open-.91*flinch-1.6*collapse,0);
        arms();
        vestments();
    }

    private void feet(){
        for(int i=0;i<2;i++){
            int side=2*i-1;
            String k=SIDE[i];
            double stride=(stepPhase/PI+i+.5)%2;
            double swing=max(0,stride-1);
            double forward=stride<1?1-2*stride:2*smooth(swing)-1;
            double lift=sin(PI*swing)*sin(PI*swing)*walk;
            double plant=i==0?p.span(CRUSH,8,11,11.3,15)+p.span(CRUSH,26,29.3,29.6,34):0;
            double strideOut=i==0?p.span(CRUSH,8,15,26,34):0;
            double brace=i==1?p.span(TOLL,0,4,4,8)+p.span(TOLL,68,73,73,78):0;
            V ankle=new V(side*(9.3+1.6*lift+(i==1?3*toll:0)+1.4*kneel),
                          3.05+4.12*lift+(3.8*plant+2.6*brace)*alive,
                          8.76*forward*walk-side*1.35+6.9*strideOut*alive-1.6*load+3.1*kneel);
            limb(b("thigh"+k),b("shin"+k),b("foot"+k),ankle,new V(.36*side,0,1),true);
            orientation(b("foot"+k),lift*(18-27*swing)+6*plant,side*(9+6*toll)+3*drop,-side*lift*2);
            // The rigid greave telescopes up into the knee as he crouches.
            // Compensate in its own frame to keep the boot planted.
            var shin=b("shin"+k);
            V vertical=Y.localAxis(shin);
            double rise=Math.clamp(9.01*vertical.y()+5*(abs(vertical.x())+abs(vertical.z()))+.15-ankle.y(),0.,2.15);
            V up=Y.times(rise).localAxis(shin.parent);
            shin.shift(up.x(),up.y(),up.z());
            b("foot"+k).shift(-rise*vertical.x(),-rise*vertical.y(),-rise*vertical.z());
        }
    }

    private Grip chime(Grip rest){
        Grip g=rest.towards(new Grip(-29,30,8,50,-6),toll);
        for(int n=0;n<3;n++){
            double d=f-(TOLL.impact+20*n);
            if(d< -14||d>10)continue;
            Grip up=new Grip(-33.5+n*.68,40+5*n,3+n,38+5*n,-27-8*n);
            g=g.towards(up,bump(d,-14,-6,-4,0)*alive);
            // Hit the front shoulder of the bronze casting. Compute the grip
            // backwards from the rotating rim, so it travels with the bell.
            V contact=new V(-16.9,8.2,15.9).world(b("rim"));
            V wrist=contact.sub(new V(-12,0,.1).z(18).y(141));
            g=g.towards(new Grip(wrist,141,18),bump(d,-4,0,.05,6)*alive);
        }
        return g;
    }

    private void arms(){
        Grip hand=new Grip(-25.5+roll,23.5+inhale+1.7*walk,8+6*sway,
                19+4*inhale+13*sway,17+1.42*inhale+6*roll);
        if(p.a==TOLL)hand=chime(hand);
        if(p.a==CRUSH)hand=hand.towards(crushAt(f),crush);
        hand=hand.towards(new Grip(-25,17.4,14,55,33),open);
        hand=hand.towards(new Grip(-30,25,2,35,-5),flinch*(1-max(crush,toll)));
        hand=hand.towards(new Grip(-24,10.6,14,28,25),kneel);
        hand=hand.towards(new Grip(-23,9.3,19,32,18),collapse);
        limb(b("armr"),b("forer"),b("handr"),hand.pos,new V(-1,-.28,-.85),false);
        // Tilt the haft in its local plane before rotating that plane
        // towards the target. Grip.head uses exactly this ordering.
        frame(b("handr"),X.z(hand.tilt).y(hand.bearing),Y.z(hand.tilt).y(hand.bearing),Z.y(hand.bearing));

        // A counterweight, not a second striker. The free arm braces for the
        // downstroke and trails the twisting frame during the return swing.
        V left=new V(24.6+roll,23.6+inhale+walk,5-6*sway);
        left=mix(left,new V(30,35,13),min(1,pull));
        left=mix(left,new V(27,29,-5),min(1,peal));
        left=mix(left,new V(22,39,22),load);
        left=mix(left,new V(25,27,-4),drop);
        left=mix(left,new V(22,18,14),open);
        left=mix(left,new V(22,12,15),kneel);
        limb(b("arml"),b("forel"),b("handl"),left,new V(.93,-.33,-.95),false);
        orientation(b("handl"),-12-9*sway-29*load+31*drop-9*pull+15*kick,8+8*roll,-5-12*pull-16*kneel);
    }

    private void vestments(){
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            orientation(b("stole"+k),-13+3*inhale-6*walk+4*roll-9*abs(kick)-13*drop-6*open-13*collapse,
                        14*s+6*after,-4*s+7*sway+14*kick+7*after+11*shake);
            double flutter=13*kick-12*after+17*shake+6*roll;
            orientation(b("tape"+k),-13+9*s*sway-18*load-9*peal+flutter,5*s,
                        -7*s+8*roll+flutter+7*drop);
            orientation(b("gold"+k),-12+7*s*sway-24*load-16*peal+.64*flutter,
                        6*s,8*s+3*inhale+12*roll+.78*flutter+10*drop);
        }
        double pulse=min(1,peal+.53*abs(kick)+.56*abs(shake));
        b("fissure").fade((1-collapse)*(.32+.1*inhale+.77*pulse+.26*load+.68*open));
        b("hammerlight").fade((1-kneel)*(.2*toll+.65*pull+.9*pulse+load+.32*drop));
        // Tactics.defend applies vulnerability before armour after the third peal.
        boolean exposed=p.a==TOLL&&f>=61;
        double guard=exposed?0:smooth(p.aura/7.)*alive;
        b("shield").rotate(0,t*3.4,0).shift(0,1.2*sin(.19*t),0).fade(guard);
    }
}
