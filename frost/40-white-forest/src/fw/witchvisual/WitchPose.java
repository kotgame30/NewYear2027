package fw.witchvisual;

import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import fw.witchvisual.WitchBank.Clip;
import fw.witchvisual.WitchBank.Instance;

/**
 * FWC1 records world matrices. Blending their nine coefficients shrinks a
 * rotating rigid object, and interpolating two joint positions independently
 * cuts the corner at every elbow. Reconstruct the rigid part of the authored
 * hierarchy on load. Morph shapes, fades and effects keep their own scale.
 */
final class WitchPose {
    private final Matrix3f r = new Matrix3f();
    private final Quaternionf q0 = new Quaternionf(), q1 = new Quaternionf();
    private final float[] old = new float[12];
    private int k,n,pk,pn;
    private float u,pu,rx,rz,px,pz,mix;
    private Clip source;
    private float turn=0,tilt=0,sy,cy,sx,cx;

    void reaction(float time,boolean shoulders,int sign) {
        turn=tilt=0;
        if(time<0 || time>=9)return;
        float u=time/9;
        float pulse=(float)(Math.sin(Math.PI*u)*Math.exp(-2.2*u)*2);
        turn=shoulders?sign*.085f*pulse:0;
        tilt=(shoulders?-.088f:-.046f)*pulse;
        sy=(float)Math.sin(turn);cy=(float)Math.cos(turn);
        sx=(float)Math.sin(tilt);cx=(float)Math.cos(tilt);
    }

    private void respond(Instance x,float[] m) {
        // Block-local, before parent reattachment. The grip and staff move
        // together. During a spell the hands and telegraph stay untouched.
        if(x.upper && turn!=0)for(int j=0;j<4;j++) {
            float a=m[j],b=m[j+8];m[j]=a*cy+b*sy;m[j+8]=-a*sy+b*cy;
        }
        if(x.head && tilt!=0)for(int j=0;j<4;j++) {
            float pivot=j==3?2.45f:0;
            float a=m[j+4]-pivot,b=m[j+8];
            m[j+4]=a*cx-b*sx+pivot;m[j+8]=a*sx+b*cx;
        }
    }

    private static String parent(String b) {
        return switch (b) {
            case "torso", "body_pelvis", "body_left_thigh", "body_right_thigh",
                 "left_leg", "right_leg" -> "";
            case "left_boot", "body_left_knee" -> "left_leg";
            case "right_boot", "body_right_knee" -> "right_leg";
            case "body_torso", "staff_shoulder", "free_shoulder", "bone_charm",
                 "inner_coat","left_vial","right_vial","collar_L","collar_R","head" -> "torso";
            case "body_free_shoulder", "free_drape", "free_elbow" -> "free_shoulder";
            case "body_staff_shoulder", "staff_elbow" -> "staff_shoulder";
            case "body_staff_elbow", "staff_hand","staff_drape" -> "staff_elbow";
            case "body_free_elbow", "free_hand" -> "free_elbow";
            case "thumb" -> "free_hand";
            case "staff" -> "staff_hand";
            case "staff_lantern" -> "staff";
            case "mask","hood","transition_hood","tucked_hair_cap","body_neck" -> "head";
            default -> {
                if (b.startsWith("finger")) {
                    int i=b.charAt(b.length()-1)-'0';
                    yield i==0?"free_hand":b.substring(0,b.length()-1)+(i-1);
                }
                if (b.startsWith("finehair_")||b.startsWith("temple_lock_")||b.startsWith("scalp_lock_")) {
                    int j=b.lastIndexOf("_s");
                    if (j>=0 && j==b.length()-3) {
                        int i=b.charAt(j+2)-'0';
                        if(i>0)yield b.substring(0,j+2)+(i-1);
                    }
                    yield "head";
                }
                if (b.startsWith("front_")||b.startsWith("long_mantle_")||b.startsWith("secondary_mantle_")||
                    b.startsWith("outer_mid_")||b.startsWith("shoulder_cape_")||b.startsWith("flare_")) yield "torso";
                yield null;
            }
        };
    }

