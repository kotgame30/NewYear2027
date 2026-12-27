package fw.rimewild;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Common-space evaluation. +Z points along yaw 0. No second application of root motion. */
final class Rig {
    private static final Map<Kin,Rig> BANK=new ConcurrentHashMap<>();
    static Rig of(Kin k){return BANK.computeIfAbsent(k,Rig::new);}
    static DataInputStream read(String name) throws IOException {
        var stream=Rig.class.getResourceAsStream("/assets/rimewild/"+name+".gz");
        if(stream==null)throw new FileNotFoundException(name);
        return new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)));
    }
    record Bone(String name,int parent,float x,float y,float z,int lostBit){}
    record Plug(int bone,float x,float y,float z){}
    final Kin kin;
    final Bone[] bones;
    final int stride;
    final Map<String,Plug> sockets=new HashMap<>();
    final Map<String,float[]> keys=new HashMap<>();
    Rig(Kin k){
        kin=k;
        try(var in=read("rig/"+k.id)){
            if(in.readInt()!=0x52494d45 || in.readUnsignedShort()!=4)throw new IOException("Rig version");
            bones=new Bone[in.readUnsignedShort()];stride=bones.length*8;
            for(int i=0;i<bones.length;i++){
                String name=in.readUTF();int parent=in.readShort();
                if(parent>=i)throw new IOException("Hierarchy order "+name);
                int mask=switch(name){
                    case "RackL","Shard0"->1;
                    case "RackR","Shard1"->2;
                    case "Shard2"->4;
                    default->parent<0?0:bones[parent].lostBit;
                };
                bones[i]=new Bone(name,parent,in.readFloat(),in.readFloat(),in.readFloat(),mask);
            }
            for(int i=in.readUnsignedShort();i>0;i--)
                sockets.put(in.readUTF(),new Plug(in.readShort(),in.readFloat(),in.readFloat(),in.readFloat()));
            for(int i=in.readUnsignedShort();i>0;i--){
                String id=in.readUTF();int n=in.readUnsignedShort();
                if(n!=k.get(id).ticks()*2+1&&n!=k.get(id).ticks()*8+1)throw new IOException(id);
                float[] samples=new float[n*stride];for(int j=0;j<samples.length;j++)samples[j]=in.readFloat();
                keys.put(id,samples);
            }
            if(in.read()!=-1||!keys.keySet().equals(k.book.keySet()))throw new IOException(k.id);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static float ease(float t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    static float owl(String act,float age){
        return switch(act){
            case "lift" -> -.68f*ease((age-1)/8);
            case "land" -> -.68f*(1-ease((age-13)/9));
            case "death","perch" -> 0;
            default -> -.68f;
        };
    }
    static final class Pose{
        final Rig rig;
        final Matrix4f[] matrix;
        final float[] local,prev;
        final Quaternionf q=new Quaternionf();
        final Vector3f point=new Vector3f();
        String last;
        int transition;
        float oldHeight,height;
        Pose(Kin k){
            rig=of(k); matrix=new Matrix4f[rig.bones.length];
            Arrays.setAll(matrix,i->new Matrix4f());
            local=new float[rig.stride];prev=new float[rig.stride];
        }
        static void interp(float[] out,int o,float[] a,int i,float[] b,int j,float f){
            float g=1-f;
            out[o]=a[i]*g+b[j]*f;
            out[o+1]=a[i+1]*g+b[j+1]*f;
            out[o+2]=a[i+2]*g+b[j+2]*f;
            out[o+7]=a[i+7]*g+b[j+7]*f;
            if(a[i+3]*b[j+3]+a[i+4]*b[j+4]+a[i+5]*b[j+5]+a[i+6]*b[j+6]<0)f=-f;
            float x=g*a[i+3]+f*b[j+3],y=g*a[i+4]+f*b[j+4],z=g*a[i+5]+f*b[j+5],w=g*a[i+6]+f*b[j+6];
            float r=(float)(1./Math.sqrt(x*x+y*y+z*z+w*w));
            out[o+3]=x*r;out[o+4]=y*r;out[o+5]=z*r;out[o+6]=w*r;
        }
        void sample(String id,float time,int stamp,float elapsed){
            var action=rig.kin.get(id);
            if(action==null)throw new IllegalArgumentException(id);
            float blend=ease(elapsed/(action.loop()?3.7f:2.55f));
            if(!id.equals(last)||stamp!=transition){
                if(last!=null && blend<1){
                    System.arraycopy(local,0,prev,0,rig.stride);
                    oldHeight=height;
                }else prev[6]=Float.NaN;
                last=id;transition=stamp;
            }
            if(Float.isNaN(prev[6]))blend=1;
            floatframe(action,time,blend);
        }
        void exact(String name,float time){floatframe(rig.kin.get(name),time,1);}
        void floatframe(Score.Act action,float time,float blend){
            float t=Math.max(0,time);
            if(action.loop())t%=action.ticks();
            float[] values=rig.keys.get(action.name());
            int end=values.length/rig.stride-1;
            float frame=Math.min(t,action.ticks())*(end/action.ticks());
            int k=Math.min((int)frame,end-1);float f=frame-k;
            height=rig.kin==Kin.SNOWOWL?owl(action.name(),t):0;
            if(blend<1)height=oldHeight+(height-oldHeight)*blend;
            for(int i=0,o=0;i<matrix.length;i++,o+=8){
                int j=k*rig.stride+o;
                interp(local,o,values,j,values,j+rig.stride,f);
                if(blend<1)interp(local,o,prev,o,local,o,blend);
                Bone b=rig.bones[i];Matrix4f m=matrix[i];
                if(b.parent<0)m.translation(0,height,0);else m.set(matrix[b.parent]);
                m.translate(b.x+local[o],b.y+local[o+1],b.z+local[o+2]);
                m.rotate(q.set(local[o+3],local[o+4],local[o+5],local[o+6]));
                m.scale(local[o+7]);
            }
        }
        Vec3 get(String socket){
            var plug=rig.sockets.get(socket);
            if(plug==null)throw new IllegalArgumentException(socket);
            matrix[plug.bone].transformPosition(point.set(plug.x,plug.y,plug.z));
            return new Vec3(point.x,point.y,point.z);
        }
        Vec3 world(String socket,Vec3 base,float yaw){
            return base.add(get(socket).yRot(-yaw*((float)Math.PI/180)));
        }
    }
}
