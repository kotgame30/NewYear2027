package fw.wander.client;

import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static java.lang.Math.*;

/** The entity supplies all travel and gravity. The rig only articulates the
 * stride, spring and recovery relative to the moving collision box. */
final class LynxMotion {
    private final Performance p;
    private final double t,f,speed,cycle,beat,breathe,load,leap,reach,land,release;
    private final double casting,prowl,stun,hurt,fall,down,alive,tilt,turn;
    private Rig.Bone b(String name){return p.b(name);}
    static void pose(Performance p,int hurt,int death,float part){
        new LynxMotion(p,hurt,death,part).apply();
    }
    private LynxMotion(Performance p,int injury,int death,float part){
        this.p=p;t=p.t;f=p.f;
        double age=death==0?0:death-1+part;
        down=step(1,12,age);fall=step(5,17,age);alive=1-step(0,7,age);
        hurt=injury==0?0:bump(10-injury+part,0,1.9,2,9)*alive;
        boolean script=p.a==SCRIPT;
        double launch=script?SCRIPT.impact+9:LEAP.impact;
        double dt=f-launch;
        double contact=p.charge>1?f-p.charge:-100;
        boolean jumping=(script||p.a==LEAP)&&p.charge>0;
        casting=p.span(SCRIPT,0,6,23,29)*alive;
        release=script?ring(f,24,1.16,.33)*step(35,31,f)*alive:0;
        load=(p.span(SCRIPT,25,31,32,34.8)+p.span(LEAP,0,6,7,9.8))*alive;
        leap=jumping?step(0,2.7,dt)*step(2.4,-.2,contact)*alive:0;
        reach=step(.2,4.6,dt)*leap;
        land=jumping?bump(contact,-.2,1.94,2.8,8.4)*alive:0;
        stun=p.span(SCRIPT,40,44,46,52)*alive;
        double active=p.span(SCRIPT,0,4,46,52)+p.span(LEAP,0,4,21,30);
        speed=smooth(p.speed*1.2)*(1-active)*alive;
        cycle=p.stride*1.12;
        beat=sin(cycle)*speed;
        breathe=(sin(t*.119)+.24*sin(t*.238))*alive;
        prowl=bump(t%167,30,42,60,78)*(1-active)*(1-speed)*alive;
        tilt=3.1*prowl+3*casting+7*load-14*leap+22*reach+7.5*land-4*release
             +1.8*beat-4*hurt+5*stun+7*down;
        turn=3.4*beat+3*prowl-5*load+3.1*release+5*hurt-7*fall;
    }
    private void apply(){
        double lower=1.21+2.42*speed+.84*speed*cos(2*cycle)+1.4*prowl+2.36*casting
               +5.5*load+4.46*land+1.6*stun+1.4*hurt+9.0*down-.38*breathe;
        b("body").shift(.79*beat-1.11*load-2.14*hurt+1.28*down,-lower,
                 -2.96*load-1.48*release+1.55*land-1.2*down)
                 .rotate(tilt,turn,2.12*beat+2.44*load-6*hurt+5.8*fall);
        for(int i=0;i<2;i++)for(int j=0;j<2;j++)paw(i,j);
        face();
        double flick=sin(.156*t)+.4*sin(.312*t);
        b("tail").rotate(5*flick+12*speed+15*load-16*leap+9*land-31*down,
                15*sin(t*.103)-8*beat+13*prowl+28*fall,0);
        for(int i=0;i<3;i++)b("tail"+i).rotate(7*sin(.156*t-.62*i)+5*release-12*leap-7*down,
                10*sin(t*.129-.59*i)-3.4*beat+7*load,0);
        sword();
    }
    private void face(){
        double scan=(bump(t%167,9,16,24,34)-bump(t%167,74,81,91,104))*(p.a==IDLE?alive*(1-speed):0);
        double call=0;
        if(p.a==SCRIPT)for(int j=0;j<3;j++)call+=pulse(f,5+7*j,1.22)*alive;
        b("neck").rotate(1.63*breathe+4*prowl+2*load-7*release-5*land+4*fall,
                p.yaw*.28+7*scan,1.81*beat);
        orientation(b("head"),-5+p.pitch*.85*alive+1.76*breathe+6*prowl-4*call-4*casting
                 +3.7*load-6*leap+11*reach+6*land+10*stun-7*hurt+14*down,
                 p.yaw*.89*alive+18*scan-2*beat+11*hurt-25*fall,
                 6*scan+1.7*beat+3*call+4*release-8*hurt+23*fall);
        b("jaw").rotate(2+breathe+11*casting+9*call+7*load+26*leap+14*hurt+5*down,0,0);
        for(int i=0;i<2;i++){
            int s=2*i-1;
            String k=SIDE[i];
            b("ear"+k).rotate(4*sin(.15*t+i)-14*load-29*leap-12*casting-21*hurt
                -21*pulse((t+8*i)%77,14,1.7)-18*down,12*scan,-s*(4*call+22*load+16*fall));
            b("eye"+k).scale(1,(1-.95*pulse(t%91,7,1.19))*(1-.96*down),1);
            b("cheek"+k).rotate(-8*speed-15*leap+5*release+3*breathe,0,s*(3+3*breathe+7*call));
            for(int j=0;j<3;j++){
                double pulse=p.a==SCRIPT?pulse(f,5+7*(2-j),1.2)*alive:0;
                b("plate"+k+j).rotate(-3*speed+3*sin(.17*t+.71*j)+9*leap+6*release,0,3*beat)
                             .shift(s*.85*pulse,1.61*pulse+.65*abs(beat),0);
            }
        }
    }

