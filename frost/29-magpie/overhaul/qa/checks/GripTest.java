package fw.theatre;

import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Independently measure rigid socket positions in each parent's local basis.
 * Includes key transitions where interpolation of absolute translations shortens the arms. */
public final class GripTest {
    private static Vec3 local(float[] p,int a,int b){
        double x=p[b+3]-p[a+3],y=p[b+7]-p[a+7],z=p[b+11]-p[a+11];
        return new Vec3(p[a]*x+p[a+4]*y+p[a+8]*z,p[a+1]*x+p[a+5]*y+p[a+9]*z,p[a+2]*x+p[a+6]*y+p[a+10]*z);
    }
    private record Probe(int a,int b,Vec3 v,String name){}
    private static void run(int part){
        var m=new ActorMotion(part);
        var names=Arrays.asList(m.rig.name);
        String[] links=part==2?new String[]{
                "chest arm_r forearm_r hand_r shears blade_a tip_a",
                "shears blade_b tip_b","chest arm_l forearm_l hand_l spool thread thread_tip doll_socket",
                "spool thread_start","hand_l beam_grip"}:
                new String[]{"body arm_r forearm_r hand_r wrist_r","body arm_l forearm_l hand_l wrist_l"};
        List<Probe> joints=new ArrayList<>();
        for(String chain:links){
            var parts=chain.split(" ");
            for(int i=1;i<parts.length;i++){
                int a=12*names.indexOf(parts[i-1]),b=12*names.indexOf(parts[i]);
                joints.add(new Probe(a,b,local(m.rig.motions.get("idle")[0],a,b),parts[i]));
            }
        }
        var moves=part==2?
            "idle:7 beam:28 dive:31:25 rise:17 beam:19 drop:16:16 stagger:26 chase:12 slash:20:14 chase:4 thrust:29:23 chase:5 backhand:22:16 recover:18 rise:17 beam:24 drop:16:16 stagger:22 defeat:37":
            "idle:7 tug:23 walk:22 attack:32:"+(part==0?18:23)+" walk:11 cut:28 idle:8 walk:14 attack:35:"+(part==0?18:23);
        int tick=0,samples=0;
        double worst=0,grip=0;
        String where="";
        for(String token:moves.split(" ")){
            var clip=token.split(":");
            int hit=clip.length==3?Integer.parseInt(clip[2]):-1;
            for(int j=0;j<Integer.parseInt(clip[1]);j++,tick++){
                int flags=hit<0?0:j<hit?2:j==hit?4:0;
                if(clip[0].equals("dive"))flags|=128;
                if(clip[0].equals("stagger")&&j<21)flags|=StageCues.CUT_LOOK|StageCues.ANGRY;
                var point=new Vec3(0,0,tick*.193);
                for(int f=0;f<10;f++){
                    m.sample(tick+f*.1,point,(float)(167*Math.sin(tick*.09)),clip[0],j,hit,flags,86+j,142+j);
                    for(var q:joints){
                        double distance=q.v.distanceTo(local(m.pose,q.a,q.b));
                        if(!Double.isFinite(distance))throw new AssertionError("nonfinite joint");
                        if(distance>worst){worst=distance;where=clip[0]+" "+j+"."+f+" "+q.name;}
                        if(q.name.equals("shears")||q.name.equals("spool"))grip=Math.max(distance,grip);
                        samples++;
                    }
                }
            }
        }
        System.out.printf(Locale.ROOT,"GRIP %s steps=%d anchors=%d error=%.8f tool=%.8f peak=%s%n",m.rig.slug,tick,samples,worst,grip,where);
        if(worst>.000015)throw new AssertionError("detached "+where);
    }
    public static void main(String[] args){for(int part=0;part<3;part++)run(part);}
}
