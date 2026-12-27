package fw.witchvisual;

import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import fw.witchvisual.WitchBank.Instance;

/**
 * The two authored rigs use different bind directions for the free forearm
 * and digits. Straight interpolation of their local pivot offsets can fold
 * the hand back inside the sleeve during an interruption.
 */
final class WitchArm {
    private static final int UPPER=1, LOWER=2, PALM=3, DIGIT=4;
    final int kind;
    final Vector3f axis;
    final float length;
    final Quaternionf basis=new Quaternionf();
    float ratio=1;

    private WitchArm(int kind,Instance tip) {
        this.kind=kind;
        axis=tip==null?new Vector3f():new Vector3f(tip.ax,tip.ay,tip.az);
        length=axis.length();
        if(length>.0001f)axis.div(length);
    }
    static void link(Instance x,Map<String,Instance> nodes) {
        if(!x.actor)return;
        int split=x.name.lastIndexOf('.',x.name.length()-5)+1;
        String bone=x.name.substring(split,x.name.length()-4),prefix=x.name.substring(0,split);
        if(bone.equals("free_shoulder")||bone.equals("free_drape"))
            x.arm=new WitchArm(UPPER,nodes.get(prefix+"free_elbow.geo"));
        else if(bone.equals("free_elbow"))
            x.arm=new WitchArm(LOWER,nodes.get(prefix+"free_hand.geo"));
        else if(bone.equals("free_hand"))
            x.arm=new WitchArm(PALM,null);
        else if(bone.startsWith("finger")) {
            int i=bone.charAt(bone.length()-1)-'0';
            String next=bone.substring(0,bone.length()-1)+Math.min(2,i+1);
            x.arm=new WitchArm(DIGIT,nodes.get(prefix+next+".geo"));
        }
    }

    private Quaternionf alignment(WitchArm from,Quaternionf q) {
        if(kind==PALM) return q.rotationZ(-(float)Math.PI*.5f);
        if(length>.0001f&&from.length>.0001f)return q.rotationTo(axis,from.axis);
        return q.identity();
    }
    void reset(){ratio=1;basis.identity();}

