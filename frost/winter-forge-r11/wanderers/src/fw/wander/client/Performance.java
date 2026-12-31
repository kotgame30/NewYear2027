package fw.wander.client;

import fw.wander.*;
import static java.lang.Math.*;
import static fw.wander.Move.*;

/** Poses are evaluated from the server's action clock. All joint offsets are
 * relative to the authored rest pose. No feedback from FPS or last entity. */
final class Performance {
    static final String[] SIDE={"r","l"};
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
        pose.animate(e.kind,e.hurtTime,e.deathTime,p);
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
    void animate(Kind kind,int hurt,int death,float part){
        switch(kind){
            case CAPERCAILLIE->GrouseMotion.pose(this,hurt,death,part);
            case BELL->BellMotion.pose(this,hurt,death,part);
            case DANCER->DancerMotion.pose(this,hurt,death,part);
            case WIDOW->WidowMotion.pose(this,hurt,death,part);
            case LYNX->LynxMotion.pose(this,hurt,death,part);
            case SMITH->SmithMotion.pose(this,hurt,death,part);
            case STAG->StagMotion.pose(this,hurt,death,part);
            case OWL->OwlMotion.pose(this,hurt,death,part);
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
    // Solve two fixed-length segments in the pole plane. Rest offsets have
    // a small forward component, so include that angle in each joint frame.
    private static void segment(Rig.Bone bone,V up,V side,Rig.Bone child){
        V front=side.cross(up);
        double length=hypot(child.ty,child.tz),c=-child.ty/length,s=child.tz/length;
        frame(bone,side,up.times(c).plus(front.times(s)),front.times(c).sub(up.times(s)));
    }
    static void limb(Rig.Bone base,Rig.Bone mid,Rig.Bone end,V goal,V pole,boolean leg){
        V start=O.world(base),delta=goal.sub(start);
        double u=hypot(mid.ty,mid.tz),l=hypot(end.ty,end.tz);
        // Keep the foot planted at maximum extension. The small correction
        // happens at the top of the leg, inside the body.
        if(leg&&delta.len()>u+l-.08){
            V adjust=delta.unit().times(delta.len()-u-l+.08);
            V local=adjust.localAxis(base.parent);
            base.shift(local.x(),local.y(),local.z());
            delta=delta.sub(adjust);
        }
        double d=Math.clamp(delta.len(),abs(u-l)+.05,u+l-.05);
        V n=delta.unit(),axis=n.cross(pole).unit();
        double along=(d*d+u*u-l*l)/(2*d);
        V joint=n.times(along).plus(axis.cross(n).times(sqrt(max(0,u*u-along*along))));
        V side=axis.times(leg?-1:1);
        segment(base,joint.times(-1/u),side,mid);
        segment(mid,joint.sub(n.times(d)).times(1/l),side,end);
    }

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
}
