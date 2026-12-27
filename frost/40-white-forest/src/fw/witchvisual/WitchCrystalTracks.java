package fw.witchvisual;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Shared, source-authored crystal tracks; server and client use exactly the same sampling. */
public final class WitchCrystalTracks {
    private static final String[] NAMES={"01_idle","02_walk","03_run","04_strafe","05_retreat","06_detect","07_hit","08_transition","09_death","10_ice_slash","11_needle_fan","12_frozen_roots","13_polar_dash","14_false_reflection","15_white_abyss","16_curse_of_silence","17_crystals_of_eternal_frost"};
    private record Clip(int ticks,float[][] mat){}
    private static final Map<Integer,Clip> CACHE=new HashMap<>();
    private static synchronized Clip load(int clip)throws IOException {
        var old=CACHE.get(clip);if(old!=null)return old;
        if(clip<1||clip>NAMES.length)throw new IOException("Invalid crystal clip "+clip);
        String path=NAMES[clip-1]+"_p2.bin.gz";
        var stream=WitchTracks.open(path);
        if(stream==null)throw new IOException("Missing "+path);
        try(var s=new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream),65536))){
            if(s.readInt()!=0x46574331)throw new IOException("Bad FWC1");
            s.readUTF();s.readInt();int t=s.readInt(),f=s.readInt(),n=s.readInt();float[][] mat=new float[3][];
            if(t<1||f!=t+1||n<1||n>50000)throw new IOException("Bad track header");
            for(int i=0;i<n;i++){String name=s.readUTF();s.readInt();int morph=s.readInt();int index=-1;
                for(int j=0;j<3;j++)if(name.equals("P2.crystal"+j+".geo"))index=j;
                if(index>=0){var a=new float[f*12];for(int j=0;j<a.length;j++)a[j]=s.readFloat();mat[index]=a;}else s.skipNBytes(48L*f);
                s.skipNBytes(4L*f*morph);
            }
            for(var a:mat)if(a==null)throw new IOException("Missing crystal in "+path);
            Clip c=new Clip(t,mat);CACHE.put(clip,c);return c;
        }
    }
    private static float frame(WitchMob m,int id,int ticks,float partial){float elapsed=m.frame(partial);if(id>5)return Math.min(ticks,elapsed);float f=id>=2?m.strideFrame(partial)%ticks:elapsed%ticks;return id==4&&m.strideSign()<0?ticks-f:f;}
    // Both sides use exactly the same interpolation as the reflective doubles.
    // Component lerp would flatten a solid while it turns. Keep the intentional
    // tiny scales in the hood tear and during the disappearing half of a dash.
    private static final class Rotation {
        final Matrix3f r=new Matrix3f();
        final Quaternionf from=new Quaternionf(),to=new Quaternionf();
        private boolean read(float[] m,int o,Quaternionf q){
            for(int i=o;i<o+3;i++){
                float len=m[i]*m[i]+m[i+4]*m[i+4]+m[i+8]*m[i+8];
                if(Math.abs(len-1)>.0004f)return false;
            }
            r.set(m[o],m[o+4],m[o+8],m[o+1],m[o+5],m[o+9],m[o+2],m[o+6],m[o+10]);
            q.setFromNormalized(r);
            return true;
        }
        void mix(float[] out,float[] x,int a,float[] y,int b,float t){
            if(t<=0){System.arraycopy(x,a,out,0,12);return;}
            if(t>=1){System.arraycopy(y,b,out,0,12);return;}
            if(!read(x,a,from)||!read(y,b,to)){
                for(int j=0;j<12;j++)out[j]=x[a+j]+(y[b+j]-x[a+j])*t;
                return;
            }
            from.nlerp(to,t).get(r);
            out[0]=r.m00();out[1]=r.m10();out[2]=r.m20();
            out[4]=r.m01();out[5]=r.m11();out[6]=r.m21();
            out[8]=r.m02();out[9]=r.m12();out[10]=r.m22();
            for(int j=3;j<12;j+=4)out[j]=x[a+j]+(y[b+j]-x[a+j])*t;
        }
    }
    private static final ThreadLocal<Rotation> ROTATION=ThreadLocal.withInitial(Rotation::new);
    private static float[] sample(Clip c,int id,int index,float f){
        f=Math.max(0,Math.min(c.ticks,f));int k=(int)f,next=Math.min(c.ticks,k+1);float u=f-k;var a=c.mat[index];float[] m=new float[12];
        ROTATION.get().mix(m,a,k*12,a,next*12,u);
        m[3]-=WitchStride.rootX(id,f,c.ticks);m[11]-=WitchStride.rootZ(id,f,c.ticks);return m;
    }
    static float[] matrix(int id,int index,float f,int old,float pf,float mix)throws IOException {
        float[] m=sample(load(id),id,index,f);
        if(mix>0) {
            float[] a=sample(load(old),old,index,pf);
            if(old==13&&pf>=WitchSpellGeometry.DASH_WARP)a[11]-=(float)WitchSpellGeometry.DASH_DISTANCE;
            ROTATION.get().mix(m,m,0,a,0,mix);
        }
        return m;
    }
    public record Pose(float[] matrix,Vec3 center,float yaw,float scale){}
    public static Pose pose(WitchMob owner,int index,float partial)throws IOException{
        int id=owner.clip();Clip c=load(id);float f=frame(owner,id,c.ticks,partial),pf=0;
        int old=owner.previousClip();
        float mix=owner.previousPhase()==2&&old>=1&&old<=17&&old!=9&&owner.previousEndFrame()>0?
            WitchStride.previousWeight(id,old,owner.frame(partial)):0;
        if(mix>0){
            Clip p=load(old);
            pf=old==1?owner.previousEndFrame()%p.ticks:
                old<=5?owner.previousStride()%p.ticks:Math.min(p.ticks,owner.previousEndFrame());
            if(old==4&&owner.previousSign()<0)pf=p.ticks-pf;
        }
        float[] m=matrix(id,index,f,old,pf,mix);
        boolean cast=owner.castLocked()&&id>=10&&id<=17;
        Vec3 origin=cast?owner.castOrigin():partial==0?owner.position():new Vec3(Mth.lerp(partial,owner.xo,owner.getX()),Mth.lerp(partial,owner.yo,owner.getY()),Mth.lerp(partial,owner.zo,owner.getZ()));
        float yaw=cast?owner.lockedYaw():partial==0?owner.getYRot():Mth.rotLerp(partial,owner.yRotO,owner.getYRot());
        if(mix>0)yaw-=Mth.wrapDegrees(yaw-owner.previousYaw())*mix;
        double a=Math.toRadians(yaw),co=Math.cos(a),si=Math.sin(a);
        Vec3 center=origin.add(co*m[3]-si*m[11],m[7],si*m[3]+co*m[11]);
        float scale=(float)Math.sqrt(Math.max(m[0]*m[0]+m[4]*m[4]+m[8]*m[8],Math.max(m[1]*m[1]+m[5]*m[5]+m[9]*m[9],m[2]*m[2]+m[6]*m[6]+m[10]*m[10])));
        return new Pose(m,center,yaw,scale);
    }
}