    // Match the source world direction using the receiving mesh's local axis.
    // The length remains between the two authored lengths over the entire transition.
    void changeBasis(WitchArm from,float blend,Quaternionf prev) {
        prev.mul(alignment(from,basis));
        if(length>.0001f&&from.length>.0001f)ratio=1+blend*(from.length/length-1);
    }
    static final class Blend {
        final Vector3f a=new Vector3f(), b=new Vector3f(), blended=new Vector3f(),point=new Vector3f();
        final Quaternionf before=new Quaternionf(),after=new Quaternionf(),from=new Quaternionf(),to=new Quaternionf(),
                          align=new Quaternionf(),correction=new Quaternionf();
        final Matrix3f r=new Matrix3f();
        final Quaternionf fallDelta=new Quaternionf();
        private boolean falling;
        // A wide, interrupted windup can have over 80 degrees of torso turn.
        // Release the shoulder in the rib cage's frame. Apply the same change
        // to the sleeve, lower arm and digits before reattaching their pivots.
        void prepareFall(WitchBank.Clip c,WitchBank.Clip prev,float mix,WitchPose pose){
            falling=false;
            if(mix<=0||mix>=1||prev==null||!c.name.startsWith("09_")||c.phase!=prev.phase)return;
            // Only ground casts share the high, crossed windup. A swipe or
            // dash already opens the arm away from the torso on its own.
            if(!prev.name.startsWith("12_")&&!prev.name.startsWith("15_"))return;
            String prefix=c.phase==1?"P1.":"P2.";
            var upper=c.byName.get(prefix+"free_shoulder.geo");
            var old=prev.byName.get(prefix+"free_shoulder.geo");
            if(upper==null||old==null)return;
            pose.localRotation(c.byName.get(prefix+"torso.geo"),false,after);
            pose.localRotation(prev.byName.get(prefix+"torso.geo"),true,before);
            pose.localRotation(upper,false,to);
            pose.localRotation(old,true,from);
            // parent(t) * local(t) * inverse(world(t))
            correction.set(to).nlerp(from,mix).conjugate();
            to.premul(align.set(after).conjugate());
            from.premul(align.set(before).conjugate());
            // Peel the sleeve forward of the long mantle while lowering the
            // elbow. Ease both ends to zero. A neutral torso has no added arc.
            float opening=Math.min(1,Math.max(0,(1-Math.abs(after.dot(before)))*5f));
            float arc=4*mix*(1-mix)*opening;
            fallDelta.set(after).nlerp(before,mix)
                    .rotateY(-.57f*arc).rotateZ(-.17f*arc)
                    .mul(to.nlerp(from,mix)).mul(correction).normalize();
            falling=true;
        }
        void fallArc(float[] dst,WitchPose pose){
            if(!falling)return;
            write(dst,pose.rotation(dst,0,align).premul(fallDelta).normalize());
        }
        void write(float[] m,Quaternionf q) {
            q.get(r);
            m[0]=r.m00();m[1]=r.m10();m[2]=r.m20();
            m[4]=r.m01();m[5]=r.m11();m[6]=r.m21();
            m[8]=r.m02();m[9]=r.m12();m[10]=r.m22();
        }
        void fixUpper(Instance x,Instance old,float blend,float[] prev,WitchPose pose) {
            if(x.arm==null||old.arm==null||x.name.charAt(1)==old.name.charAt(1))return;
            pose.rotation(prev,0,from);
            x.arm.changeBasis(old.arm,blend,from);
            write(prev,from);
        }
        // Blend the bend in shoulder space, keeping the wrist outside the arm.
        // This only runs during a state change. Exact keys are left intact.
        void elbow(Instance x,Instance old,float t,float[] prev,WitchPose pose) {
            if(x.arm==null||x.arm.kind!=LOWER||x.parent==null||old.parent==null)return;
            var arm=x.arm;
            var shoulder=x.parent.arm;
            if(shoulder==null||old.parent.arm==null||arm.length<.0001f)return;
            pose.localRotation(x.parent,false,after);
            pose.localRotation(old.parent,true,before);
            if(x.name.charAt(1)!=old.name.charAt(1))before.mul(shoulder.alignment(old.parent.arm,align));
            pose.rotation(x.tmp,0,to);
            pose.rotation(prev,0,from);
            to.premul(align.set(after).conjugate());
            from.premul(align.set(before).conjugate());
            from.transform(arm.axis,a);
            to.transform(arm.axis,b);
            // Open the joint on the way out of a deeply bent cast. Avoid relying
            // on which of two equally short wrist rolls a quaternion happens to pick.
            float spread=1-Math.max(-1,Math.min(1,a.dot(b)));
            float relax=.19f*Math.max(0,Math.min(1,-2*(a.dot(shoulder.axis)+b.dot(shoulder.axis))));
            blended.set(b).lerp(a,t).fma((1.15f*spread+relax)*t*(1-t),shoulder.axis);
            if(blended.lengthSquared()<1e-8f)blended.set(shoulder.axis);
            blended.normalize();
            to.nlerp(from,t).transform(arm.axis,point);
            correction.rotationTo(point,blended).mul(to);
            after.nlerp(before,t).mul(correction).normalize();
            write(x.tmp,after);
        }
    }

    // Only the four-and-a-half tick change of bind proportions requires this step.
    // Preserve the cross section, move the end of each solid with its own joint
    // and transform its normals by the inverse scale. Never accumulate deltas.
    void fit(float[] m,float[] p,float[] n){
        if(ratio==1)return;
        float ax=m[0]*axis.x+m[1]*axis.y+m[2]*axis.z;
        float ay=m[4]*axis.x+m[5]*axis.y+m[6]*axis.z;
        float az=m[8]*axis.x+m[9]*axis.y+m[10]*axis.z;
        float l=ratio-1,nl=1/ratio-1;
        for(int i=0;i<p.length;i+=3) {
            float h=((p[i]-m[3])*ax+(p[i+1]-m[7])*ay+(p[i+2]-m[11])*az)*l;
            p[i]+=h*ax;p[i+1]+=h*ay;p[i+2]+=h*az;
            float b=(n[i]*ax+n[i+1]*ay+n[i+2]*az)*nl;
            float x=n[i]+b*ax,y=n[i+1]+b*ay,z=n[i+2]+b*az;
            float len=(float)Math.sqrt(x*x+y*y+z*z);
            if(len>1e-7f){n[i]=x/len;n[i+1]=y/len;n[i+2]=z/len;}
        }
    }
}
