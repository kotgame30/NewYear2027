package fw.wander.client;

import fw.wander.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static fw.wander.client.Signs.*;

/** Short optic glint, clipped sight line and snow blown from the muzzle.
 * These are local meshes. They cannot mark a player or trigger a hit. */
final class OwlSigns {
    private static final int SKY=0x5bbaff,INK=0x2559b0,ICE=0xbbf6ff,WHITE=0xffffff,GOLD=0xffbb4a;
    private final Walker m;
    private final Signs s;
    private final Rig rig;
    private final Vec3 front,side;
    private final double f;
    OwlSigns(Walker m,Signs s,Rig rig,float part){
        this.m=m;this.s=s;this.rig=rig;f=m.phase()+part;
        front=polar(toRadians(-Mth.rotLerp(part,m.yBodyRotO,m.yBodyRot)));
        side=across(front);
    }
    private Vec3 place(String key,V local){
        V p=local.world(rig.b(key));
        return side.scale(p.x()/24).add(0,p.y()/24,0).add(front.scale(p.z()/24));
    }
    private void glitter(Vec3 at,double r,int c,double alpha){
        if(alpha<.012||r<.001)return;
        s.kite(at,UP.scale(r),side.scale(.35*r),c,alpha);
        s.kite(at,side.scale(r),UP.scale(.21*r),WHITE,alpha);
        s.kite(at,front.scale(r),UP.scale(.22*r),c,alpha);
    }
    private void sight(double t){
        Vec3 lens=place("glint",Z.times(.37));
        double strength=step(-16,-12,t),burst=pulse(t,-12,1.3)+.49*step(-5,0,t);
        double size=.14+.26*burst;
        s.kite(lens,side.scale(.23+.52*burst),UP.scale(.027),SKY,strength);
        glitter(lens,size,WHITE,strength);
        Vec3 last=null;
        for(int i=0;i<=24;i++){
            double a=PI*i/12;
            Vec3 offset=side.scale(cos(a)).add(UP.scale(sin(a)));
            Vec3 v=lens.add(offset.scale(.16+.27*(1-step(-12,0,t))));
            if(i%6==0)s.strip(v,v.add(offset.scale(.087)),front.cross(offset).scale(.016),ICE,strength);
            if(last!=null&&i%6!=1)s.strip(last,v,offset.scale(.012),SKY,strength*.9);
            last=v;
        }
        if(t< -12)return;
        Vec3 origin=s.origin.add(0,m.kind.eyes-.32,0).add(Trails.forward(m).scale(.82));
        Vec3 hit=m.level().clip(new ClipContext(origin,m.focus(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m)).getLocation();
        Vec3 axis=hit.subtract(origin);
        double len=axis.length();
        if(len<1.38)return;
        Vec3 dir=axis.normalize(),lateral=across(dir).normalize();
        Vec3 start=origin.subtract(s.origin).add(dir.scale(1.33));
        Vec3 end=hit.subtract(s.origin);
        for(Vec3 v:new Vec3[]{lateral,dir.cross(lateral)}){
            s.strip(start,end,v.scale(.026),INK,.43);
            s.strip(start,end,v.scale(.012),ICE,.92);
        }
        // Three cold pulses run back into the muzzle as the window closes.
        for(int i=0;i<3;i++){
            double u=sat((-t-i*1.6)/12);
            glitter(start.lerp(end,u),.12,SKY,sin(PI*u));
        }
    }
    private void discharge(double t){
        Vec3 muzzle=place("flash",O);
        Vec3 dir=muzzle.subtract(place("rifle",O)).normalize();
        Vec3 u=across(dir).normalize(),v=dir.cross(u);
        double light=1-step(.38,2.4,t);
        if(light>0){
            Vec3 peak=muzzle.add(dir.scale(.66*light));
            for(int i=0;i<8;i++){
                double a=i*PI/4;
                Vec3 rim=u.scale(cos(a)).add(v.scale(sin(a)));
                Vec3 w=dir.cross(rim).scale(.068);
                Vec3 tip=muzzle.add(rim.scale((i%2==0?.41:.26)*light)).add(dir.scale(.24));
                s.sheet(muzzle.add(w),tip,muzzle.subtract(w),peak,i%2==0?GOLD:WHITE,light,.12*light);
            }
        }
        for(int i=0;i<22;i++){
            double k=sat(t/(6+i%7));
            if(k==1)continue;
            double a=2.4*i;
            Vec3 r=u.scale(cos(a)).add(v.scale(sin(a)));
            Vec3 p=muzzle.add(dir.scale(.12+k*(.74+.28*(i%4))))
                .add(r.scale((.42+.2*(i%3))*sqrt(k))).add(0,.27*k,0);
            Vec3 w=dir.cross(r).scale(.019+.014*k);
            Vec3 tail=p.subtract(dir.add(r).scale(.25*(1-k)));
            s.sheet(p.add(w),p.subtract(w),tail.subtract(w),tail.add(w),i%4==0?GOLD:SKY,1-k,0);
            glitter(p,.068,i%2==0?SKY:WHITE,1-k);
        }
    }
    private void eject(double t){
        if(t<0||t>=12)return;
        double q=t/12;
        Vec3 casePos=place("bolt",O).add(side.scale(-.19-1.39*q)).add(0,1.65*q-2.95*q*q,0)
            .add(front.scale(.19+.34*q));
        Vec3 a=side.scale(cos(t*1.48)).add(UP.scale(sin(t*1.48)));
        Vec3 b=front.cross(a).scale(.023);
        s.strip(casePos,casePos.add(a.scale(.13)),b,GOLD,1-q*q);
        s.strip(casePos,casePos.add(a.scale(.13)),front.scale(.026),GOLD,1-q*q);
        glitter(casePos,.067,WHITE,pulse(t,2,1.7));
    }
    private void bash(){
        double t=f-BUTT.impact;
        if(t>9)return;
        Vec3 dir=Trails.forward(m);
        double arc=acos(-.08),a=step(-9,-5,t)*(1-step(0,4,t));
        s.belt(m,Vec3.ZERO,dir.yRot((float)-arc),2*arc,3.3,36,SKY,a,.16,.042);
        if(t< -4)return;
        Vec3 butt=place("rifle",new V(0,-3.96,-17.44));
        double strength=step(-4,-2,t)*(1-step(0,5,t));
        for(int i=0;i<9;i++){
            double u=i/9.;
            Vec3 a1=butt.add(side.scale(.98*u)).add(0,.2*u,0).add(front.scale(-.72*u*u));
            Vec3 a2=butt.add(side.scale(.98*(u+.112))).add(0,.2*(u+.112),0).add(front.scale(-.72*(u+.112)*(u+.112)));
            s.strip(a1,a2,UP.scale(.12*(1-u)),i<2?WHITE:SKY,strength*(1-u));
        }
        if(t<0)return;
        Vec3 center=dir.scale(1.46);
        s.belt(m,center,dir.yRot(-1.28f),2.56,.23+1.55*step(0,6,t),26,ICE,1-step(1,8,t),.57,.062);
        for(int i=0;i<13;i++){
            double k=sat(t/(6+i%4));
            glitter(center.add(polar(i*2.4).scale(k*1.16)).add(0,.94+.78*k-1.23*k*k,0),.09,SKY,1-k);
        }
    }
    void cast(float part){
        if(!m.isAlive()){
            double t=m.deathTime-1+part;
            for(int i=0;i<14;i++){
                double u=sat((t-i%5)/15.);
                Vec3 p=place("quill"+(i%9),O).add(polar(i*2.4).scale(.25+u)).add(0,u*(1+.52*(i%3)),0);
                Vec3 axis=side.scale(sin(6*u+i)*.093).add(UP.scale(.16));
                s.kite(p,axis,front.cross(axis).scale(.27),i%3==0?SKY:ICE,sin(PI*u));
                glitter(p,.048,WHITE,sin(PI*u));
            }
        }else if(m.motion()==SCOPE){
            double t=f-SCOPE.impact;
            if(t>=-16&&t<0)sight(t);
            if(m.charge()==1){
                if(t>=0&&t<12)discharge(t);
                eject(t-11);
            }
        }else if(m.motion()==BUTT)bash();
    }
}