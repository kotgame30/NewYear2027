package fw.wander.client;

import static fw.wander.client.Performance.*;
import static fw.wander.Move.*;
import static java.lang.Math.*;

/** The archer, bow and constellation share one server action clock. */
final class StagMotion {
    // Slots on the authored rack, left to right with the north star omitted.
    // Alternating sides keeps the short constellation connected as it grows.
    private static final int[] ORDER={4,2,0,1,3};
    static int slot(int rank){return ORDER[Math.clamp(rank,0,4)];}
    static double light(Performance p,int slot){
        int rank=ORDER[slot];
        if(p.a==FAN)return 1-step(30,33+.55*rank,p.f);
        if(rank>=p.charge)return 0;
        if(p.a==DRAW&&rank==p.charge-1&&p.f>=22)return step(22,25,p.f);
        return 1;
    }
    static void pose(Performance p,int hurt,int death,float part){
        boolean fan=p.a==FAN,shoot=fan||p.a==DRAW;
        double t=p.t,f=p.f,hit=p.a.impact;
        double dead=death>0?death-1+part:0,dim=step(0,8,dead),fold=step(0,13,dead);
        double pain=hurt>0?sin(PI*sat((hurt-part)/10)):0;
        double up=shoot?bump(f,0,10,hit+4,p.a.length)*(1-dim):0;
        double pull=shoot?bump(f,4,hit-6,hit-.5,hit+1.15)*(1-dim):0;
        double let=shoot?bump(f,hit-.5,hit+1.15,hit+5,p.a.length-1)*(1-dim):0;
        double snap=shoot?ring(f,hit,1.96,.29)*(1-dim):0;
        double kick=shoot?ring(f,hit,.74,.19)*(fan?1.35:1)*(1-dim):0;
        double gather=p.span(BUTT,0,5,5,9)*(1-dim);
        double butt=p.span(BUTT,5,9,10,23)*(1-dim);
        double check=p.a==BUTT?ring(f,9,.63,.17)*(1-dim):0;
        double walk=p.speed*(1-dim),wave=sin(p.stride)*walk,rock=cos(p.stride)*walk;
        double breath=sin(t*.119)*(1-dim);
        double brace=up*(fan?1:.64);
        double bob=.39*breath+walk*(.29-.73*cos(2*p.stride));
        double sink=12.4*fold+2.6*pulse(dead,11,2.4);
        double lean=1.6*rock+6.6*gather+1.6*butt-3.1*check+2*pain-7.5*pulse(dead,7,3.8)*dim;
        // A short weight shift into the forelegs, followed by a recoil through the back.
        p.b("body").shift(.55*rock,bob-1.6*brace-1.52*gather-1.58*butt-sink,
            -2.52*gather+4.4*butt-1.13*kick-1.75*pain)
            .rotate(lean,2.65*wave,1.6*rock-1.85*brace+4*fold);
        double twist=19+43*up+5*wave-22*butt-11*gather-9*pain-13*fold;
        p.b("chest").shift(-2.16*up,.55*pull,1.23*up+2.3*butt)
            .rotate(1.6*breath-10*gather+37*butt-6*check-3.5*kick-6*pain+38*fold,
                twist,-1.7*rock+3*pull+6*pain-6*fold);
        orientation(p.b("head"),p.pitch*(1-up)+p.aim*.59*up+2*breath-8*gather+63*butt-9*check-4*kick-8*pain+58*fold,
            (p.yaw-2*wave+2.2*sin(t*.093))*(1-up)+5*up+7*fold,1.8*sin(t*.138)+4*pull+7*pain-13*fold);
        p.b("tail").rotate(12*walk+6*breath+12*butt-22*fold,0,10*sin(.17*t)+10*wave-9*gather);

        // shoot is the reference point used by Tactics.shoot (0.82 forward,
        // 2.26 high). At full draw the shaft sits on that ray even on slopes.
        double rest=1-up;
        double bowPitch=(13+3*breath+4*wave)*rest+p.aim*up-5.2*kick-9*pain-12*butt-10*fold;
        orientation(p.b("shoot"),bowPitch,-17*rest-24*gather-41*butt+7*pain-9*fold,
            23*rest+3.6*kick-8*brace*(1-pull)+22*gather+44*butt+48*fold);
        p.b("shoot").shift(-4.3*rest-.84*butt-2*fold,(bob-5.7)*rest+3.2*butt-16*fold, -3.11*rest-2.4*kick+8.8*butt+4.4*fold);
        p.b("bow").shift(-1.3*rest,0,-4.8*rest-1.85*let);
        double tension=11.79*pull+1.84*snap;
        Rig.Bone nock=p.b("nock").shift(0,0,-tension);
        // Keep the draw hand beside the jaw while the string snaps forward.
        p.b("handl").shift(3.43*let,1.33*let,-14.2*let+1.84*snap).rotate(0,18*let,8*pull-17*let);
        boolean loose=shoot&&f>=hit;
        p.b("arrow").fade((loose?step(p.a.length-7,p.a.length-1,f):1)*(1-dim)*(1-gather)*(1-butt));
        for(int i=0;i<4;i++){
            int lane=i<2?i-2:i-1;
            var arrow=p.b("fan"+i);
            arrow.fade(fan&&!loose?step(7+abs(lane)*4,12+abs(lane)*4,f)*(1-dim):0);
            if(fan&&!loose)orientation(arrow,bowPitch,9*lane*step(8,24,f),0);
        }
        for(int i=0;i<2;i++){
            String k=SIDE[i];int s=2*i-1;
            double twitch=pulse((t+4*i)%68,7,1.8);
            p.b("ear"+k).rotate(6*sin(.15*t+2*i)-15*up+13*gather+9*pain,0,-s*(4*breath+15*twitch+17*butt+28*fold));
            p.b("eye"+k).scale(1,1-.94*max(dim,pulse(t%91,4,1.23)),1);
            p.b("cloth"+k).rotate(-6*walk+2*sin(.14*t+i)-5*gather+12*butt+7*fold,0,3*wave);
            p.b("quiver"+k).rotate(3*wave-5*gather+5*check+2.8*kick,0,-2.4*rock+4*fold);
            p.reach(k,O.world(p.b("hand"+k)),11.5,10.5,i==0?new V(-.73,-1,.19):new V(1,-.54+pull*.65,-.69));
            double bend=-s*(14*pull+3.2*snap);
            var limb=p.b("limb"+k).rotate(bend,0,0);
            V tip=new V(0,s*17.53,-9.41).world(limb);
            V strand=tip.sub(O.world(nock));
            var string=p.b("string"+k).shift(1.37,1.34,-10.21-tension).scale(1,strand.len(),1);
            p.alignY(string,strand);
            orientation(p.b("scarf"+i),s*8-6*walk,-s*9,3*breath);
            for(int j=0;j<3;j++){
                double w=.148*t-j*.93-i*.62;
                double lag=shoot?ring(f,hit+j*1.41,.63,.18):0;
                p.b("ribbon"+i+j).rotate(s*11*sin(w)+5.7*walk+12*lag+(j==0?-11-8*up:2)+7*check,
                    8*sin(w*.87)+2*wave+9*pain,5*cos(w));
            }
            for(int j=0;j<2;j++)leg(p,k+j,s,j==0,walk,brace,gather,butt,fold);
        }
        p.b("sky").shift(0,.61*sin(.14*t),0).fade(1-step(5,16,dead));
        p.b("north").size(1+.12*breath+.31*pull+.26*let);
        for(int i=0;i<5;i++){
            double v=light(p,i);
            double flare=p.a==DRAW&&p.charge==ORDER[i]+1?pulse(f,25,1.65):0;
            p.b("star"+i).size(v*(1.09+.13*sin(.26*t+i)+.27*pull+.67*flare));
            p.b("ray"+i).fade(v);
        }
        p.b("root").fade(1-step(12,20,dead));
    }

