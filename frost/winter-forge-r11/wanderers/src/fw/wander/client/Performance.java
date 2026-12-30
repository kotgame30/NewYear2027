package fw.wander.client;

import fw.wander.*;
import static java.lang.Math.*;
import static fw.wander.Move.*;

/** Poses are evaluated from the server's action clock. All joint offsets are
 * relative to the authored rest pose. No feedback from FPS or last entity. */
final class Performance {
    static final String[] SIDE={"r","l"};
    static final String[] QUILL={"quill-5","quill-4","quill-3","quill-2","quill-1","quill0",
        "quill1","quill2","quill3","quill4","quill5"};
    static double sat(double v){return Math.clamp(v,0.,1.);}
    static double smooth(double v){v=sat(v);return v*v*(3-2*v);}
    static double step(double a,double b,double v){return smooth((v-a)/(b-a));}
    static double bump(double t,double a,double b,double c,double d){return step(a,b,t)*(1-step(c,d,t));}
    static double pulse(double t,double a,double w){
        double v=(t-a)/w;return exp(-v*v);
    }
    static double ring(double t,double phase,double rate,double decay){
        double d=max(0,t-phase);return sin(d*rate)*exp(-d*decay);
    }
    static void pose(Rig r,Walker e,float p,float age,float yaw,float pitch){
        double pace=e.prevPace+p*(e.pace-e.prevPace);
        double stride=e.prevStride+p*(e.stride-e.prevStride);
        Move a=e.motion();
        double f=a==IDLE?0:e.phase()+p;
        // Interpolate from the same world direction as the server projectile.
        double aimPitch=pitch;
        if(a==SCRIPT){
            var offset=e.focus().subtract(e.position());
            aimPitch=toDegrees(atan2(1.07-offset.y,max(.1,offset.horizontalDistance())));
        }else if(a.aims()){
            var offset=e.focus().subtract(e.position());
            aimPitch=toDegrees(atan2(e.kind.eyes-(a==SCOPE?.32:.47)-offset.y,max(.1,offset.horizontalDistance()-.82)));
        }
        var pose=new Performance(r,a,age+(e.getId()&63)*4.37,f,pace,stride,yaw,pitch,aimPitch,e.charge(),e.aura(),e.echo);
        pose.animate(e.kind);
        double hurt=max(0,e.hurtTime-p);
        if(hurt>0){
            double t=sin(PI*min(hurt/10,1));
            r.b("root").rotate(-2.6*t,0,1.8*t).shift(0,.63*t,-.55*t);
        }
        if(e.deathTime>0)r.b("root").fade(1-step(10,20,e.deathTime+p));
    }
    final Rig rig;final Move a;
    final double t,f,speed,stride,wave,alt,breathe,yaw,pitch,aim;
    final int charge,aura;
    final boolean echo;
    Performance(Rig rig,Move a,double t,double f,double speed,double stride,double yaw,double pitch,
            double aim,int charge,int aura,boolean echo){
        this.rig=rig;this.a=a;this.t=t;this.f=f;this.charge=charge;this.aura=aura;this.echo=echo;
        this.speed=speed;this.stride=stride;wave=sin(stride)*speed;alt=cos(stride)*speed;
        breathe=sin(t*.119);
        this.yaw=-Math.clamp(yaw,-54.,54.)*(a==IDLE?.87:.24);
        this.pitch=Math.clamp(pitch,-30.,32.)*(a==IDLE?.69:.29);
        this.aim=Math.clamp(aim,-41.,57.);
    }
    Rig.Bone b(String name){return rig.b(name);}
    double span(Move m,double from,double in,double out,double to){
        return a==m?bump(f,from,in,out,to):0;
    }
    void animate(Kind kind){
        switch(kind){
            case CAPERCAILLIE->hunter();
            case BELL->bell();
            case DANCER->harlequin();
            case WIDOW->veil();
            case LYNX->hunt();
            case SMITH->smith();
            case STAG->hart();
            case OWL->marksman();
            default->{}
        }
        // Keep boot soles resting on the ground through torso twists. A rising
        // foot follows a sinusoid and tips its toes down on the passing step.
        double sole=switch(kind){
            case CAPERCAILLIE->2.1;case BELL->3.05;case DANCER->5.0;case SMITH->2.72;case OWL->2.84;
            default->0;
        };
        if(sole>0)for(int i=0;i<2;i++){
            int side=i*2-1;
            String k=SIDE[i];Rig.Bone foot=b("foot"+k);
            double lift=max(0,-side*alt);
            double outward=kind==Kind.DANCER?31:kind==Kind.SMITH?10:7;
            orientation(foot,12*lift,side*outward+4*wave,-side*lift*3);
            double dh=sole+lift*(kind==Kind.DANCER?4.7:3.43)-O.world(foot).y;
            var thigh=b("thigh"+k);
            V adjust=new V(0,dh,0).localAxis(thigh.parent);
            thigh.shift(adjust.x,adjust.y,adjust.z);
        }
    }
    void gait(double arc,double spring){
        b("hips").shift(0,speed*(.37-.58*cos(2*stride))*spring,0).rotate(0,-wave*5.2,alt*1.6);
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];double lift=max(0,-s*alt);
            b("thigh"+k).rotate(s*wave*arc-10*lift,0,0);
            b("shin"+k).rotate(26*lift,0,0);
            b("foot"+k).rotate(-s*wave*arc*.76-8*lift,0,0);
        }
    }
    // Express a grip or an articulated endpoint in model coordinates.
    record V(double x,double y,double z){
        V plus(V v){return new V(x+v.x,y+v.y,z+v.z);}
        V sub(V v){return new V(x-v.x,y-v.y,z-v.z);}
        V times(double v){return new V(x*v,y*v,z*v);}
        double len(){return sqrt(x*x+y*y+z*z);}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        V unit(){return times(1/max(.0001,len()));}
        V x(double deg){double a=toRadians(deg);return new V(x,y*cos(a)-z*sin(a),y*sin(a)+z*cos(a));}
        V y(double deg){double a=toRadians(deg);return new V(x*cos(a)+z*sin(a),y,-x*sin(a)+z*cos(a));}
        V z(double deg){double a=toRadians(deg);return new V(x*cos(a)-y*sin(a),x*sin(a)+y*cos(a),z);}
        V rot(double x,double y,double z){return x(x).y(y).z(z);}
        V world(Rig.Bone b){
            if(b==null)return this;
            V p=new V(x*b.sx,y*b.sy,z*b.sz).rot(b.ax+b.rx,b.ay+b.ry,b.az+b.rz);
            return new V(b.tx+b.x+p.x,b.ty+b.y+p.y,b.tz+b.z+p.z).world(b.parent);
        }
        V localAxis(Rig.Bone b){
            if(b==null)return this;
            return localAxis(b.parent).z(-b.az-b.rz).y(-b.ay-b.ry).x(-b.ax-b.rx);
        }
    }
    static final V X=new V(1,0,0),Y=new V(0,1,0),Z=new V(0,0,1),O=new V(0,0,0);
    static void orientation(Rig.Bone b,double x,double y,double z){
        frame(b,X.rot(x,y,z),Y.rot(x,y,z),Z.rot(x,y,z));
    }
    static void frame(Rig.Bone b,V u,V v,V w){
        V d=u.localAxis(b.parent),e=v.localAxis(b.parent),n=w.localAxis(b.parent);
        b.rx=(float)toDegrees(atan2(e.z,n.z))-b.ax;
        b.ry=(float)toDegrees(atan2(-d.z,hypot(d.x,d.y)))-b.ay;
        b.rz=(float)toDegrees(atan2(d.y,d.x))-b.az;
    }
    void hunter(){
        double ward=span(WARD,0,7,26,37),fold=span(WARD,23,30,31,38);
        double prep=span(CUT,0,6,6.6,11),cut=span(CUT,6.4,11.6,15,28);
        double snap=a==CUT?ring(f,11,.88,.18):0;
        double reveal=span(WARD,4,7,26,33);
        gait(26,1);
        b("hips").shift(0,.32*breathe-1.6*prep-1.3*cut,0).rotate(0,-9*prep+18*cut,0);
        b("chest").rotate(2+2*breathe-9*prep+13*cut-3*ward,6*wave-17*prep+23*cut-11*ward,3*alt+3*cut);
        b("head").rotate(pitch-1.5*breathe+6*ward-7*cut,yaw-7+16*prep-22*cut,-3*ward+2*sin(.09*t));
        double blink=1-.93*pulse(t%91,4,1.25);
        b("eyel").scale(1,blink,1);b("eyer").scale(1,blink,1);
        b("fan").rotate(2*sin(.134*t)+7*ward-8*cut,3*wave,2*alt+3*snap);
        for(int j=-5;j<=5;j++){
            b(QUILL[j+5]).rotate(1.7*sin(.16*t+j*.5),0,1.05*sin(t*.16-j*.51)+j*(.95*ward-4.4*fold-2.6*cut));
        }
        for(int i=0;i<2;i++){
            int s=i*2-1;
            String k=SIDE[i];
            b("hem"+k).rotate(4+4*breathe+8*speed-9*s*wave+10*cut,4*s*cut,2*s*sin(.16*t+i));
            b("arm"+k).rotate(-s*wave*13+2*breathe,0,s*(6+1.6*breathe));
            b("fore"+k).rotate(2*sin(t*.14+i),0,1.6*alt);
        }
        for(int i=0;i<3;i++)b("seal"+i).rotate(-3*sin(.132*t+i)-14*speed-16*cut,0,6*sin(.16*t+i*.71)+13*wave+24*snap);
        b("armr").rotate(-43*ward+24*prep-65*cut,-16*prep+13*cut,18*ward-38*prep+54*cut);
        b("forer").rotate(-19*ward-12*prep+10*cut,9*ward,35*cut+10*prep);
        orientation(b("handr"),1+6*wave+4*ward+56*cut,-4-20*prep+24*cut,7-40*ward+23*prep-41*cut);
        b("sabre").rotate(25*cut+4*snap,8*ward,-42*ward-27*cut+7*snap);
        b("tail").rotate(10*wave-25*cut,0,8*sin(t*.24)-16*ward+32*snap);
        b("arc").fade(span(CUT,8.5,10.6,12,16)*.86);
        b("edge").fade(aura>0?.95:max(.24+.08*breathe,reveal));
        for(int j=0;j<3;j++)b("wisp"+j).shift(0,sin(.22*t+j)*2,0).size(.8+.34*sin(t*.41+j*2));
        b("arml").rotate(-37*ward-15*prep+23*cut,-17*ward,18*ward-20*cut);
        b("forel").rotate(-37*ward-5*cut,0,-13*ward);
        orientation(b("handl"),-12-26*ward,7,-4+8*ward);
        b("rope").rotate(13*wave+28*ward-64*span(WARD,3,7,9,15)-18*cut,0,8*sin(.16*t)+17*wave+18*cut);
    }
    void bell(){
        double music=span(TOLL,0,9,58,75),lift=span(CRUSH,0,11,12,17),strike=span(CRUSH,12,17,21,37);
        double wind=0,hit=0,rebound=0,peal=0;
        if(a==TOLL)for(int n=0;n<3;n++){
            double tick=14+n*20;
            wind+=bump(f,tick-14,tick-6,tick-4,tick);
            hit+=bump(f,tick-4,tick,tick+1,tick+7);
            rebound+=ring(f,tick,.68,.22);
            peal+=pulse(f,tick+1,3.8);
        }
        gait(22,1.22);
        b("hips").shift(0,.27*breathe-1.42*hit-2.27*strike,0).rotate(0,-7*wind+10*hit,0);
        b("chest").rotate(1.33*breathe-5*lift+7*strike,3*wave,-2.62*wind+3.1*hit-1.66*rebound);
        b("bell").rotate(1.77*alt+2.1*sin(t*.108)-2*lift,1.66*breathe,1.62*wave+4.8*rebound+1.6*hit);
        b("tongue").rotate(8*wave+4*sin(t*.157),0,-5*sin(t*.1)+20*wind-23*hit-13*rebound);
        b("head").rotate(.69*pitch+2*breathe-6*strike,.66*yaw-22*music,3*wind-6*hit);
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            b("stole"+k).rotate(-3*breathe-4*speed+3*alt-9*abs(rebound)-9*strike,0,3*wave+5*rebound);
            b("arm"+k).rotate(-12*s*wave,0,s*(3.25+1.4*breathe));
            b("tape"+k).rotate(-3*breathe+6*s*wave-5*hit,0,-6*wave+4*rebound);
            b("gold"+k).rotate(-3*sin(.174*t)+5*s*wave-8*hit,0,2*wave-5*rebound);
        }
        b("armr").rotate(-15*music-16*wind+3*hit-84*lift-22*strike,6*music,-17*wind+14*hit-23*lift+24*strike);
        b("forer").rotate(-18*music-16*wind+11*hit-8*lift+6*strike,-10*music,-3*wind+14*hit);
        orientation(b("handr"),3*wave+65*lift,24+20*music+49*strike,16-21*wind-23*lift+5*alt);
        orientation(b("hammer"),2*wave-4*lift,17+33*music+12*wind+97*hit+40*lift+67*strike,
                    17+6*wave-47*wind-72*lift-25*hit+43*strike-4*rebound);
        b("arml").rotate(-15*music-15*lift+17*strike,0,6*hit+9*lift);
        b("forel").rotate(-8*music+5*alt,0,-5+4*breathe);
        b("fissure").fade(.55+.13*breathe+.39*peal+.43*span(TOLL,52,59,74,78));
        b("hammerlight").fade(.71*wind+peal+lift+.44*strike);
        b("shield").rotate(0,t*3.4,0).shift(0,1.2*sin(.19*t),0).fade(aura>0?min(1,aura/8.):0);
    }
    void harlequin(){
        double left=span(CROSS,0,8,9.5,13)+span(RIPOSTE,0,5,5,8);
        double first=span(CROSS,9,13,16,24)+span(RIPOSTE,5,8,11,23);
        double right=span(CROSS,14,22,23,27);
        double second=span(CROSS,23,27,31,37);
        double bow=span(CROSS,31,38,43,51);
        double wind=left-right,cut=first-second;
        double lunge=first+second;
        double kick=a==CROSS?ring(f,13,.83,.2)-ring(f,27,.83,.19):a==RIPOSTE?ring(f,8,.81,.22):0;
        gait(33,1.52);
        b("hips").shift(-1.6*wind+2*cut,-1.7*lunge-1.11*abs(wind)-1.9*bow+.36*breathe,.9*lunge)
            .rotate(0,-12*wind+17*cut,4*wind-5*cut);
        b("chest").rotate(2*breathe-6*abs(wind)+11*lunge+52*bow,-14*wind+16*cut+6*wave,2*sin(.093*t)+4*wind-3*cut);
        b("head").rotate(pitch+5*left-7*lunge+14*bow,yaw+18*wind-25*cut,4*sin(.074*t)+8*wind-9*cut-9*bow);
        b("stalk").rotate(-2*wave-13*bow,2*wave,27*left-30*right+5*alt+4*kick);
        b("sun").rotate(6*sin(.15*t)-18*bow,3*sin(.256*t)+16*wind,15*sin(.139*t)+26*kick+31*wind-8*wave);
        b("fringe").rotate(6*wave-34*bow,0,9*sin(.17*t)+21*kick);
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            double draw=i==0?left:right;
            double swing=i==0?first:second;
            double back=i==0?second:first;
            b("ear"+k).rotate(-39*bow-6*wave,0,-10+10*alt+5*sin(.21*t+i)+16*kick);
            b("sash"+i).rotate(8*speed-9*wave-6*sin(.18*t+i)+19*lunge,0,11*wave-19*cut-24*kick);
            b("thigh"+k).rotate(7*s*wind-8*s*cut-14*bow,0,s*(6*lunge-8*speed-11*bow));
            b("shin"+k).rotate(12*lunge+21*bow,0,-s*4*lunge);
            b("foot"+k).rotate(-8*lunge-6*bow,0,s*(7*speed+10*bow));
            double arc=7*speed+12*s*wave-23*draw+76*swing-42*back-22*bow;
            orientation(b("arm"+k),0,-s*arc,s*(77+4*sin(.13*t+1.5*i)-14*speed+35*draw-18*swing-14*back-35*bow));
            orientation(b("fore"+k),0,-s*(arc+15+19*swing),s*(83+5*breathe+11*draw-16*swing+17*bow));
            orientation(b("hand"+k),3,-s*(arc+9),s*(6*breathe-17*speed+19*draw-26*swing-32*bow));
            b("knife"+k).rotate(-3*wave+30*swing,13*s*draw,s*(13*draw-18*swing+9*kick));
            b("arc"+k).fade(i==0?span(CROSS,9,11.5,14,18)+span(RIPOSTE,5,7,9,12):span(CROSS,23,25.5,28,32));
            b("edge"+k).fade(.54+.15*sin(t*.21+i)+.5*draw+.43*swing);
        }
    }
    void veil(){
        double a1=span(FADE,0,6,9,16),a2=span(FADE,16,22,25,30);
        double fracture=aura>0?min(1,aura/8.):0;
        double warp=span(FADE,4,8,8.5,13)+span(FADE,20,24,24.5,28)*(1-fracture);
        double turn=span(FADE,6,12,17,25);
        double hide=echo?.15:warp*.52;
        double wind=span(STAB,0,5,6,9)+span(FADE,24,28,29,33)*(1-fracture);
        double cut=span(STAB,5,9,12,24)+span(FADE,29,33,36,46)*(1-fracture);
        double hover=sin(t*.102);
        b("root").fade(1-hide).tint(echo?0xbbebff:0xffffff);
        b("hips").shift(.51*sin(t*.072),1.25*hover+2.6*(a1+a2)-1.9*fracture-1.6*cut,.46*breathe)
            .rotate(0,4*breathe-26*cut+20*wind+8*a1,-2*sin(t*.112)+4*cut);
        b("chest").rotate(1.82*breathe-5*wind+15*cut+6*speed+15*fracture,-9*cut+6*wind+6*turn,-6*a1);
        b("head").rotate(3*hover+pitch-8*cut-4.8*speed+5*fracture,yaw+23*cut-20*wind-9*turn,4*sin(t*.096)+12*a1-7*a2+14*fracture);
        b("crack").show(!echo);
        b("armr").rotate(-15-2*breathe-19*a1-13*a2+24*cut,-12*a1,-13-3*hover+9*wind+25*cut);
        b("forer").rotate(-2*hover-12*a1,0,4+4*breathe);
        orientation(b("handr"),-6+8*hover,15-17*a1,4-12*wind-12*a1-10*cut);
        b("arml").rotate(5*hover-21*wind-58*cut-11*turn,0,7*hover+32*wind-11*cut);
        b("forel").rotate(-4*breathe-14*wind+24*cut,0,4+25*wind-12*cut);
        orientation(b("handl"),-12-47*cut-7*wind,15+12*wind,5*sin(.14*t)-8*wind-17*cut);
        b("dagger").rotate(-8-27*cut+13*wind,4*wave,-4*hover-28*wind);
        b("daggerfx").fade(.87*(span(STAB,6,8,10,14)+span(FADE,30,32,34,38)*(1-fracture)));
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            orientation(b("sleeve"+k),10+3*breathe+16*speed+21*cut,12*s,4*s+3*sin(.19*t+i));
            for(int j=0;j<3;j++)b("tear"+k+j).rotate(-2*hover-10*fracture,0,5*sin(t*.151+j*.42)+8*cut);
        }
        for(int j=0;j<3;j++)b("beads"+j).rotate(-6*speed-10*cut,0,4*sin(.176*t+j));
        for(int j=0;j<5;j++){
            b("veil"+j).rotate(6*sin(.14*t-j*.36)+16*speed+12*warp-16*cut,3*sin(.15*t-j*.39),3*hover);
            b("float"+j).rotate(-9+12*sin(.178*t-1.1-j*.44)+5*speed,6*hover,4*sin(.094*t));
        }
        b("dress").rotate(1.92*breathe+14*speed+10*cut-12*wind,3*hover+7*turn,sin(.15*t)*3);
        for(int j=0;j<15;j++){
            b("fold"+j).rotate(2*sin(.144*t+j*.84)-6*warp-4*cut,0,1.8*hover);
            if(j<10)b("flounce"+j).rotate(4*sin(.158*t+j*.89)-9*warp-3*cut,0,2*sin(t*.11+j));
            if(j<11)b("drop"+j).shift(0,1.36*sin(t*.14+j*.81)-.9,0).fade(.75+.25*sin(t*.21+j));
        }
        b("mirrors").shift(2*breathe,1.23*sin(.173*t),1.5*hover).rotate(0,-18*turn,0);
        for(int j=0;j<4;j++){
            b("glass"+j).rotate(8*sin(.093*t+j),12*sin(.163*t+j)+180*turn,7*sin(.14*t+j))
                .shift((2.8+1.86*j)*warp,1.45*sin(.136*t+j)-4*fracture,2.4*sin(.121*t+j))
                .size(1-.48*fracture);
            b("finger"+j).rotate(5*hover+8*j*(a1+a2),6*sin(t*.12+j),4*sin(.11*t+j));
        }
    }
    void hunt(){
        double runes=span(SCRIPT,0,8,23,29);
        double wind=span(SCRIPT,19,30,31,34)+span(LEAP,0,6,6,8);
        double leap=span(SCRIPT,31,35,38,43)+span(LEAP,6,10,14,20);
        double landing=span(SCRIPT,38,42,44,52)+span(LEAP,13,17,19,30);
        double recoil=a==SCRIPT?ring(f,24,.82,.22):0;
        double lower=2.3*runes+2.42*wind+2.02*landing;
        double bob=.31*breathe-.52*cos(2*stride)*speed;
        b("body").shift(.55*wave,bob-lower+1.6*leap,0).rotate(2*runes+1.51*alt-10*leap+7*landing,2.4*wave,-1.62*wave);
        b("neck").rotate(2*breathe-3*alt+4*wind+6*leap-5*landing,yaw*.28,0);
        b("head").rotate(-1.3*breathe+pitch-4*runes+4*leap,yaw*.66-1.6*wave,-2.16*sin(t*.088)+4.82*runes);
        b("jaw").rotate(19*runes+23*leap+9*wind+1+breathe,0,0);
        b("tail").rotate(8*speed-15*wind+17*leap+3*hoverCat(t),14*sin(t*.123)+8*wave,0);
        for(int i=0;i<3;i++)b("tail"+i).rotate(7*sin(.126*t-i*.68)-8*leap,7*sin(.134*t-.52*i),0);
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            b("ear"+k).rotate(6*sin(.117*t+i)-14*runes-22*leap-19*pulse((t+i*6)%86,15,2),0,-s*(4*runes+14*wind));
            b("eye"+k).scale(1,1-.94*pulse(t%91,7,1.38),1);
            b("cheek"+k).rotate(-6*speed-8*leap+2*hoverCat(t),0,s*(3+3*breathe));
            for(int j=0;j<3;j++)b("plate"+k+j).rotate(-2*speed+2*sin(.167*t+.73*j)+6*leap,0,2.42*wave);
            for(int j=0;j<2;j++){
                String leg=k+j;
                int dir=j==0?1:-1;
                double cycle=stride+(i==j?0:PI)+j*.34;
                double swing=sin(cycle)*speed*(1-leap),lift=max(0,-cos(cycle))*speed*(1-leap);
                double bend=5.1*lower+11*lift;
                double a1=23*swing+dir*bend-63*dir*leap-4*lift;
                double a2=-dir*2*bend+9*lift+26*dir*leap;
                b("leg"+leg).rotate(a1,0,s*(2*speed+6*wind+4*leap)).shift(0,.75*lift,0);
                b("shin"+leg).rotate(a2,0,0);
                b("paw"+leg).rotate(-.82*(a1+a2)-8*lift-22*dir*leap,0,-s*(1.3*speed+4*wind));
            }
        }
        double fly=a==SCRIPT?1-bump(f,23.9,24,44,52):1;
        b("sword").show(fly>.005).shift(0,.86*sin(.14*t)+.64*runes+4.31*leap+2.42*recoil,
            -3.27*runes+5.33*span(SCRIPT,21,24,24.5,26)).rotate(.87*breathe+aim*runes,1.7*alt,3*hoverCat(t)+6*recoil)
            .scale(fly,fly,.83+.17*fly);
        for(int j=0;j<3;j++){
            double turn=j*7+5;
            double power=a==SCRIPT?step(turn-1,turn+.3,f):.16+.1*sin(t*.171+j);
            b("ring"+j).rotate(0,0,4*sin(.161*t+j)+power*90+15*recoil).size(1+(a==SCRIPT?.21*pulse(f,turn+1,1.72):0));
            b("rune"+j).fade(power);
        }
    }
    static double hoverCat(double t){return sin(.136*t+.36);}
    /** Two-link inverse kinematics. Grip locations belong to the weapon, so
     * neither hand ever has to slide to compensate for a different aim angle.
     * Only the sleeves (siblings of the articulated endpoints) can stretch. */
    void reach(String k,V target,double upper,double lower,V pole){
        Rig.Bone shoulder=b("arm"+k),joint=b("fore"+k);
        V start=O.world(shoulder),delta=target.sub(start),n=delta.unit();
        double d=max(.001,delta.len());
        double ratio=max(1,d/(upper+lower-.08));
        double u=upper*ratio,l=lower*ratio;
        double along=(d*d+u*u-l*l)/(2*d);
        double height=sqrt(max(0,u*u-along*along));
        V elbow=start.plus(n.times(along)).plus(n.cross(pole).cross(n).unit().times(height));
        alignY(shoulder,start.sub(elbow));
        b("upper"+k).scale(1,u/upper,1);
        joint.shift(0,-u-joint.ty,0);
        alignY(joint,elbow.sub(target));
        b("sleeve"+k).scale(1,l/lower,1);
    }
    void alignY(Rig.Bone bone,V v){
        V up=v.unit(),side=up.cross(abs(up.z)<.953?Z:X).unit();
        frame(bone,side,up,side.cross(up));
    }
    void smith(){
        double raise=span(FORGE,0,12,14,19)+span(CRUSH,0,10,12,17);
        double hit=span(FORGE,14,19,24,41)+span(CRUSH,12,17,22,37);
        double shock=a==FORGE||a==CRUSH?ring(f,a.impact,.96,.29):0;
        double set=span(INLAY,0,8,19,30),swap=span(INLAY,7,11,14,22);
        double recoil=a==INLAY?ring(f,12,.87,.24):0;
        int gem=charge%3;
        gait(24,1.08);
        b("hips").shift(0,.29*breathe+1.12*raise-1.64*hit-.55*set,0).rotate(0,-9*raise+12*hit,0);
        b("chest").rotate(1.43*breathe-6*raise+17*hit+4*shock+5*set,4*wave-14*raise+9*hit,-3*raise+4*hit);
        b("head").rotate(pitch+11*raise-5*hit+19*set,yaw+9*raise-18*hit-18*set,3*sin(.11*t)-4*recoil);
        b("kiln").rotate(1.7*alt+4*shock,1.5*breathe,-3.3*wave+4*shock);
        b("fire").scale(1,1+.11*sin(t*.71)+.08*cos(t*1.7),1);
        for(int i=0;i<3;i++){
            double q=(t/32+i/3.)%1;
            b("puff"+i).shift(1.57*sin(t*.07+i)*q,q*9,-3.74*q-speed*q*5).size(.39+1.26*q)
                .rotate(0,63*q,6*sin(t*.1+i)).fade((1-q)*step(0,.2,q));
            b("socket"+i).fade(i==gem?.74+.16*breathe:0);
        }
        var hammer=b("hammer").shift(-2.01*hit+4.61*set,.48*breathe+.77*speed+26.46*raise+9.84*hit+5.51*set+1.1*shock,
                .45*wave+3.03*raise+3.61*hit+3.38*set);
        hammer.rotate(-6-7*raise+5*hit-14*set+8*recoil,3*wave-12*raise+44*hit+15*set,2*alt-52*raise+53*hit-15*set-4*shock);
        int color=gem==1?0xcf70ff:gem==2?0x50ffab:0xff521c;
        b("heart").tint(color).size(1-.39*swap+.051*breathe+.1*raise).rotate(0,0,set*45);
        b("shine").fade(.56+raise+.49*hit+swap+.13*sin(t*.26)).rotate(0,0,set*72);
        for(int i=0;i<2;i++){
            String k=SIDE[i];int s=2*i-1;
            b("skirt"+k).rotate(-10*hit-5*speed+8*s*wave,0,-s*hit*5);
            b("ear"+k).rotate(3*wave-6*shock,0,s*(2*breathe-12*shock));
            b("eye"+k).scale(1,1-.94*pulse(t%77,5,1.28),1);
            b("goggle"+k).shift(0,.5*abs(shock),0);
            b("hand"+k).shift(-s*2.7*hit,s==1?.36*swap:0,0);
            reach(k,O.world(b("hand"+k)),10,10,new V(s,-.42,-.69));
        }
    }
    void hart(){
        boolean attack=a==FAN||a==DRAW;
        double up=attack?bump(f,0,9,a.impact+5,a.length):0;
        double draw=attack?bump(f,2,a.lock(),a.impact-.37,a.impact+1):0;
        double release=attack?bump(f,a.impact-.25,a.impact+1,a.impact+6,a.length):0;
        double shock=attack?ring(f,a.impact,1.52,.38):0;
        double push=span(BUTT,0,5,5,9),bash=span(BUTT,5,9,13,30);
        double bob=.29*breathe-.47*cos(stride*2)*speed;
        b("body").shift(.51*wave,bob-.86*push-.57*up,0).rotate(-1.6*alt-5*push+3*bash,1.8*wave,-.9*wave);
        double body=18+43*up+4*wave;
        b("chest").shift(-2.8*up,0,-.8*up).rotate(1.33*breathe-6*push+14*bash,body,-1.7*alt);
        b("head").rotate(1.7*breathe+pitch+aim*.48*up-7*push+28*bash-3*shock,yaw-body+2*breathe,1.72*sin(.12*t)+6*up);
        b("tail").rotate(11*speed+5*breathe,0,9*sin(.17*t)+10*wave);
        orientation(b("shoot"),aim*up+(1-up)*(11+2*breathe+5*wave)-2.5*shock,-13*(1-up)+15*push-13*bash,21*(1-up)+3*shock);
        b("shoot").shift(0,bob-5*(1-up)+4*push-3*bash,-3.48*(1-up));
        b("bow").shift(-5*(1-up),0,-3*(1-up)+.17*draw-2.7*release);
        double pull=12.1*draw+1.81*shock;
        b("nock").shift(0,0,-pull);
        b("handl").shift(3.21*release,1.47*release,-14.5*release).rotate(0,18*release,7*draw-16*release);
        b("arrow").show(!attack||f<a.impact||f>a.length-6).fade(!attack||f<a.impact?1:step(a.length-6,a.length,f));
        for(int j=0;j<4;j++)b("fan"+j).fade(span(FAN,10+j*2,15+j*2,29.9,30));
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            b("ear"+k).rotate(8*sin(.15*t+2*i)-12*up,0,-s*(4*breathe+13*pulse((t+4*i)%56,6,2)));
            b("eye"+k).scale(1,1-.93*pulse(t%91,4,1.25),1);
            b("cloth"+k).rotate(-4*speed+2*sin(.14*t+i),0,3*wave);
            b("quiver"+k).rotate(3*wave-3*push,0,-1.6*alt);
            var grip=b("hand"+k);
            reach(k,O.world(grip),11.5,10.5,i==0?new V(-.68,-1,.22):new V(1,-.38+draw*.49,-.56));
            // Bend each limb first, then recompute both string lengths from
            // the actual nock and tip. The loose hand recoils independently.
            double bend=-s*(13*draw+3.1*shock);
            b("limb"+k).rotate(bend,0,0);
            V tip=new V(0,s*17.53,-9.41).x(bend).plus(new V(0,s*7.31,0));
            V at=new V(1.37,1.34,-10.21-pull),strand=tip.sub(at);
            Rig.Bone string=b("string"+k).shift(at.x,at.y,at.z).scale(1,strand.len(),1);
            alignY(string,new V(0,s*17.53,-9.41).world(b("limb"+k)).sub(O.world(b("nock"))));
            for(int j=0;j<3;j++){
                double w=.144*t-j*.99-i*.61;
                b("ribbon"+i+j).rotate(s*13*sin(w)+6.71*speed+(j==0?-11-8*up:2),7*sin(w*.87)+2*wave,5*cos(w));
            }
            orientation(b("scarf"+i),s*8,-s*9,3*breathe);
            for(int j=0;j<2;j++){
                String leg=k+j;
                double cycle=stride+(i==0?0:PI)+j*PI*.72;
                double swing=sin(cycle)*speed,lift=max(0,-cos(cycle))*speed;
                double crouch=(j==0?-11*up-13*push:7*up)+9*lift;
                b("leg"+leg).rotate(19*swing+crouch+3*wave-9*bash,0,s*(3.46*up+4*push));
                b("shin"+leg).rotate(-1.63*crouch,0,-s*(2*up));
                Rig.Bone foot=b("hoof"+leg);
                orientation(foot,12*lift,6*s+4*wave,0);
                double dh=3.72+3.65*lift-O.world(foot).y;
                V adjust=new V(0,dh,0).localAxis(b("body"));
                b("leg"+leg).shift(adjust.x,adjust.y,adjust.z);
            }
        }
        b("sky").shift(0,.62*sin(.14*t),0);
        b("north").size(1+.12*breathe+.28*draw);
        for(int i=0;i<5;i++){
            double v=charge>i?1:0;
            if(a==FAN)v=1-step(30,34+i,f);
            if(a==DRAW&&charge==i+1&&f>=22)v=step(22,25,f);
            b("star"+i).size(v*(.99+.12*sin(.26*t+i)+.21*draw));
            b("ray"+i).fade(v);
        }
    }
    void marksman(){
        double down=span(SCOPE,0,13,51,68),sight=span(SCOPE,6,22,42,58);
        double kick=a==SCOPE?pulse(f,40,1.52):0;
        double recoil=a==SCOPE?ring(f,39,.87,.23):0;
        double cycle=span(SCOPE,44,48,54,61),bolt=span(SCOPE,48,51,52,55);
        double wind=span(BUTT,0,4,5,9),smash=span(BUTT,5,9,13,30);
        double accent=span(SCOPE,23,27,34,40);
        double bob=.44*breathe-.29*speed*cos(stride*2);
        gait(25,1.19);
        b("hips").shift(0,bob-4*down-.93*smash,0).rotate(0,13*down+18*wind-23*smash,0);
        b("chest").rotate(1.7*breathe+6*down-4*recoil+6*smash,4*wave+12*down+12*wind-14*smash,-4*down);
        b("pouch").rotate(-4*wave-6*speed-9*down,0,4*alt+2*breathe);
        b("cape").rotate(6*speed-7*down+3*sin(.17*t),0,-5*alt);
        b("fir").rotate(3*wave+6*recoil-6*smash,0,4*sin(.157*t));
        for(int i=0;i<9;i++)b("quill"+i).rotate(3*cos(.14*t-i*.62)-3*down+6*recoil,0,1.7*sin(.12*t+i*.45));
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            b("thigh"+k).rotate(-39*down,0,s*(6*down+3.33*smash));
            b("shin"+k).rotate(68*down,0,0);
            b("ear"+k).rotate(-6*speed-12*down+4*recoil,0,s*(1.9*breathe+5*recoil));
            b("wing"+k).rotate(6*speed+3*wave-10*down-9*smash,0,s*(3.46*breathe-12*down+12*smash+7*recoil));
        }
        var rifle=b("rifle").shift(-.37*wave,5.52*sight+(.68*bob-2*down)*(1-sight)+.88*kick+3*wind+2*smash,
                    7.11*sight-2.67*kick-1.1*recoil+1.43*cycle+3.71*smash);
        rifle.rotate(aim*sight+(1-sight)*(5+2.7*alt)-7*kick+2*recoil+8*cycle,
            -12+69*sight+wave*4-37*wind-68*smash,3*wave-6*cycle-14*wind+13*smash);
        Rig.Bone head=b("head");
        orientation(head,pitch*(1-sight)+aim*sight-3*recoil+2*breathe,yaw*(1-sight)+4*sin(t*.097)*(1-sight),-7*down+2*breathe);
        V eye=new V(-3.21,.07,6.98).world(head);
        V behind=new V(0,3,-10).world(rifle);
        V adjust=behind.sub(eye).times(sight).localAxis(head.parent);
        head.shift(adjust.x,Math.clamp(adjust.y,-5.,5.),Math.clamp(adjust.z,-4.,5.6));
        b("eye").scale(1,1-.94*max(pulse(t%98,4,1.24)*(1-sight),kick),1);
        b("handl").shift(-2.16*cycle,2.38*cycle,2*cycle-2.31*bolt).rotate(8*cycle,0,28*cycle);
        b("handr").shift(0,0,-1.47*sight);
        b("bolt").shift(0,0,-2.36*bolt).rotate(0,0,-61*cycle);
        b("glint").fade(.29+accent+.11*breathe).size(.47+.73*accent+(a==SCOPE?.27*pulse(f,27,1.63):0)).rotate(0,0,14*accent);
        b("flash").fade(span(SCOPE,38.85,39.16,40,41.81)).rotate(0,0,t*11);
        reach("r",O.world(b("handr")),9.61,10.22,new V(-.41,-1,-.38));
        reach("l",O.world(b("handl")),9.61,10.22,new V(.94,-.83,-.35));
    }
}
