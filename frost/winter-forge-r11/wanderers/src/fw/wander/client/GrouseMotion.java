package fw.wander.client;

import static fw.wander.client.Performance.*;
import static fw.wander.Move.*;
import static java.lang.Math.*;

/** The capercaillie. +Z is forward, 24 model units per block. No per-entity
 * pose history: animation and trails agree even when a client skips frames. */
final class GrouseMotion {
    private static final String[] FEATHERS={"quill-5","quill-4","quill-3","quill-2","quill-1","quill0",
        "quill1","quill2","quill3","quill4","quill5"};
    private static double mix(double a,double b,double u){return a+(b-a)*u;}
    private static V mix(V a,V b,double u){return a.plus(b.sub(a).times(u));}

    // Angles are unwrapped to avoid flips as the wrist passes the midline.
    record Grip(V center,double bearing,double elevation,double roll){
        Grip(double x,double y,double z,double bearing,double elevation,double roll){
            this(new V(x,y,z),bearing,elevation,roll);
        }
        Grip blend(Grip b,double u){
            return new Grip(mix(center,b.center,u),mix(bearing,b.bearing,u),
                mix(elevation,b.elevation,u),mix(roll,b.roll,u));
        }
        V rotate(V v){return v.y(roll).x(90-elevation).y(bearing);}
        V tip(){return center.plus(rotate(new V(5.3,28.76,1)));}
    }

    // Frame / fist in model space / blade bearing, elevation and twist.
    // The wrist leads, the point catches up at frame 11, then runs past it.
    private static final double[][] CUT_KEYS={
        { 0, -18, 19,  7, -58, 46,  0},
        { 3, -20, 24,  3, -65, 57, -8},
        { 6, -20.6, 32.5, -5.3, -98, 50,-19},
        { 8, -22.2, 34.6,  3,-101, 28,-14},
        { 9, -20.4, 33, 13.5, -81, 19, -6},
        {10, -14, 29, 21, -47, 10,  4},
        {11,  -4, 25, 25, -2.6, 1, 10},
        {12,   6, 22, 23,  43,-11, 17},
        {13,  10.1, 20.5, 19,  79,-19, 22},
        {15,  10.5, 19.8, 15, 102,-23, 30},
        {17,   9.5, 19.8, 16,  97,-20, 26},
        {20,   0, 19.3, 19,  65,-11,  7},
        {23, -12, 20, 16,  12, 24, -9},
        {26, -18, 21, 10, -51, 53, -4},
        {28, -18, 19,  7, -58, 46,  0}
    };
    private static double slope(int i,int column){
        if(i==0||i==CUT_KEYS.length-1)return 0;
        var a=CUT_KEYS[i-1];var b=CUT_KEYS[i];var c=CUT_KEYS[i+1];
        double u=(b[column]-a[column])/(b[0]-a[0]);
        double v=(c[column]-b[column])/(c[0]-b[0]);
        return u*v<=0?0:2*u*v/(u+v);
    }
    private static double curve(int i,int col,double u,double dt){
        double v=1-u;
        return mix(CUT_KEYS[i][col],CUT_KEYS[i+1][col],smooth(u))+
            dt*u*v*(v*slope(i,col)-u*slope(i+1,col));
    }
    static Grip stroke(double tick){
        int i=0;
        while(i<CUT_KEYS.length-2&&tick>CUT_KEYS[i+1][0])i++;
        double dt=CUT_KEYS[i+1][0]-CUT_KEYS[i][0],u=sat((tick-CUT_KEYS[i][0])/dt);
        return new Grip(curve(i,1,u,dt),curve(i,2,u,dt),curve(i,3,u,dt),
                        curve(i,4,u,dt),curve(i,5,u,dt),curve(i,6,u,dt));
    }

    private final Performance p;
    private final double t,f,gait,walk,cut,load,slash,guard,stagger,block,flinch,fall,fold;
    private final double beat,breath,brace,drive,stop;
    private Rig.Bone b(String name){return p.b(name);}
    static void pose(Performance p,int hurt,int death,float partial){
        new GrouseMotion(p,hurt,death,partial).apply();
    }
    private GrouseMotion(Performance p,int hurt,int death,float partial){
        this.p=p;t=p.t;f=p.f;
        double dying=death==0?0:death-1+partial;
        fall=step(0,12,dying);fold=step(4,17,dying);
        double live=1-step(0,7,dying);
        flinch=hurt==0?0:bump(10-hurt+partial,0,1.8,2,9)*live;
        cut=p.span(CUT,0,3,22,28)*live;
        load=p.span(CUT,0,6.2,6.6,11.4)*live;
        slash=p.span(CUT,6.1,13.3,15.2,25.5)*live;
        guard=p.span(WARD,0,6.8,26.5,31.7)*live;
        stagger=p.span(WARD,26,30.5,31,38)*live;
        double since=96-p.aura+partial;
        block=guard*bump(since,0,1.4,1.6,6);
        brace=p.span(WARD,0,6.7,30,38)*live;
        drive=p.span(CUT,6.7,10.6,15,24.5)*live;
        stop=p.a==CUT?ring(f,11,.99,.31)*step(26,20,f)*live:0;
        gait=p.stride*1.36;
        walk=smooth(p.speed*1.6)*(1-max(cut,brace))*live;
        beat=sin(gait)*walk;
        breath=(sin(t*.119)+.24*sin(t*.238-.38))*(1-.63*max(guard,cut))*live;
    }

