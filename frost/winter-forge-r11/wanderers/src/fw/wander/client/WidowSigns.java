package fw.wander.client;

import fw.wander.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.wander.Move.*;
import static fw.wander.client.Performance.*;
import static fw.wander.client.Signs.*;

/** A standing mirror marks the breakable decoy. All strokes are client
 * geometry. Neither a shard nor the frame adds an entity or a hitbox. */
final class WidowSigns {
    private static final int ICE=0x9ffff6, SILVER=0xeeffff, GLASS=0x208eaa, DARK=0x303764;
    private final Walker m;
    private final Signs s;
    private final Rig rig;
    private final Vec3 front,side;
    private final double f,time;
    private final float part;
    WidowSigns(Walker m,Signs s,Rig rig,float part){
        this.m=m;this.s=s;this.rig=rig;this.part=part;
        f=m.phase()+part;time=m.tickCount+part;
        front=polar(toRadians(-Mth.rotLerp(part,m.yBodyRotO,m.yBodyRot)));
        side=across(front);
    }
    private Vec3 place(V v){
        return side.scale(v.x()/24).add(0,v.y()/24,0).add(front.scale(v.z()/24));
    }
    private void gleam(Vec3 p,double size,double alpha){
        if(alpha<.016)return;
        s.kite(p,UP.scale(size),side.scale(size*.24),ICE,alpha);
        s.kite(p,side.scale(size*.81),UP.scale(size*.16),SILVER,alpha);
        s.kite(p,front.scale(size*.63),UP.scale(size*.17),ICE,alpha);
    }
    private void shard(Vec3 p,double size,double angle,double alpha){
        Vec3 h=UP.scale(cos(angle)).add(side.scale(sin(angle)));
        Vec3 w=side.scale(cos(angle)).add(UP.scale(-sin(angle)));
        Vec3 a=p.add(h.scale(size)),b=p.subtract(h.scale(.86*size));
        Vec3 l=p.add(w.scale(.44*size)),r=p.subtract(w.scale(.53*size));
        s.sheet(a,l,b,r,GLASS,.94*alpha,.49*alpha);
        s.sheet(a,l,p,p,ICE,alpha,.44*alpha);
        s.strip(a,r,l.subtract(p).scale(.12),SILVER,alpha);
    }
    private void burst(double elapsed,boolean dying){
        if(elapsed<0||elapsed>16)return;
        double alpha=bump(elapsed,0,1.3,7,16);
        for(int i=0;i<(dying?27:16);i++){
            double a=2.4*i;
            double radius=.21+elapsed*(.054+.042*sin(3.1*i));
            double y=1.28+.58*cos(5.3*i)+elapsed*(.18+.094*sin(i*7.9)-.018*elapsed);
            if(y<.08)continue;
            Vec3 at=polar(a+elapsed*.037).scale(radius).add(0,y,0);
            shard(at,(.064+.059*(1+sin(a)))*alpha,a+elapsed*.34,alpha);
            if(i%4==0)gleam(at,.14*alpha,alpha);
        }
    }
    // A cut silver frame with an open centre. Floor ring remains visible
    // from behind and from the two narrow viewing angles along the pane.
    private void mirror(double alpha,double scale,boolean echo){
        Vec3 center=new Vec3(0,1.32,0);
        Vec3 prev=null;
        for(int i=0;i<=32;i++){
            double a=i*(PI/16);
            Vec3 axis=side.scale(sin(a)).add(UP.scale(cos(a)));
            Vec3 point=center.add(side.scale(.89*sin(a)*scale)).add(0,1.29*cos(a)*scale,0);
            if(prev!=null){
                s.strip(prev,point,axis.scale(.034),DARK,alpha);
                s.strip(prev.add(front.scale(.009)),point.add(front.scale(.009)),axis.scale(.016),ICE,alpha);
                s.strip(prev.subtract(front.scale(.009)),point.subtract(front.scale(.009)),axis.scale(.016),ICE,alpha);
                if(echo)s.sheet(prev,point,point.lerp(center,.26),prev.lerp(center,.26),GLASS,alpha*.6,0);
            }
            if(i<32&&i%4==0){
                shard(point,i%8==0?.147:.094,-a,alpha);
                if(i%8==0)gleam(point,.18,alpha*(.66+.34*sin(time*.45+i)));
            }
            prev=point;
        }
        if(echo){
            s.belt(m,Vec3.ZERO,front,PI*2,.81,26,GLASS,alpha,.26,.044);
            double u=(time%14)/14;
            double w=.73*sin(u*PI);
            Vec3 at=center.add(front.scale(.4)).add(0,1.03-2.06*u,0);
            Vec3 a=at.subtract(side.scale(w)),b=at.add(side.scale(w)).add(0,w*.45,0);
            s.sheet(a,b,b.add(0,.18,0),a.add(0,.18,0),ICE,.68*alpha,0);
        }
    }

    private void knife(double age){
        if(age< -6||age>=6)return;
        var knife=rig.b("dagger");
        Vec3 tip=place(new V(0,-12.72,0).world(knife)),base=place(new V(0,-4,0).world(knife));
        gleam(tip,.235,pulse(age,-4,1.07));
        double alpha=bump(age,-3.9,-1.1,1.3,5.9);
        if(alpha<.01)return;
        var pose=new Performance(rig,m.motion(),time+(m.getId()&63)*4.37,f,
              Mth.lerp(part,m.prevPace,m.pace),0,0,0,0,0,0,false);
        for(int j=1;j<=14;j++){
            double u=j/14.;
            V[] pair=WidowMotion.path(pose,f-u*2.83);
            Vec3 next=place(pair[0]),inner=place(pair[1]);
            double a=alpha*(1-u*u);
            s.sheet(tip,next,inner,base,GLASS,a*.94,0);
            s.sheet(tip,next,next.lerp(inner,.55),tip.lerp(base,.55),ICE,a,.04*a);
            s.sheet(tip,next,next.lerp(inner,.093),tip.lerp(base,.093),SILVER,a,a*.7);
            tip=next;base=inner;
        }
        Vec3 contact=Trails.forward(m).scale(1.48).add(0,1.04,0);
        gleam(contact,.36,pulse(age,.16,.82));
        if(age>=0)for(int j=0;j<7;j++){
            double a=j*2.4;
            shard(contact.add(polar(a).scale(age*.125)).add(0,age*(.16*cos(a)-.014*age),0),.089*alpha,a+age*.4,alpha);
        }
    }
    void cast(){
        if(!m.isAlive()){
            burst(m.deathTime-5+part,true);return;
        }
        if(m.echo){mirror(step(0,2,time),.84+.16*step(0,3,time),true);return;}
        if(m.motion()==STAB){knife(f-STAB.impact);return;}
        if(m.motion()!=FADE||f>=FADE.length)return;
        boolean broken=m.aura()>0;
        if(broken){burst(f-24,false);return;}
        double flash=bump(f,1,7,9,13)+bump(f,18,23,24,28);
        if(flash>0){
            mirror(flash,.62+.45*flash,false);
            for(int j=0;j<4;j++)gleam(place(O.world(rig.b("glass"+j))),.17,flash);
        }
        knife(f-33);
    }
}
