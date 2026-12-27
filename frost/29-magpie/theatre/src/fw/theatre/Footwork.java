package fw.theatre;

import java.io.*;
import java.util.Objects;
import java.util.zip.GZIPInputStream;
import net.minecraft.util.Mth;

/** Local to one actor. The distance is taken from the rendered position, including
 * network interpolation. Extra render passes at the same time cannot advance the gait. */
final class Footwork {
    private double x,z,time=Double.NaN,travel;
    private float yaw;
    private double fore,side,pitchVelocity,rollVelocity;
    private float pitch,roll;
    float stride;
    private boolean stopped;

    static InputStream clips(String actor)throws IOException{
        var root="/assets/frosttheatre/";
        InputStream base=Objects.requireNonNull(Footwork.class.getResourceAsStream(root+actor+".trace"));
        // The last clip replaces just "walk". All action, grip, contact and recovery keys stay intact.
        var walk=new GZIPInputStream(Objects.requireNonNull(Footwork.class.getResourceAsStream(root+"walk/"+actor+".trace.gz")));
        return new SequenceInputStream(base,walk);
    }
    static float cloth(String bone){
        if(bone.startsWith("cloth_"))return bone.endsWith("_0")?.11f:.17f;
        if(bone.startsWith("hood_fold_"))return .145f;
        if(bone.contains("_bend_"))return .122f;
        if(bone.endsWith("_drape"))return .21f;
        return switch(bone){
            case "tail_root"->.69f;
            case "tail_elbow"->.48f;
            case "tail_tip","hood_tassel"->.54f;
            default->0;
        };
    }
    float lean(float fabric){return pitch*fabric;}
    float sway(float fabric){return roll*fabric;}
    boolean stopped(){return stopped;}
    private double rest;
    float sample(RoomActor actor,float partial,double cycle){
        double now=actor.tickCount+(double)partial;
        double px=Mth.lerp((double)partial,actor.xo,actor.getX()),pz=Mth.lerp((double)partial,actor.zo,actor.getZ());
        float angle=Mth.rotLerp(partial,actor.yRotO,actor.getYRot());
        double dt=now-time,dx=px-x,dz=pz-z;
        double distance=Math.hypot(dx,dz);
        if(!Double.isFinite(dt)||dt>4||dt<0||distance>1.8){
            travel=0;pitch=roll=stride=0;rest=0;stopped=false;
            pitchVelocity=rollVelocity=fore=side=0;
        }else if(dt>1.e-5){
            double a=angle*Math.PI/180.,s=Math.sin(a),c=Math.cos(a);
            double forward=-s*dx+c*dz,across=c*dx+s*dz;
            if(distance>.00001)travel+=distance*(forward<-.32*distance?-1:1);
            double speed=distance/dt;
            rest=speed<.005?rest+dt:0;stopped=rest>2;
            stride=(float)Math.min(.56,speed*6.4);
            // Damped secondary displacement, bounded during knockback and fast changes of direction.
            double fv=Math.clamp(forward/dt,-.36,.36),sv=Math.clamp(across/dt,-.36,.36);
            double turn=Mth.wrapDegrees(angle-yaw)/dt;
            double targetPitch=Math.clamp(fv*12+(fv-fore)*31,-8.,8.);
            double targetRoll=Math.clamp(-turn*.24-sv*19+(side-sv)*21,-10.,10.);
            double blend=1-Math.exp(-dt*.82);
            fore+=blend*(fv-fore);side+=blend*(sv-side);
            int steps=(int)Math.ceil(dt/.25);double h=dt/steps;
            for(int i=0;i<steps;i++){
                pitchVelocity+=((targetPitch-pitch)*.29-pitchVelocity*.76)*h;
                rollVelocity+=((targetRoll-roll)*.26-rollVelocity*.72)*h;
                pitch+=pitchVelocity*h;roll+=rollVelocity*h;
            }
        }else return (float)(travel/cycle-Math.floor(travel/cycle));
        time=now;x=px;z=pz;yaw=angle;
        return (float)(travel/cycle-Math.floor(travel/cycle));
    }
}