    static void link(Instance x, Map<String,Instance> nodes) {
        if(!x.name.endsWith(".geo"))return;
        int split=x.name.lastIndexOf('.',x.name.length()-5)+1;
        String bone=x.name.substring(split,x.name.length()-4), parent=parent(bone);
        if(parent==null)return;
        x.actor=true;
        x.free=bone.startsWith("free_")||bone.startsWith("body_free_")||bone.startsWith("finger")||bone.equals("thumb");
        x.upper=!(bone.startsWith("body_left_")||bone.startsWith("body_right_")||
            bone.startsWith("left_b")||bone.startsWith("right_b")||
            bone.endsWith("_leg")||bone.equals("body_pelvis"));
        x.head=bone.equals("head")||parent.equals("head")||bone.startsWith("finehair_")||bone.startsWith("temple_lock_");
        String prefix=x.name.substring(0,split);
        x.alternate=(prefix.startsWith("P1.")?"P2.":"P1.")+prefix.substring(3)+
            (bone.equals("transition_hood")?"hood":bone.equals("hood")?"transition_hood":bone)+".geo";
        if(parent.isEmpty())return;
        Instance p=nodes.get(prefix+parent+".geo");
        if(p==null||p==x)return;
        // The wrist rolls off-axis in the second wave and yields during hit
        // recovery. A few flexible keys must not unlink the whole clip.
        if(bone.equals("free_hand")||bone.equals("staff_hand")){
            x.parent=p;
            x.socket=new float[x.mat.length/4];
            for(int i=0;i<x.mat.length;i+=12){
                float[] a=p.mat,b=x.mat;
                float dx=b[i+3]-a[i+3],dy=b[i+7]-a[i+7],dz=b[i+11]-a[i+11];
                for(int j=0;j<3;j++)
                    x.socket[i/4+j]=dx*a[i+j]+dy*a[i+4+j]+dz*a[i+8+j];
            }
            x.ax=x.socket[0];x.ay=x.socket[1];x.az=x.socket[2];
            return;
        }
        // Only reattach pivots that are rigid in the source clip. E.g. the
        // staff in death must separate from the hand, never from its lantern.
        boolean found=false;
        for(int i=0;i<x.mat.length;i+=12) {
            float[] a=p.mat,b=x.mat;
            if(!unit(a,i)||!unit(b,i)) continue;
            float dx=b[i+3]-a[i+3],dy=b[i+7]-a[i+7],dz=b[i+11]-a[i+11];
            float vx=dx*a[i]+dy*a[i+4]+dz*a[i+8],vy=dx*a[i+1]+dy*a[i+5]+dz*a[i+9],
                  vz=dx*a[i+2]+dy*a[i+6]+dz*a[i+10];
            if (!found) {x.ax=vx;x.ay=vy;x.az=vz;found=true;}
            // The authored swipe compresses the upper arm by up to 0.0063 of
            // a block. Use its bind length so interrupted swings stay hinged.
            else if(sq(vx-x.ax)+sq(vy-x.ay)+sq(vz-x.az)>
                    (bone.equals("free_elbow")||bone.equals("free_hand")?.000049f:.000016f)) {
                // In the death clip the staff falls away AFTER the fingers open.
                // Keep it in the palm through the last attached key, including a
                // death interrupted from a completely different pose or bearing.
                if(bone.equals("staff")&&i>=24) {
                    x.parent=p;
                    x.attachedThrough=i/12-1;
                }
                return;
            }
        }
        if(found)x.parent=p;
    }

