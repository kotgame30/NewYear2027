package fw.wander.client;

import fw.wander.Move;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static java.lang.Math.*;

/** The intact mirror answers her hand, then the reflected figure takes over.
 * Timings are relative to the attack clock, except for the silent copy. */
final class WidowMotion {
    private final Performance p;
    private final double t,f,sway,pace,breath,cast,split,turn,recall,fracture,shock;
    private final double draw,thrust,cut,flinch,lift,dissolve,dying,alive,delay;
    private final V hip;
    private final double lean,bank,yaw,twist;
    private Rig.Bone b(String name){return p.b(name);}
    private static V mix(V a,V b,double u){return a.plus(b.sub(a).times(u));}
    static void pose(Performance p,int hurt,int death,float part){
        new WidowMotion(p,p.f,death==0?0:death-1+part,
                        hurt==0?0:bump(10-hurt+part,0,1.6,2,9)).apply();
    }
    private WidowMotion(Performance p,double frame,double age,double hit){
        this.p=p;f=frame;t=p.t+f-p.f;
        dying=age;
        lift=bump(age,0,7,9,19);
        dissolve=step(6,18,age);
        alive=1-step(0,6,age);
        double fade=p.a==FADE?alive:0;
        double broken=p.aura>0?fade:0;
        fracture=broken*bump(f,24,27,38,45);
        shock=broken*ring(f,24,1.22,.21)*step(44,40,f);
        cast=p.echo?1:fade*bump(f,0,6,8,15);
        recall=fade*bump(f,16,22,23,28);
        split=fade*bump(f,4,8,8.5,13)+fade*bump(f,20,24,24.5,28);
        turn=fade*bump(f,7,14,17,25);
        double strike=p.a==STAB?alive:fade-broken;
        double d=f-(p.a==STAB?STAB.impact:33);
        draw=strike*bump(d,-9,-4.7,-3.6,.15);
        thrust=strike*bump(d,-3.6,0,.15,3.8);
        cut=strike*bump(d,-.1,3.5,4.7,13);
        delay=strike*ring(d,0,.97,.29)*step(12,9,d);
        double active=max(max(cast+recall,turn),max(fracture,max(draw,thrust+cut)));
        flinch=hit*alive*(1-.83*active);
        pace=p.speed*alive*(1-active);
        breath=sin(t*.119)*(1-active)*alive;
        sway=sin(t*.073)*alive;
        hip=new V(.88*sway+1.75*draw-1.6*cut+1.41*shock,
                29.42+1.34*sin(t*.126)+3.6*(cast+recall)+1.55*draw-1.45*thrust
                -1.6*fracture+.74*shock+5*lift-6*dissolve,
                .52*breath+3.46*thrust+1.84*cut-1.46*draw-1.2*flinch);
        twist=6*sway-14*thrust-21*cut+13*draw+18*cast-12*recall+17*turn+65*dissolve;
        lean=4+3*breath+10*pace-10*draw+25*thrust+14*cut+6*cast-9*recall
                +30*fracture-13*shock-9*flinch-23*lift+39*dissolve;
        yaw=twist+18*draw-13*thrust-20*cut+14*cast-16*recall+8*turn-16*fracture+17*flinch;
        bank=-3*sway+6*cast-7*recall-8*draw+5*thrust+12*cut-11*fracture+8*shock-6*flinch+13*dissolve;
    }

    private void apply(){
        b("root").tint(p.echo?0x9feafa:0xffffff).fade((p.echo?.62:1-.77*split)*(1-dissolve));
        b("hips").shift(hip.x(),hip.y()-28.73,hip.z()).rotate(0,twist,0);
        orientation(b("chest"),lean,yaw,bank);
        double glance=bump(t%148,12,22,42,55)*(1-pace)*(p.a==IDLE&&!p.echo?alive:0);
        orientation(b("head"),p.pitch*alive+3*breath-6*pace-5*draw+9*cut+39*fracture
                    -16*shock-10*flinch-26*lift+42*dissolve,
                    p.yaw*alive+26*glance-17*cast+19*recall-19*turn-12*thrust+8*draw+18*fracture-28*lift,
                    -5+4*sway-14*glance-9*cast+15*recall+8*thrust-21*fracture+10*shock+12*flinch);
        b("crack").show(!p.echo).fade(.69+.19*breath+.55*fracture+.4*lift);
        arms(glance);
        cloth();
        shards();
    }

