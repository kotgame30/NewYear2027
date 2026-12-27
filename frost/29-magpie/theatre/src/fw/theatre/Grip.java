package fw.theatre;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * A crossfade interpolates rotations on their shortest arc, whereas translating
 * each joint independently describes a chord. That chord shortens the arms and
 * lets the handles slide inside the hand. Retain the interpolated orientations
 * and evaluate the original local attachment points from shoulder to fingertips.
 */
final class Grip {
    private record Joint(int parent,int child,float x,float y,float z) {
        static Joint read(float[] p,int a,int b){
            float dx=p[b+3]-p[a+3],dy=p[b+7]-p[a+7],dz=p[b+11]-p[a+11];
            return new Joint(a,b,p[a]*dx+p[a+4]*dy+p[a+8]*dz,
                p[a+1]*dx+p[a+5]*dy+p[a+9]*dz,p[a+2]*dx+p[a+6]*dy+p[a+10]*dz);
        }
        void attach(float[] p){
            int a=parent,b=child;
            float u=p[a]*x+p[a+1]*y+p[a+2]*z+p[a+3];
            float v=p[a+4]*x+p[a+5]*y+p[a+6]*z+p[a+7];
            float w=p[a+8]*x+p[a+9]*y+p[a+10]*z+p[a+11];
            // Leave the exact authored keys bit-identical, including contact frames.
            if(Math.abs(p[b+3]-u)+Math.abs(p[b+7]-v)+Math.abs(p[b+11]-w)<.000003f)return;
            p[b+3]=u;p[b+7]=v;p[b+11]=w;
        }
    }
    private final Joint[] joints;
    private static final Grip[] ALL={new Grip(0),new Grip(1),new Grip(2)};
    private Grip(int id){
        var rig=Rig.RIGS[id];
        var names=Arrays.asList(rig.name);
        var pin=rig.motions.get("idle")[0];
        var assembly=new ArrayList<Joint>();
        String[] parts=id==2?new String[]{
            "chest arm_r forearm_r hand_r shears blade_a tip_a",
            "shears blade_b tip_b",
            "chest arm_l forearm_l hand_l spool thread thread_tip doll_socket",
            "spool thread_start","hand_l beam_grip"
        }:new String[]{"body arm_r forearm_r hand_r wrist_r","body arm_l forearm_l hand_l wrist_l"};
        for(var part:parts){
            int prev=-1;
            for(var key:part.split(" ")){
                int i=names.indexOf(key)*12;
                if(i<0)throw new IllegalStateException(rig.slug+" is missing "+key);
                if(prev>=0)assembly.add(Joint.read(pin,prev,i));
                prev=i;
            }
        }
        joints=assembly.toArray(Joint[]::new);
    }
    static void align(int part,float[] pose){
        for(Joint joint:ALL[part].joints)joint.attach(pose);
    }
}