    private static void leg(Performance p,String k,int side,boolean fore,double walk,double brace,double load,double bash,double fold){
        // Diagonal pairs alternate. The fore joint folds back, the hind joint
        // folds forward. The goal stays in model space as the torso pivots.
        double phase=p.stride+(side>0?PI:0)+(fore?0:PI-.19);
        double air=max(0,cos(phase)),lift=air*air*walk;
        double advance=sin(phase)*walk;
        double paw=fore&&side<0?load:0;
        V target=new V(side*(5.68+1.54*brace+1.21*load+1.1*fold),
            3.94+5.76*lift+5.1*paw,
            (fore?13.43:-13.06)+7.26*advance+(fore?2.74:-1.6)*brace+3.9*paw+(fore?4.7:0)*bash+(fore?5.3:-5.6)*fold);
        var base=p.b("leg"+k);var shin=p.b("shin"+k);var hoof=p.b("hoof"+k);
        if(fore){
            V delta=target.sub(O.world(base));
            double limit=12.1+hypot(hoof.ty,hoof.tz)-.08;
            if(delta.len()>limit){
                V off=delta.unit().times(delta.len()-limit).localAxis(base.parent);
                base.shift(off.x(),off.y(),off.z());
            }
        }
        limb(base,shin,hoof,target,new V(side*(.15+.52*fold),0,fore?-1:1),!fore);
        orientation(hoof,lift*(23-25*advance)+22*paw,side*(5+5*brace+8*fold),side*lift*3);
    }
}