    private record Grip(V center,double pitch,double yaw){
        Grip(double x,double y,double z,double pitch,double yaw){this(new V(x,y,z),pitch,yaw);}
        Grip to(Grip dest,double u){
            return new Grip(mix(center,dest.center,u),pitch+(dest.pitch-pitch)*u,yaw+(dest.yaw-yaw)*u);
        }
        V point(double depth){return center.plus(new V(0,.04-depth,.47).x(-pitch).y(yaw));}
    }
    private Grip blade(){
        Grip g=new Grip(13.9+1.24*sway,hip.y()+1.95+1.32*breath,6.6-5*pace,15+8*sway-44*pace,29);
        g=g.to(new Grip(15,41,3,68,65),cast).to(new Grip(7,39,13,65,-62),recall);
        g=g.to(new Grip(14.5,47,1,92,68),draw)
           .to(new Grip(5.35,31,24.1,63,-28),thrust)
           .to(new Grip(-7,26.6,15,34,-66),cut);
        g=g.to(new Grip(11,24.5,8,8,31),fracture)
           .to(new Grip(18,39,3,25,76),lift).to(new Grip(13,20,4,17,63),dissolve);
        // Keep the entire stroke in reach even during a simultaneous hit.
        V shoulder=hip.plus(new V(4.82,10.64,.1).rot(lean,yaw,bank));
        V delta=g.center.sub(shoulder);
        if(delta.len()>15.75)g=new Grip(shoulder.plus(delta.unit().times(15.75)),g.pitch,g.yaw);
        return g;
    }
    static V[] path(Performance p,double frame){
        var grip=new WidowMotion(p,frame,0,0).blade();
        return new V[]{grip.point(12.72),grip.point(4)};
    }
    private void arms(double glance){
        Grip g=blade();
        limb(b("arml"),b("forel"),b("handl"),g.center,new V(1,-.28,-.85),false);
        orientation(b("handl"),-g.pitch,g.yaw,0);
        b("dagger").rotate(0,0,14);
        b("daggerfx").show(false);
        double reach=cast+recall;
        V hand=new V(-14.6+1.2*sway,hip.y()+5+2.6*breath,9.3-7*pace);
        hand=mix(hand,new V(-4.3,44.1,10.8),glance);
        hand=mix(hand,new V(-5,45,13.8),cast);
        hand=mix(hand,new V(-14,50,5),recall);
        hand=mix(hand,new V(-8,37,15),draw);
        hand=mix(hand,new V(-18,37,-3),thrust+cut);
        hand=mix(hand,new V(-4.5,40,17),fracture);
        hand=mix(hand,new V(-18,41,1),lift);
        hand=mix(hand,new V(-12,23,6),dissolve);
        limb(b("armr"),b("forer"),b("handr"),hand,new V(-1,-.7,-.65),false);
        orientation(b("handr"),-8-12*glance+13*reach,-22*cast+18*recall,-12-49*reach-21*glance+13*cut-54*fracture);
        for(int i=0;i<4;i++){
            double curl=sin(t*.19-i*.58);
            b("finger"+i).rotate(8*curl+(12+i*11)*split+21*fracture,8*curl+29*fracture,
                    (i-1.5)*(5+11*reach)+5*delay);
        }
    }

    private void cloth(){
        double pull=cast+recall;
        for(int i=0;i<2;i++){
            String k=SIDE[i];int s=2*i-1;
            orientation(b("sleeve"+k),8+4*breath+20*pace+25*thrust+15*delay+10*lift,
                        11*s,7*s+4*sway+13*cut+9*shock);
            for(int j=0;j<3;j++)orientation(b("tear"+k+j),6*pace+8*delay-5*shock,0,
                        5*sin(t*.18+j*.46)+12*cut+10*shock);
        }
        for(int j=0;j<3;j++)b("beads"+j).rotate(-10*pace-13*thrust+11*shock,0,5*sin(t*.175+j)+10*cut);
        for(int j=0;j<5;j++){
            double wave=sin(t*.16-j*.65);
            b("veil"+j).rotate(6*wave+15*pace+16*pull-17*thrust-22*fracture+12*lift,
                         6*sway-12*cut+4*(j-2)*split,5*wave+7*delay);
            b("float"+j).rotate(-9+11*sin(t*.16-j*.65-1.1)+8*pace+19*delay,7*sway+7*cut,4*wave+8*shock);
        }
        b("dress").rotate(3*breath+12*pace+16*thrust-9*draw+6*lift,6*sway-12*cut,3*sway+3*delay);
        for(int i=0;i<15;i++){
            double rip=sin(t*.16+i*.84);
            b("fold"+i).rotate(3*rip-12*pull-9*thrust-18*lift,0,3*sway+4*delay);
            if(i<10)b("flounce"+i).rotate(5*rip-16*pull-12*thrust-22*lift,0,3*rip+5*shock);
            if(i<11)b("drop"+i).shift(0,1.2*rip+2*split,0).fade((.78+.22*rip)*(1-dissolve));
        }
    }
    private void shards(){
        double spread=cast+recall;
        b("mirrors").shift(1.6*sway,1.6*breath,1.8*sway);
        for(int i=0;i<4;i++){
            var bit=b("glass"+i);
            double a=PI*.5*i+t*.051;
            V anchor=new V(bit.tx,bit.ty,bit.tz);
            V q=anchor.plus(new V(1.51*cos(a),1.31*sin(a),1.7*sin(a+.5)));
            // Expand the four existing pieces around the caster, then draw
            // them into the palm. Counter-rotate around the hips.
            double angle=PI*.5*i+(p.echo?t:f)*.23;
            V orbit=new V(21*sin(angle),14+11*cos(angle+.7),15*cos(angle));
            V target=orbit.y(-twist).sub(new V(13.72+1.6*sway,16.12+1.6*breath,2.31+1.8*sway));
            q=mix(q,target,spread);
            q=q.plus(new V((i-1.5)*3*fracture,-(11+i*2)*fracture,4*shock));
            q=q.plus(new V((i-2)*12*lift,9*lift-i*4*lift,10*cos(a)*lift));
            V off=q.sub(anchor);
            bit.shift(off.x(),off.y(),off.z()).rotate(8*sin(a)+31*fracture,14*cos(a)+180*turn+96*lift,9*sin(a)+26*shock)
               .size(1-.48*fracture-.29*split);
        }
    }
}