    private void paw(int i,int j){
        int side=2*i-1;
        boolean front=j==0;
        String key=SIDE[i]+j;
        var leg=b("leg"+key);var shin=b("shin"+key);var paw=b("paw"+key);
        // Diagonal pairs carry the body. Stance travels backwards at the
        // entity's ground speed. The hind paws trail the opposite front pair.
        double phase=(cycle/PI+(i==j?0:1)+j*.12)%2;
        double swing=max(0,phase-1);
        double pass=(phase<1?1-2*phase:2*smooth(swing)-1)*speed;
        double lift=pow(sin(PI*swing),2)*speed;
        double x=side*((front?7.04:6.62)+1.5*load+1.62*land+1.7*lift+2.92*down);
        double z=(front?11.8:-12.85)+10.52*pass+(front?1:-1)*side*1.29;
        double y=2.71+.48*load+.34*land+.16*speed+lift*(front?5.8:5.25);
        if(front){
            z+=1.36*prowl+10*down;
            z+=leap*(9+side*2)+reach*(8.4-side*2.9);
            y+=leap*12.7-reach*9.2;
        }else{
            z-=leap*15.3-reach*9.7+5*down;
            y+=leap*9.8-reach*1.7;
        }
        // Front elbows point back; hind stifles point forwards. Keep the
        // authored lateral markings facing out even on deeply flexed limbs.
        V target=new V(x,y,z),start=O.world(leg);
        double maxReach=abs(shin.ty)+abs(paw.ty)-.1;
        if(leap>.02&&target.sub(start).len()>maxReach){
            target=start.plus(target.sub(start).unit().times(maxReach));
        }
        V pole=new V(side*(.21+.23*load+.5*down),0,front?-1:1);
        if(front){
            V delta=target.sub(start);
            if(delta.len()>maxReach){
                V off=delta.unit().times(delta.len()-maxReach).localAxis(leg.parent);
                leg.shift(off.x(),off.y(),off.z());
            }
        }
        limb(leg,shin,paw,target,pole,!front);
        // Lift the leg fur clear of the snow without moving the planted paw.
        if(down>0){
            V offset=Y.times((front?.78:.27)*down),u=offset.localAxis(leg),v=offset.localAxis(shin);
            shin.shift(u.x(),u.y(),u.z());
            paw.shift(-v.x(),-v.y(),-v.z());
        }
        double pitch=lift*(27-38*swing)+(front?-43*leap+32*reach:46*leap-20*reach);
        orientation(paw,pitch,side*(7+5*land+8*down),-side*(3*lift+6*leap));
    }
    private void sword(){
        double fly=p.a==SCRIPT?1-bump(f,23.96,24,44,52):1;
        double aim=p.aim*casting*step(2,19,f);
        double pulse=0;
        for(int i=0;i<3;i++){
            double at=5+7*i;
            double power=p.a==SCRIPT?step(at-1,at+.2,f):.21+.1*sin(t*.17+i);
            double flash=p.a==SCRIPT?pulse(f,at,1.32):0;
            pulse+=flash;
            b("ring"+i).rotate(0,0,6*sin(.16*t+i)+power*90+16*release+18*flash)
                       .size(1+.26*flash);
            b("rune"+i).fade(power*alive);
        }
        double lock=p.span(SCRIPT,18,23.5,24,26);
        double alpha=fly*(1-step(.22,.96,down));
        b("sword").show(alpha>.005).shift(0,.66*breathe+3.15*casting*(1-lock)+.4*lock
                       +3.83*leap+1.7*pulse-4*land+7*down,
                       -5.3*casting*(1-lock)-2*load)
                  .rotate(1.4*breathe*(1-casting)+aim,2*beat,3*sin(.14*t)*(1-casting)+11*pulse+80*down)
                  .scale(alpha,alpha,.18+.82*alpha).fade(alpha);
    }
}
