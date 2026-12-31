package fw.wander.client;

import fw.wander.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static fw.wander.client.Signs.*;

/** A short-range tell, anchored to the drawn rig. All decoration is local. */
final class StagSigns {
    static final int MINT=0x5fffd7,BLUE=0x5391ff,GOLD=0xffd77d,WHITE=0xf5ffff;
    private final Walker m;
    private final Signs s;
    private final Rig rig;
    private final Vec3 front,side;
    private final double f,time;

    StagSigns(Walker m,Signs s,Rig rig,float part){
        this.m=m;this.s=s;this.rig=rig;
        front=polar(toRadians(-Mth.rotLerp(part,m.yBodyRotO,m.yBodyRot)));
        side=across(front);f=m.phase()+part;time=m.tickCount+part;
    }
    private Vec3 place(String key,double z){
        V p=new V(0,0,z).world(rig.b(key));
        return side.scale(p.x()/24).add(0,p.y()/24,0).add(front.scale(p.z()/24));
    }
    private void star(Vec3 pos,double r,int c,double a){
        if(a<.015||r<.001)return;
        s.kite(pos,UP.scale(r*1.14),side.scale(.29*r),c,a);
        s.kite(pos,side.scale(r),UP.scale(.21*r),WHITE,a);
        s.kite(pos,front.scale(r),UP.scale(.23*r),c,a);
        s.kite(pos,UP.scale(.45*r),side.scale(.16*r),WHITE,a);
    }
    private void strand(Vec3 a,Vec3 b,int c,double k,int i){
        if(k<=0||k>=1)return;
        Vec3 prev=null;
        for(int j=0;j<=8;j++){
            double u=max(0,k-j*.046);
            Vec3 v=a.lerp(b,u).add(side.scale((i-2)*.189*sin(PI*u))).add(front.scale(.48*sin(PI*u)))
                .add(0,.35*sin(u*PI),0);
            double alpha=(1-j/9.)*sin(k*PI);
            if(prev==null)star(v,.112,c,alpha);
            else{
                s.strip(prev,v,side.scale(.012),c,alpha);
                s.strip(prev,v,UP.scale(.012),WHITE,alpha*.65);
            }
            if(u==0)break;
            prev=v;
        }
    }
    private void crown(double fade){
        star(place("north",.39),.225+.038*sin(.25*time),GOLD,fade);
        for(int i=0;i<5;i++){
            String name="star"+i;
            double size=rig.b(name).sx;
            if(size>.03)star(place(name,.33),.13*size,i==0?GOLD:MINT,fade);
        }
    }
    private void archery(boolean fan){
        double hit=m.motion().impact,t=f-hit;
        Vec3 nock=place("nock",0);
        if(fan&&t<0){
            for(int i=0;i<5;i++){
                String key=i==2?"arrow":"fan"+(i<2?i:i-1);
                strand(place("star"+i,0),place(key,28.5),i==2?GOLD:MINT,step(3+i*1.76,21+i*1.85,f),i);
            }
        }
        // The first meters of each actual trajectory. Clip against the world
        // so lining up from behind a tree does not reveal the player.
        double mark=step(fan?-14:-9,-6,t)*(1-step(0,3,t));
        if(mark>0){
            Vec3 muzzle=Trails.forward(m).scale(.82).add(0,m.kind.eyes-.47,0);
            Vec3 dir=m.focus().subtract(s.origin.add(muzzle)).normalize();
            for(int lane=fan?-2:0;lane<=(fan?2:0);lane++){
                Vec3 ray=dir.yRot((float)toRadians(lane*9));
                Vec3 q=s.origin.add(muzzle),end=q.add(ray.scale(fan?5.36:4.22));
                var clip=m.level().clip(new ClipContext(q,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m));
                double length=q.distanceTo(clip.getLocation());
                Vec3 width=across(ray).normalize().scale(.029);
                int c=fan&&lane==0?GOLD:MINT;
                if(length>1.3){
                    Vec3 a=muzzle.add(ray.scale(1.22)),b=muzzle.add(ray.scale(length));
                    s.sheet(a.add(width.scale(1.7)),a.subtract(width.scale(1.7)),b.subtract(width),b.add(width),BLUE,.54*mark,0);
                    s.sheet(a.add(width),a.subtract(width),b.subtract(width),b.add(width),c,.87*mark,.03);
                    s.sheet(a.add(UP.scale(.02)),a.subtract(UP.scale(.02)),b.subtract(UP.scale(.02)),b.add(UP.scale(.02)),c,.72*mark,0);
                    double u=step(-6,0,t);
                    star(a.lerp(b,u*.8),.104,c,mark);
                }
            }
        }
        if(t<0){
            star(nock,.14*step(4,hit-5,f),GOLD,.97);
            for(String k:SIDE){
                Vec3 tip=place("string"+k,0);
                V top=new V(0,1,0).world(rig.b("string"+k));
                Vec3 end=side.scale(top.x()/24).add(0,top.y()/24,0).add(front.scale(top.z()/24));
                star(tip.lerp(end,1-step(-10,0,t)),.109,MINT,step(-12,-7,t));
            }
        }else if(t<10){
            Vec3 bow=place("bow",0);
            if(!fan&&m.charge()>0){
                int slot=StagMotion.slot(m.charge()-1);
                strand(bow,place("star"+slot,0),GOLD,step(0,4,t),slot);
            }
            int count=fan?22:11;
            for(int i=0;i<count;i++){
                double k=sat(t/(6+i%5)),theta=2*PI*i/count;
                double r=(fan?1.32:.81)*sqrt(k);
                Vec3 v=bow.add(side.scale(r*cos(theta))).add(0,r*sin(theta)-.22*k*k,0)
                    .add(front.scale(k*(.31+.24*(i%4))));
                star(v,.088*(1-.45*k),i%4==0?GOLD:MINT,1-k);
            }
        }
    }
    private void horns(){
        double t=f-BUTT.impact;
        if(t>9)return;
        Vec3 dir=Trails.forward(m);
        double arc=acos(-.08),a=step(-9,-5,t)*(1-step(0,5,t));
        s.belt(m,Vec3.ZERO,dir.yRot((float)-arc),2*arc,3.3,36,GOLD,a,.14,.037);
        if(t< -4)return;
        for(int j=0;j<2;j++){
            Vec3 horn=place("star"+(j*4),0);
            Vec3 prev=null;
            for(int i=0;i<11;i++){
                double k=sat((t+3-i*.25)/8);
                Vec3 v=horn.add(side.scale((j==0?-1:1)*.84*k)).add(0,-k*k*.98,0).add(front.scale(1.41*k));
                double a1=sin(k*PI)*(1-i/11.);
                if(prev!=null){
                    s.strip(prev,v,UP.scale(.064),i<3?GOLD:MINT,a1);
                    s.strip(prev,v,side.scale(.044),WHITE,a1);
                }
                if(i==0)star(v,.21,GOLD,a1);
                prev=v;
            }
        }
        if(t>=0)s.belt(m,dir.scale(1.42),dir.yRot(-1.28f),2.56,.26+1.53*step(0,5,t),26,MINT,1-step(1,7,t),.67,.074);
    }
    void cast(float part){
        if(!m.isAlive()){
            double t=m.deathTime-1+part;
            for(int i=0;i<17;i++){
                double k=sat((t-i%5)/14.);
                Vec3 p=place("north",0).add(polar(2.4*i).scale((.7+.3*(i%3))*k)).add(0,k*(2+.36*(i%5)),0);
                star(p,.11+.025*(i%3),i%4==0?GOLD:MINT,sin(PI*k));
            }
            return;
        }
        crown(.93);
        switch(m.motion()){
            case DRAW,FAN->archery(m.motion()==FAN);
            case BUTT->horns();
            default->{}
        }
    }
    static void feather(Signs s,Vec3 v,double age){
        Vec3 direction=v.normalize(),across=across(direction).normalize(),up=direction.cross(across);
        for(int j=0;j<2;j++){
            Vec3 prev=null;
            for(int i=0;i<=10;i++){
                double u=i*.1,angle=age*.92+u*5.7+j*PI;
                Vec3 p=direction.scale(-.38-u*min(2.44,age*v.length()))
                    .add(across.scale(.089*sin(angle))).add(up.scale(.089*cos(angle)));
                if(i!=0)s.strip(prev,p,(j==0?across:up).scale(.017),j==0?BLUE:WHITE,1-u);
                prev=p;
            }
        }
    }
}