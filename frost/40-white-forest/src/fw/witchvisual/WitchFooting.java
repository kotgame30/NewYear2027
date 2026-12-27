package fw.witchvisual;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import fw.witchvisual.WitchBank.Clip;
import fw.witchvisual.WitchBank.Instance;

/**
 * Correct the last few pixels of a planted sole when the entity rounds a corner.
 * Entity movement, casting anchors and the cloak never move with this correction.
 * One tiny contact cache per visible actor. No client world/entity references.
 */
final class WitchFooting {
    private static final class Pin {
        final String side;
        boolean planted;
        double x,z,yaw,dx,dz,twist;
        float lastPhase;
        Pin(String side){this.side=side;}
        void clear(){planted=false;dx=dz=twist=0;}
    }
    private final Pin left=new Pin("left"),right=new Pin("right");
    private final Vector3f a=new Vector3f(),b=new Vector3f();
    private final Quaternionf turn=new Quaternionf();
    private int id,lastId;
    private double cos,sin,rot,x,z,clock=-1,time=-1;
    private boolean fresh;
    private float f,mix;

    void begin(int id,float frame,float blend,double x,double z,float yaw,double time) {
        this.id=id;this.x=x;this.z=z;f=frame;mix=blend;this.time=time;
        rot=Math.toRadians(yaw);cos=Math.cos(rot);sin=Math.sin(rot);
        fresh=clock!=time || id!=lastId;
        if(time<clock||time>clock+2||id!=lastId||blend>.65f){left.clear();right.clear();}
        clock=time;lastId=id;
    }

    void solve(Clip clip,WitchPose pose){
        if(!WitchStride.moving(id))return;
        adjust(clip,pose,left,false);adjust(clip,pose,right,true);
        fresh=false; // the transparent pass reuses the same target
    }

    private void adjust(Clip c,WitchPose rig,Pin pin,boolean rightSide){
        float shift=WitchStride.offset(id,rightSide);
        float q=f/WitchStride.period(id)-shift;q-=(float)Math.floor(q);
        String part="P"+c.phase+".",side=pin.side;
        Instance boot=c.byName.get(part+side+"_boot.geo");
        if(boot==null||!rig.solve(boot)){pin.clear();return;}
        float[] m=boot.tmp;
        if(fresh){
            // The heel and toe roll are authored. Pin only the flat interval
            // and reduce the residual smoothly before lift-off, in either direction.
            double window=WitchVeil.ease((q-.051f)/.055f)*WitchVeil.ease((WitchStride.duty(id)-q-.025f)/.09f);
            double strength=window*WitchVeil.ease(1-mix/.65f);
            if(strength<=.001||Math.abs(m[7]-(id==3?.187f:.182f))>.038){pin.clear();return;}
            double wx=x+cos*m[3]-sin*m[11],wz=z+sin*m[3]+cos*m[11];
            if(!pin.planted||Math.abs(pin.lastPhase-q)>.39f){
                pin.x=wx;pin.z=wz;pin.yaw=rot;pin.planted=true;
            }
            pin.lastPhase=q;
            double dx=pin.x-wx,dz=pin.z-wz;
            double len=Math.sqrt(dx*dx+dz*dz);
            double reach=.17;
            if(len>reach){
                // A rapid turn or shove yields instead of extending the leg.
                dx*=reach/len;dz*=reach/len;pin.x=wx+dx;pin.z=wz+dz;
            }
            pin.dx=(cos*dx+sin*dz)*strength;
            pin.dz=(cos*dz-sin*dx)*strength;
            double angle=Math.IEEEremainder(pin.yaw-rot,2*Math.PI);
            pin.twist=Math.max(-.31,Math.min(.31,angle))*strength;
            // A planted heel can otherwise cut across the other boot when
            // backing around the player. Keep a lane for the swinging toe.
            Instance other=c.byName.get(part+(rightSide?"left":"right")+"_boot.geo");
            if(other!=null&&rig.solve(other)){
                double gap=Math.abs(m[11]+pin.dz-other.tmp[11]);
                double clearance=.225+.07*Math.abs(pin.twist);
                double available=Math.max(0,Math.abs(m[3]-other.tmp[3])-clearance);
                double inward=rightSide?-pin.dx:pin.dx;
                if(inward>available){
                    double ease=WitchVeil.ease((float)((.45-gap)/.18));
                    pin.dx+=(rightSide?1:-1)*ease*(inward-available);
                }
            }
        }
        if(!pin.planted || Math.abs(pin.dx)+Math.abs(pin.dz)+Math.abs(pin.twist)<.00001)return;
        Instance hip=c.byName.get(part+"body_"+side+"_thigh.geo");
        Instance shin=c.byName.get(part+side+"_leg.geo");
        Instance knee=c.byName.get(part+"body_"+side+"_knee.geo");
        if(hip==null||shin==null||knee==null||!rig.solve(hip)||!rig.solve(shin)||!rig.solve(knee))return;
        float[] h=hip.tmp,k=shin.tmp;
        double vx=k[3]-h[3],vy=k[7]-h[7],vz=k[11]-h[11];
        double ux=m[3]-k[3],uy=m[7]-k[7],uz=m[11]-k[11];
        double l2=vx*vx+vy*vy+vz*vz,r2=ux*ux+uy*uy+uz*uz;
        double X=vx+ux,Y=vy+uy,Z=vz+uz;
        double bound=Math.sqrt(l2)+Math.sqrt(r2)-.003;
        double A=pin.dx*pin.dx+pin.dz*pin.dz,B=X*pin.dx+Z*pin.dz,C=X*X+Y*Y+Z*Z-bound*bound;
        double scale=1;
        if(C>0 || l2<.01 || r2<.01)return;
        if(A+2*B+C>0 && A>.0000001)scale=Math.max(0,Math.min(1,(-B+Math.sqrt(Math.max(0,B*B-A*C)))/A));
        X+=pin.dx*scale;Z+=pin.dz*scale;
        double length=Math.sqrt(X*X+Y*Y+Z*Z);
        if(length<.1)return;
        double along=(l2-r2+length*length)/(2*length);
        double ex=X/length,ey=Y/length,ez=Z/length;
        double proj=vx*ex+vy*ey+vz*ez;
        double bx=vx-ex*proj,by=vy-ey*proj,bz=vz-ez*proj;
        double bend=bx*bx+by*by+bz*bz;
        if(bend<.0000005)return;
        double r=Math.sqrt(Math.max(0,(l2-along*along)/bend));
        double ax=ex*along+bx*r,ay=ey*along+by*r,az=ez*along+bz*r;
        rotation(vx,vy,vz,ax,ay,az);hip.rotateBasis(turn);
        rotation(ux,uy,uz,X-ax,Y-ay,Z-az);
        shin.rotateBasis(turn);knee.rotateBasis(turn);
        k[3]=knee.tmp[3]=(float)(h[3]+ax);
        k[7]=knee.tmp[7]=(float)(h[7]+ay);
        k[11]=knee.tmp[11]=(float)(h[11]+az);
        m[3]=(float)(h[3]+X);m[11]=(float)(h[11]+Z);
        boot.rotateBasis(turn.rotationY((float)-pin.twist));
    }
    private void rotation(double ax,double ay,double az,double bx,double by,double bz){
        a.set((float)ax,(float)ay,(float)az);
        b.set((float)bx,(float)by,(float)bz);
        turn.rotationTo(a,b);
    }
}