    private void apply(){
        double bob=-.82*walk*cos(2*gait);
        double weight=-1.24*beat+.96*load-1.42*drive+1.24*guard+.35*sin(t*.079);
        double drop=2.65+.65*walk+2.55*load+2.84*drive+1.5*guard+block+2.35*stagger+7.8*fall;
        double twist=-5*beat-12*load+19*slash-8*guard+6*flinch;
        b("hips").shift(weight,.25*breath+bob-drop,-1.7*load+2.44*drive-1.34*guard-1.4*fall)
            .rotate(0,twist,1.2*beat-1.5*flinch);
        feet();
        double coil=p.span(CUT,0,5.7,6.1,13.3);
        double yaw=10*beat-25*coil*(1-fall)+41*slash-12*guard+9*stagger-9*flinch;
        double pitch=3+1.64*breath+4*walk-7*load+12*drive+2*stop-4*guard
                    -7*block+14*stagger-10*flinch+30*fold;
        b("chest").rotate(pitch,yaw,2.4*beat-6*load+6*slash+2*guard-4*block+6*flinch-7*fold);
        // A bird's gaze stays locked through the cut. In repose it makes two
        // brisk checks, holding still between them instead of endlessly nodding.
        double watch=t%143;
        double alert=(1-max(cut,brace))*(1-walk)*(1-fall);
        double scan=alert*(bump(watch,13,16,27,31)-.76*bump(watch,49,51,58,63));
        double nod=walk*sin(2*gait-.83);
        orientation(b("head"),p.pitch+1.6*nod-4*scan+5*guard+9*stagger-13*flinch+41*fold,
                    p.yaw+17*scan+5*load+7*slash-8*flinch-11*fold,
                    -9*scan+1.5*breath-4*guard+7*block+6*flinch+9*fold);
        b("head").shift(0,-bob*.68-.42*nod,.86*nod+1.4*scan+1.74*guard);
        double blink=max(bump(watch,11,12.3,12.7,14),bump(watch,97,98.4,98.8,100));
        for(String k:SIDE)b("eye"+k).scale(1,1-.94*max(fold,max(.67*flinch,blink)),1);
        plumage();
        hands();
    }

    private void feet(){
        for(int i=0;i<2;i++){
            int side=2*i-1;
            String k=SIDE[i];
            // Constant-speed contact under the body, lifted arc on the return.
            double phase=(gait/PI+i+.5)%2;
            double swing=max(0,phase-1);
            double forward=phase<1?1-2*phase:2*smooth(swing)-1;
            double arc=sin(PI*swing);
            double rise=walk*arc*arc;
            double shuffle=i==0?p.span(CUT,6,8.7,8.8,11):p.span(CUT,8,11,11.3,14);
            double recoil=i==0?p.span(CUT,16.3,20,20.2,24.5):p.span(CUT,20,22.4,22.5,26.8);
            double plant=i==0?p.span(WARD,0,3.8,3.9,6.8)+p.span(WARD,30,34,34.2,38)
                                 +p.span(CUT,0,3.4,3.5,6.4):0;
            double lift=3.73*rise+(1-fall)*(3.5*shuffle+1.83*recoil+1.73*plant);
            double step=i==0?5.9*p.span(CUT,6.7,10.6,16.3,24.5)-2.6*load+4.4*brace
                                :4.6*p.span(CUT,8,13.6,20,26.8);
            double fore=8.05*walk*forward-side*(1+step*(1-fall))+side*fall*2;
            V ankle=new V(side*(5.2+(i==0?2.45:.24)*brace+1.4*cut+1.05*rise+1.2*fall),2.1+lift,fore);
            limb(b("thigh"+k),b("shin"+k),b("foot"+k),ankle,new V(.25*side,0,1),true);
            orientation(b("foot"+k),rise*(23-36*swing)+6*shuffle,side*(9+8*brace+7*fall)-7*slash,-side*rise*4);
        }
    }

