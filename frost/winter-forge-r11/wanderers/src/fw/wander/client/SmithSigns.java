package fw.wander.client;

import fw.wander.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static fw.wander.client.Signs.*;

final class SmithSigns {
    private static final int HOT=0xffefb5,COAL=0xff8832;
    private static final int[] GEMS={0xff5030,0xd288ff,0x5dffc3};
    private final Walker m;
    private final Signs s;
    private final Rig rig;
    private final double f;
    private final Vec3 front,side;
    private final int gem,color;
    SmithSigns(Walker m,Signs s,Rig rig,float part){
        this.m=m;this.s=s;this.rig=rig;f=m.phase()+part;
        front=polar(toRadians(-Mth.rotLerp(part,m.yBodyRotO,m.yBodyRot)));
        side=across(front);gem=m.charge()%3;color=GEMS[gem];
    }
    private Vec3 place(V p){
        return side.scale(p.x()/24).add(0,p.y()/24,0).add(front.scale(p.z()/24));
    }
    private Vec3 anchor(String bone,double z){
        return place(new V(0,0,z).world(rig.b(bone)));
    }
    private void flare(Vec3 p,double r,int c,double alpha){
        s.kite(p,UP.scale(r),side.scale(.36*r),c,alpha);
        s.kite(p,side.scale(.91*r),UP.scale(.13*r),HOT,alpha);
        s.kite(p,front.scale(.91*r),UP.scale(.13*r),HOT,alpha);
    }
    // Ballistic sparks, computed from the event clock. No particle entities.
    private void spray(Vec3 at,double tick,int c,int count,double scale){
        if(tick<0||tick>=13)return;
        for(int i=0;i<count;i++){
            double t=tick/(6+i%8);
            if(t>=1)continue;
            Vec3 v=polar(i*2.39996).scale((.59+.24*(i%9))*scale);
            double h=(.3+.116*(i%7))*scale;
            Vec3 p=at.add(v.scale(t)).add(0,4*h*t*(1-t),0);
            Vec3 tail=v.add(0,4*h*(1-2*t),0).scale(-.165*(1-t));
            Vec3 w=across(v).normalize().scale(.041*scale);
            s.sheet(p.add(w),p.subtract(w),p.add(tail).subtract(w),p.add(tail).add(w),i%3==0?HOT:c,1-t*t,0);
            s.kite(p,UP.scale(.063*scale),w.scale(1.34),i%3==0?c:0x9b4726,1-t*t);
            s.kite(p,UP.scale(.037*scale),w,HOT,1-t*t);
        }
    }
    private void ribbon(boolean forge,double t,int c){
        if(t<=-5.3||t>=3.3)return;
        double alpha=1-step(0,3.3,t);
        Vec3 a=null,b=null;
        for(int i=0;i<=12;i++){
            double u=max(-5.4,min(0,t)-i*.24);
            var hammer=SmithMotion.swing(forge,u);
            Vec3 p=place(hammer.point(new V(-29,-6,0))),q=place(hammer.point(new V(-20,-6,0)));
            if(a!=null){
                double k=(13-i)/12.;
                s.sheet(a,b,q,p,c,.46*alpha*k,.38*alpha*k);
                s.sheet(a,a.lerp(b,.1),p.lerp(q,.1),p,HOT,.98*alpha*k,.85*alpha*k);
            }
            if(u<=-5.4)break;
            a=p;b=q;
        }
    }
    private void warning(boolean forge,Vec3 dir,Vec3 at,double t,int c){
        double arc=forge?PI:acos(-.08),radius=forge?4:3.9;
        Vec3 center=forge?at:Vec3.ZERO;
        double alpha=step(-m.motion().impact,-10,t)*(1-step(0,6,t));
        if(alpha<.01)return;
        double lock=step(-6,-5,t);
        s.belt(m,center,dir.yRot((float)-arc),2*arc,radius,forge?64:36,c,alpha,.095+.21*lock,.045);
        int n=forge?16:9;
        for(int i=0;i<n;i++){
            Vec3 v=dir.yRot((float)(arc*(2.*(i+.5)/n-1)));
            Vec3 p=s.floorAt(m,center.add(v.scale(radius-.26)));
            Vec3 tip=v.scale(.15),edge=across(v).scale(.095);
            s.kite(p,tip,edge,c,alpha);
            if(lock>0)s.kite(p.add(0,.01,0),tip.scale(.58),edge.scale(.49),HOT,alpha*lock);
        }
    }
    // Short, tapering fissures follow the collision surface, with a dark
    // rim so the core remains visible against snow and pale stone.
    private void fissures(Vec3 at,double tick,int c,boolean forge){
        double a=1-step(5,14,tick);
        if(a<=0)return;
        for(int i=0;i<(forge?9:5);i++){
            Vec3 v=polar(i*2.39996),u=across(v);
            Vec3 prev=s.floorAt(m,at);
            double reach=(forge?2.36:1.32)+.28*(i%4);
            for(int j=1;j<=5;j++){
                double grow=step(.49*(j-1),.49*j+.56,tick);
                if(grow<.001)break;
                Vec3 end=s.floorAt(m,at.add(v.scale(reach*j*.2)).add(u.scale(.25*sin(i+j*4.21))));
                if(abs(end.y-prev.y)>.52)break;
                Vec3 tip=prev.lerp(end,grow),w=u.scale(.072-.009*j);
                s.strip(prev,tip,w,0x52273b,.88*a);
                s.strip(prev.add(0,.009,0),tip.add(0,.009,0),w.scale(.56),c,a);
                if(grow<1)break;
                prev=tip;
            }
        }
    }
    private void strike(boolean forge){
        double t=f-m.motion().impact;
        int c=forge?color:COAL;
        Vec3 dir=Trails.forward(m),at=dir.scale(forge?1.4:1.48);
        warning(forge,dir,at,t,c);
        ribbon(forge,t,c);
        if(t<0){
            Vec3 head=anchor("heart",4.4);
            flare(head,step(-14,-4,t)*.27,c,.86);
            if(forge&&gem==1&&m.aura()>0){
                double k=1-m.aura()/15.;
                for(int i=0;i<6;i++)flare(head.add(polar(i*PI/3+k).scale(k)).add(0,k*.46,0),.13,c,1-k);
            }
            return;
        }
        fissures(at,t,c,forge);
        Vec3 p=s.floorAt(m,at);
        spray(p,t,c,forge?41:23,forge?1:.73);
        if(t<5)flare(p.add(0,.07,0),.56*(1-t/5),HOT,1-t/5);
        if(!forge||t>=16)return;
        double a=1-step(3,10,t),r=step(-1,6,t)*3.94;
        s.belt(m,at,dir,2*PI,r,42,c,a,.45,.077);
        if(gem==0){
            for(int i=0;i<20&&a>0;i++){
                Vec3 v=polar(i*PI/10);
                Vec3 base=s.floorAt(m,at.add(v.scale(r)));
                Vec3 w=across(v).scale(.13);
                Vec3 peak=base.add(v.scale(.19)).add(0,(.36+.14*(i%4))*a,0);
                s.sheet(base.add(w),base.subtract(w),peak,peak,COAL,a,0);
            }
        }else if(gem==1){
            for(int i=0;i<12&&a>0;i++){
                Vec3 v=polar(i*PI/6+t*.068);
                Vec3 mid=s.floorAt(m,at.add(v.scale(r))).add(0,.42*a,0);
                s.kite(mid,UP.scale(.43*a),across(v).scale(.17),c,.78*a);
                s.kite(mid,UP.scale(.19*a),across(v).scale(.05),HOT,a);
            }
        }else{
            for(int i=0;i<15;i++){
                double u=sat((t-.24*i)/12);
                Vec3 start=at.add(polar(i*2.4).scale(1.81)).add(0,.12,0);
                Vec3 mid=start.lerp(anchor("socket2",2),u).add(0,.88*sin(PI*u),0);
                flare(mid,.118,c,sin(PI*u));
            }
        }
    }
    private void inlay(){
        double t=f-INLAY.impact;
        int next=t<0?(gem+1)%3:gem;
        Vec3 a=anchor("socket"+next,2.4),b=anchor("heart",4.5);
        for(int i=0;i<6;i++){
            double u=sat((t+10+i*.34)/10);
            Vec3 p=a.lerp(b,u).add(front.scale(.28*sin(PI*u))).add(0,.37*sin(PI*u),0);
            flare(p,.048+.016*i,GEMS[next],sin(PI*u));
        }
        if(t>=0){
            flare(b,.38*pulse(t,1,1.8),HOT,1-step(2,5,t));
            spray(b,t*1.6,color,15,.36);
        }
    }
    void cast(float part){
        if(!m.isAlive()){
            double t=m.deathTime-1+part;
            spray(anchor("heart",4),t-8,COAL,18,.62);
            return;
        }
        switch(m.motion()){
            case FORGE,CRUSH->strike(m.motion()==FORGE);
            case INLAY->inlay();
            default->{}
        }
    }
}