    private static float sq(float x){return x*x;}
    private static boolean unit(float[] a,int i) {
        for(int j=i;j<i+3;j++)if(Math.abs(sq(a[j])+sq(a[j+4])+sq(a[j+8])-1)>.0004f)return false;
        return true;
    }
    private final WitchArm.Blend arms=new WitchArm.Blend();
    private final float[] turnSample=new float[12];
    void localRotation(Instance x,boolean previous,Quaternionf out) {
        sample(x.mat,12*(previous?pk:k),x.mat,12*(previous?pn:n),previous?pu:u,turnSample,true);
        rotation(turnSample,0,out);
    }
    Quaternionf rotation(float[] a,int i,Quaternionf out) {
        r.set(a[i],a[i+4],a[i+8],a[i+1],a[i+5],a[i+9],a[i+2],a[i+6],a[i+10]);
        return out.setFromNormalized(r);
    }
    private void sample(float[] a,int i,float[] b,int j,float t,float[] result,boolean actor) {
        if(t<=0||a==b&&i==j) { System.arraycopy(a,i,result,0,12);return; }
        if(t>=1) { System.arraycopy(b,j,result,0,12);return; }
        if(actor&&unit(a,i)&&unit(b,j)) {
            rotation(a,i,q0);
            rotation(b,j,q1);
            // JOML uses the shortest quaternion arc, even across a wrap at 180 degrees.
            q0.nlerp(q1,t).get(r);
            result[0]=r.m00();result[1]=r.m10();result[2]=r.m20();
            result[4]=r.m01();result[5]=r.m11();result[6]=r.m21();
            result[8]=r.m02();result[9]=r.m12();result[10]=r.m22();
            for(int d=3;d<12;d+=4)result[d]=a[i+d]+(b[j+d]-a[i+d])*t;
        } else for(int d=0;d<12;d++)result[d]=a[i+d]+(b[j+d]-a[i+d])*t;
    }

    void begin(Clip c,int k,int n,float u,float rx,float rz,Clip prev,int pk,int pn,float pu,float px,float pz,float mix) {
        this.k=k;this.n=n;this.u=u;this.rx=rx;this.rz=rz;source=prev;
        this.pk=pk;this.pn=pn;this.pu=pu;this.px=px;this.pz=pz;this.mix=mix;
        arms.prepareFall(c,prev,mix,this);
    }

    static void socket(Instance x,int k,int n,float u,org.joml.Vector3f out) {
        if(x.socket==null){out.set(x.ax,x.ay,x.az);return;}
        var a=x.socket;
        k*=3;n*=3;
        out.set(a[k]+u*(a[n]-a[k]),a[k+1]+u*(a[n+1]-a[k+1]),a[k+2]+u*(a[n+2]-a[k+2]));
    }

    boolean solve(Instance x) {
        if(x.solved)return x.visible;
        x.solved=true;
        if(x.arm!=null)x.arm.reset();
        Instance prior=null;
        if(source!=null && mix>0 && x.actor) {
            prior=source.byName.get(x.name);
            if(prior==null)prior=source.byName.get(x.alternate);
        }
        float[] dst=x.tmp;
        sample(x.mat,12*k,x.mat,12*n,u,dst,x.actor);
        if(x.actor) {dst[3]-=rx;dst[11]-=rz;}
        if(prior!=null) {
            sample(prior.mat,12*pk,prior.mat,12*pn,pu,old,true);
            old[3]-=px;old[11]-=pz;
            // Do not fade the next action from the vanished mid-dash silhouette.
            if(unit(old,0)&&unit(dst,0)){
                arms.fixUpper(x,prior,mix,old,this);
                if(x.arm!=null&&x.name.endsWith(".free_elbow.geo")&&x.parent!=null&&prior.parent!=null)
                    arms.elbow(x,prior,mix,old,this);
                else sample(dst,0,old,0,mix,dst,true);
            }
            else prior=null;
        }
        if(x.free&&prior!=null)arms.fallArc(dst,this);
        if(x.actor&&(turn!=0||tilt!=0))respond(x,dst);
        if(x.parent!=null && k+u<=x.attachedThrough && solve(x.parent) && unit(dst,0) && unit(x.parent.tmp,0)) {
            float[] p=x.parent.tmp;
            float ax=x.ax,ay=x.ay,az=x.az;
            if(x.socket!=null){
                var anchor=arms.point;
                socket(x,k,n,u,anchor);
                ax=anchor.x;ay=anchor.y;az=anchor.z;
            }
            if(prior!=null&&prior.parent!=null) {
                var v=arms.point;
                socket(prior,pk,pn,pu,v);
                if(x.parent.arm!=null)x.parent.arm.basis.transformInverse(v);
                ax+=(v.x-ax)*mix;ay+=(v.y-ay)*mix;az+=(v.z-az)*mix;
            }
            if(prior==null||prior.parent!=null)for(int j=0;j<12;j+=4)
                dst[j+3]=p[j]*ax+p[j+1]*ay+p[j+2]*az+p[j+3];
        }
        x.visible=x.finish(k,n,u,prior,pk,pn,pu,mix);
        return x.visible;
    }
}