    private void plumage(){
        // The primaries open from the centre out, then close from the edges.
        b("fan").rotate(1.7*breath-5*walk-10*load+6*guard-8*block-13*stagger-32*fold,
                       5*beat+8*load-14*slash+7*stop,2.4*sin(.13*t)+5*flinch-4*block);
        for(int j=-5;j<=5;j++){
            double delay=abs(j)*.42,phase=.138*t-j*.53;
            double spread=p.span(WARD,1+delay,6+delay,26-delay*.2,31-delay*.42);
            double close=p.span(CUT,1+delay,6+delay,8,14+delay);
            double burst=p.span(CUT,8+delay,12+delay,14+delay,23+delay);
            double settle=p.a==CUT?ring(f,11+delay,.96,.29)*step(27,22,f):0;
            double angle=-2.2+.22*sin(phase)-1.4*walk+4.4*spread-3.1*close+3.1*burst
                        +.8*settle-3.2*stagger+1.5*flinch;
            b(FEATHERS[j+5]).rotate(1.6*sin(phase)-4*close+4*settle-3*block,0,
                                   j*mix(angle,-8.1,fold)+.84*sin(phase));
        }
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            b("lapel"+k).rotate(-2*breath-3*stagger,s*2*guard,s*2*walk);
            b("hem"+k).rotate(2+2*breath+9*walk-11*s*beat+19*drive+10*stop-8*block-15*fold,
                -s*6*load+s*8*slash, s*(3*sin(.16*t+i)+8*drive+7*fold));
        }
        for(int i=0;i<3;i++){
            double whip=p.a==CUT?ring(f,10.6+i*.45,1.05,.26)*step(27,23,f):0;
            b("seal"+i).rotate(-5-4*sin(.15*t+i)-14*walk-11*drive-10*whip-24*fold,
                               0,5*sin(.16*t+i*.71)+14*beat-16*load+19*slash+28*whip);
        }
    }

    private void hands(){
        Grip hand=new Grip(-18+.4*breath,19+breath+walk,7+beat*4.3,
                           -58+2*breath,46-6*beat+1.9*breath,3*sin(.14*t));
        if(cut>0)hand=hand.blend(stroke(f),cut);
        hand=hand.blend(new Grip(-9,22.5+breath,17.1-3.4*block,83,41+9*block,14-6*block),guard);
        hand=hand.blend(new Grip(-19,15,12,-49,-9,-17),stagger);
        hand=hand.blend(new Grip(-20,21,3,-80,59,-9),flinch*(1-max(cut,guard)));
        hand=hand.blend(new Grip(-13,6.1,14,-67,-9,-9),fall);
        limb(b("armr"),b("forer"),b("handr"),hand.center,new V(-.79,-.67,-1),false);
        frame(b("handr"),hand.rotate(X),hand.rotate(Y),hand.rotate(Z));
        b("sabre").rotate(-7,0,-37);
        b("arc").show(false); // The trail now follows the swept tip in Signs.
        double charge=p.aura>0?smooth(p.aura/5.):0;
        double flare=p.span(CUT,6.4,10.45,11.7,16);
        b("edge").fade((1-fold)*max(.23+.07*breath,max(charge,max(flare,.72*guard+.28*block))));
        for(int j=0;j<3;j++){
            double a=t*.22+j*2;
            b("wisp"+j).shift(0,1.38*sin(a)+3*flare,0).size(.64+.26*sin(a*1.6)+.45*flare+.29*charge);
        }
        // The knot and the brass weight hang in model space, not in the
        // rotating frame of the wrist. They lag each change of direction.
        orientation(b("tail"),8*beat+11*guard+19*load-25*drive+18*stop,
                    0,11*sin(.19*t)+17*beat-17*block-32*load-39*slash+34*stop);
        V bell=new V(17.6-.42*breath,20+breath+walk,6-4.1*beat);
        bell=mix(bell,new V(12,29,18),load);
        bell=mix(bell,new V(19,22,-7),slash);
        bell=mix(bell,new V(16.1,32.2+breath,13.2-4*block),guard);
        bell=mix(bell,new V(17,17,9),stagger);
        bell=mix(bell,new V(16,23,4),flinch*(1-guard));
        bell=mix(bell,new V(13,13.6,16),fall);
        limb(b("arml"),b("forel"),b("handl"),bell,new V(.83,-.68,-1),false);
        orientation(b("handl"),-12-34*guard-8*beat,8+12*slash,-6+12*guard);
        double swing=p.a==WARD?ring(f,5.6,.59,.13)*step(35,25,f):0;
        orientation(b("rope"),8*sin(.16*t)+22*beat+23*load-34*drive+48*swing-27*block+8*stop,
                   0,6*sin(.21*t)+9*beat-17*guard+23*slash+22*stop+26*fold);
    }
}
