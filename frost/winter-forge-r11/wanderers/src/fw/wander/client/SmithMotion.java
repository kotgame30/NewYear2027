package fw.wander.client;

import static fw.wander.client.Performance.*;
import static fw.wander.Move.*;
import static java.lang.Math.*;

/** The hammer drives both gloves, the ribbon and contact. Units are 1/24 block. */
final class SmithMotion {
    record Mallet(V grip,double yaw,double roll){
        V axis(V p){return p.z(roll).y(yaw);}
        V point(V p){return grip.plus(axis(p));}
        void apply(Rig.Bone b){
            b.shift(grip.x()-b.tx,grip.y()-b.ty,grip.z()-b.tz);
            frame(b,axis(X),axis(Y),axis(Z));
        }
    }
    static Mallet swing(boolean forge,double t){
        // Negative time counts down to the actual damage tick. The two
        // smaller arcs are the bounce off the ground and the haul back.
        double load=step(-16,-6,t),down=pow(sat(1+t/5.4),1.65);
        double recover=step(6,forge?23:20,t);
        double high=load*(1-down);
        double fly=pulse(t,-2.36,1.53)*bump(t,-6,-3,-1,0);
        double hit=down*(1-recover);
        double kick=abs(ring(t,0,.927,.42))*hit;
        double twist=step(-6,-1.2,t)*(1-recover);
        double roll=-(forge?62:32)*high+12*hit-9*kick;
        double yaw=(forge?6:-21)*high*(1-twist)+73*twist;
        double x=-(forge?3.5:5.2)*high+7.86*hit;
        double y=16+(forge?20:13)*high-1.98*hit+4.4*kick+2.7*fly;
        double z=15.3+1.6*high-7.33*hit+2.6*fly;
        return new Mallet(new V(x,y,z),yaw,roll);
    }
    static void pose(Performance p,int hurt,int death,float part){
        boolean forge=p.a==FORGE,attack=forge||p.a==CRUSH;
        double t=p.t,f=p.f,d=attack?f-p.a.impact:-30;
        double end=death>0?death-1+part:0,fall=step(0,12,end),cold=step(4,17,end);
        double up=bump(d,-16,-6,-5,0),brace=bump(d,-5,0,4,19);
        double jolt=ring(d,0,1.15,.31);
        double ready=bump(d,-17,-14,-13,-7);
        double set=p.span(INLAY,0,9,16,30),click=p.a==INLAY?ring(f,12,1.4,.31):0;
        double snap=p.span(INLAY,6,11.9,12,17);
        double pain=hurt>0?sin(PI*sat((hurt-part)/10)):0;
        double walk=p.speed*(1-fall),step=sin(p.stride)*walk,rock=cos(p.stride)*walk;
        double breath=sin(t*.132)*(1-fall);
        double weight=.32*breath-.58*walk*cos(2*p.stride)-1.5*ready+.64*up-2.65*brace-.59*set-4.65*fall;
        p.b("hips").shift(-.81*rock-.74*up+.9*brace,weight,1.35*brace-.8*up)
            .rotate(0,-5*step-6*up+8*brace,1.9*rock);
        p.b("chest").rotate(1.6*breath-6*up+7*ready+17*brace+4*jolt+6*set-6*pain+23*fall,
            9*step-(forge?11:22)*up+15*brace-8*set+7*pain,4*rock-5*up+4*brace+6*fall);
        p.b("head").rotate(p.pitch+5*up-9*brace+16*set-7*pain+18*fall+4*jolt,
            p.yaw+12*up-19*brace-19*set-4*step,2*sin(.09*t)-5*click-9*fall);
        p.b("kiln").rotate(3*rock+6*jolt+3*pain,1.8*breath,4*step-5*jolt);
        p.b("fire").scale(1,1+.12*sin(t*.71)+.06*cos(t*1.7)+.32*up,1).fade(1-cold);
        int gem=p.charge%3;
        int color=gem==1?0xc478ff:gem==2?0x43ffac:0xff5418;
        for(int i=0;i<3;i++){
            double q=(t/27+i/3.)%1;
            p.b("puff"+i).shift(1.43*sin(t*.07+i)*q,q*(11+5*up),-3.74*q-walk*q*5).size(.39+1.36*q)
                .rotate(0,63*q,6*sin(t*.1+i)).fade((1-q)*step(0,.2,q)*(1-cold));
            p.b("socket"+i).fade((i==gem?.72+.16*breath+.45*set:0)*(1-cold));
        }
        Mallet path=swing(forge,d);
        double loose=(1-bump(d,-17,-16,8,forge?23:20))*(1-set);
        V grip=path.grip.plus(new V(-1.65*set,loose*(.45*breath+.71*walk)-1.62*ready+6.6*set-1.43*snap+1.6*click,
            .6*step*loose+2.4*set));
        double slump=step(0,9,end);
        new Mallet(grip.times(1-slump).plus(new V(-1,8.12,16).times(slump)),
            (path.yaw+11*set+3*step*loose)*(1-slump),
            (path.roll+2*rock*loose+3*ready-6*set+5*click)*(1-slump)).apply(p.b("hammer"));
        p.b("heart").tint(color).size(1-.55*snap+.035*breath+.09*up-.5*cold).rotate(0,0,set*45);
        p.b("shine").fade((.39+.74*up+.58*brace+.52*set+.14*sin(t*.26))*(1-cold)).rotate(0,0,set*72+55*up);
        for(int i=0;i<2;i++){
            int side=2*i-1;
            String k=SIDE[i];
            double lift=max(0,-side*rock),plant=bump(d,-15,-7,7,19)*(1-fall);
            double toe=side<0?pulse(d,-11,2.4)+pulse(d,13,2.5):0;
            V foot=new V(side*(6.55+.87*plant),2.82+3.06*lift+1.33*toe,-side*(4.87*step+3.6*plant));
            limb(p.b("thigh"+k),p.b("shin"+k),p.b("foot"+k),foot,new V(.37*side,0,1),true);
            // The broad greaves ride over the boot rather than rotating
            // through the snow when the knee closes. Keep the ankle fixed.
            var shin=p.b("shin"+k);
            V ankle=O.world(p.b("foot"+k));
            V upAxis=Y.world(shin).sub(O.world(shin));
            double tilt=toDegrees(acos(Math.clamp(upAxis.y(),-1.,1.)));
            if(tilt>19){
                V flat=new V(upAxis.x(),0,upAxis.z()).unit();
                V guard=Y.times(cos(toRadians(19))).plus(flat.times(sin(toRadians(19))));
                V across=guard.cross(Z).unit();
                frame(shin,across,guard,across.cross(guard));
                V fix=ankle.sub(O.world(p.b("foot"+k))).localAxis(shin.parent);
                shin.shift(fix.x(),fix.y(),fix.z());
            }
            orientation(p.b("foot"+k),10*lift,side*(9+8*plant),-side*lift*3);
            p.b("skirt"+k).shift(0,.92*brace+2.32*fall,0).rotate(-9*brace-5*walk+9*side*step-10*fall,0,-side*(brace*6+5*fall));
            p.b("ear"+k).rotate(4*step-9*jolt+6*click,0,side*(2*breath-15*jolt-11*pain+18*fall));
            p.b("eye"+k).scale(1,1-.94*max(cold,pulse(t%77,5,1.28)),1);
            p.b("goggle"+k).shift(0,.77*abs(jolt)+.49*abs(click),0);
            p.b("hand"+k).shift(-side*(5.2*brace+3*up+2.35*pulse(d,-2.8,1.67)+2.8*set+1.6*fall),0,0);
            p.reach(k,O.world(p.b("hand"+k)),10,10,new V(side,-.45,-.58));
        }
        p.b("root").fade(1-step(12,20,end));
    }
}