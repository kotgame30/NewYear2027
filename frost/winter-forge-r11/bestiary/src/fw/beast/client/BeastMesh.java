package fw.beast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fw.beast.Bestiary;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Quaternionf;

import java.io.*;
import java.util.*;

/** FWM1 art and FBC1 action tracks. All models and keyframes are immutable
 * after resource preparation. No JSON or file I/O on the renderer thread. */
final class BeastMesh {
    static final int STRIDE=10;
    static final float RAD=(float)(Math.PI/180);
    final String id;
    final ResourceLocation texture;
    final Bone[] bones;
    final Map<String,Integer> byName=new HashMap<>();
    final Map<String,Clip> clips=new LinkedHashMap<>();
    final int[] hideOnThrow;
    final boolean alpha;
    final int bank,bud,ring,head;
    private static void require(boolean valid,String message)throws IOException{
        if(!valid)throw new IOException(message);
    }
    private static DataInputStream open(ResourceManager manager,String path)throws IOException{
        return new DataInputStream(new BufferedInputStream(manager.open(Bestiary.id(path)),65536));
    }
    BeastMesh(ResourceManager manager,String species)throws IOException{
        id=species;
        texture=Bestiary.id("textures/entity/"+species+".png");
        require(manager.getResource(texture).isPresent(),"Missing texture "+texture);
        try(var in=open(manager,"rig/"+id+".bin")){
            require(in.readInt()==0x46574d31,"Expected FWM1");
            int count=in.readUnsignedShort(),size=in.readUnsignedShort();
            require(count>0&&count<=512&&size>0,"Invalid rig header");
            bones=new Bone[count];
            int total=0;
            for(int i=0;i<count;i++){
                String name=in.readUTF();
                int parent=in.readShort();
                require((i==0?parent==-1:parent>=0&&parent<i)&&byName.put(name,i)==null,"Invalid joint "+name);
                // The authored rest data is superseded by absolute local keys.
                in.skipNBytes(24);
                int n=in.readUnsignedShort();
                require((total+=n)<=100000,"Mesh too large");
                var solid=new ArrayList<Face>();
                var glass=new ArrayList<Face>();
                for(int f=0;f<n;f++){
                    var face=new Face(in,size);
                    (face.alpha==255?solid:glass).add(face);
                }
                bones[i]=new Bone(i,parent,solid.toArray(Face[]::new),glass.toArray(Face[]::new));
                if(parent>=0)bones[parent].children.add(bones[i]);
            }
            require(in.read()==-1,"Trailing geometry");
        }
        for(int i=bones.length-1;i>=1;i--){
            Bone b=bones[i];
            bones[b.parent].passes|=b.passes;
        }
        alpha=(bones[0].passes&2)!=0;
        bank=index("bank");bud=index("bud_0");head=index("head");ring=index("ring");
        hideOnThrow=byName.entrySet().stream().filter(e->e.getKey().startsWith("spark_")||
            e.getKey().startsWith("flash_")||e.getKey().equals("ball")).mapToInt(Map.Entry::getValue).toArray();
        try(var in=open(manager,"tracks/"+id+".bin")){
            require(in.readInt()==0x46424331&&in.readUnsignedShort()==bones.length,"Expected matching FBC1");
            int[] slots=new int[bones.length];
            BitSet seen=new BitSet();
            for(int i=0;i<slots.length;i++){
                int index=index(in.readUTF());
                require(index>=0&&!seen.get(index),"Invalid track mapping");
                seen.set(index);slots[i]=STRIDE*index;
            }
            int count=in.readUnsignedShort();
            require(count>0&&count<=128,"Invalid clip count");
            int bytes=0;
            var q=new Quaternionf();
            for(int i=0;i<count;i++){
                String name=in.readUTF();
                float fps=in.readFloat();
                boolean loop=in.readBoolean();
                int length=in.readUnsignedShort();
                require(fps>0&&fps<=240&&length>=2&&length<=4096,"Invalid action "+name);
                int stride=STRIDE*bones.length;
                require((bytes+=length*stride*4)<=64*1024*1024,"Animation file too large");
                float[] keys=new float[length*stride];
                for(int frame=0;frame<length;frame++){
                    for(int offset:slots){
                        int d=frame*stride+offset;
                        keys[d]=in.readFloat();keys[d+1]=in.readFloat();keys[d+2]=in.readFloat();
                        float x=in.readFloat(),y=in.readFloat(),z=in.readFloat();
                        q.rotationZYX(z*RAD,y*RAD,x*RAD);
                        keys[d+3]=q.x;keys[d+4]=q.y;keys[d+5]=q.z;keys[d+6]=q.w;
                        keys[d+7]=in.readFloat();keys[d+8]=in.readFloat();keys[d+9]=in.readFloat();
                    }
                }
                for(float value:keys)require(Float.isFinite(value),"Nonfinite track");
                require(clips.put(name,new Clip(name,loop,length,stride,fps/20,keys))==null,"Duplicate clip");
            }
            require(in.read()==-1,"Trailing animation data");
        }
    }
    int index(String name){return byName.getOrDefault(name,-1);}
    record Clip(String name,boolean loop,int length,int stride,float rate,float[] keys){
        float duration(){return (length-1)/rate;}
        void sample(float time,float[] result){
            float frame=Math.clamp(time,0f,1f)*(length-1);
            int i=Math.min(length-2,(int)frame);
            mix(keys,stride*i,keys,stride*(i+1),frame-i,result);
        }
    }

    /** Shortest-path normalized quaternion interpolation. Neighbouring keys
     * are 1/30 s apart. This also handles seams at +/-180 degrees. */
    static void mix(float[] first,int a,float[] next,int b,float f,float[] result){
        final float m=1-f;
        for(int i=0;i<result.length;i+=STRIDE,a+=STRIDE,b+=STRIDE){
            float x=first[a+3],y=first[a+4],z=first[a+5],w=first[a+6];
            float dot=x*next[b+3]+y*next[b+4]+z*next[b+5]+w*next[b+6];
            float v=dot>=0?f:-f;
            x=m*x+v*next[b+3];y=m*y+v*next[b+4];z=m*z+v*next[b+5];w=m*w+v*next[b+6];
            float inv=(float)(1./Math.sqrt(x*x+y*y+z*z+w*w));
            result[i+3]=x*inv;result[i+4]=y*inv;result[i+5]=z*inv;result[i+6]=w*inv;
            for(int j=0;j<3;j++){
                result[i+j]=m*first[a+j]+f*next[b+j];
                result[i+7+j]=m*first[a+7+j]+f*next[b+7+j];
            }
        }
    }

    static final class Face {
        final float[] pos=new float[12];
        final float nx,ny,nz,u,v,s,t;
        final int glow,alpha,floor;
        final float detail;
        Face(DataInputStream d,int pixels)throws IOException{
            nx=d.readByte()/127f;ny=d.readByte()/127f;nz=d.readByte()/127f;
            glow=d.readUnsignedByte();alpha=d.readUnsignedByte();floor=(glow*240/255)&240;
            int x=d.readUnsignedShort(),y=d.readUnsignedShort(),w=d.readUnsignedShort(),h=d.readUnsignedShort();
            u=(x+.08f)/pixels;v=(y+.08f)/pixels;s=(x+w-.08f)/pixels;t=(y+h-.08f)/pixels;
            for(int i=0;i<pos.length;i++)pos[i]=d.readFloat();
            // UV density varies between atlases. Cull details by projected
            // area, keeping longer silhouettes and luminous points visible.
            float a=edge(3),b=edge(9);
            detail=(float)Math.sqrt(a*b)*(glow>0?2:1)+.022f*Math.max(a,b);
        }
        private float edge(int i){
            float x=pos[i]-pos[0],y=pos[i+1]-pos[1],z=pos[i+2]-pos[2];
            return x*x+y*y+z*z;
        }
        void vertex(VertexConsumer b,PoseStack.Pose matrix,int i,float x,float y,int pigment,int overlay,int light){
            var out=b.addVertex(matrix,pos[i],pos[i+1],pos[i+2]).setColor(pigment).setUv(x,y)
                .setOverlay(overlay).setLight(light);
            if(glow==255)out.setNormal(0f,1f,0f);
            else out.setNormal(matrix,nx,ny,nz);
        }
        void draw(VertexConsumer b,PoseStack.Pose matrix,int light,int overlay,int rgb){
            int pigment=(alpha<<24)|rgb;
            if(glow>0)light=Math.max(floor,light&0xffff)|(Math.max(floor,light>>>16)<<16);
            vertex(b,matrix,0,u,v,pigment,overlay,light);vertex(b,matrix,3,s,v,pigment,overlay,light);
            vertex(b,matrix,6,s,t,pigment,overlay,light);vertex(b,matrix,9,u,t,pigment,overlay,light);
        }
    }
    static final class Bone {
        final int offset,parent;
        final Face[] solid,glass;
        final ArrayList<Bone> children=new ArrayList<>();
        int passes;
        Bone(int index,int parent,Face[] solid,Face[] glass){
            offset=index*STRIDE;this.parent=parent;this.solid=solid;this.glass=glass;
            passes=(solid.length>0?1:0)|(glass.length>0?2:0);
        }
        void local(PoseStack stack,float[] p,Quaternionf q){
            int i=offset;
            stack.translate(p[i],p[i+1],p[i+2]);
            stack.mulPose(q.set(p[i+3],p[i+4],p[i+5],p[i+6]));
            float x=p[i+7],y=p[i+8],z=p[i+9];
            if(x!=1||y!=1||z!=1)stack.scale(x,y,z);
        }
        void draw(PoseStack stack,VertexConsumer sink,int light,int overlay,int rgb,float cutoff,
                  float[] p,Quaternionf q,int pass){
            if((passes&pass)==0||p[offset+7]<.001||p[offset+8]<.001||p[offset+9]<.001)return;
            stack.pushPose();local(stack,p,q);
            var matrix=stack.last();
            for(Face f:pass==1?solid:glass)if(f.detail>=cutoff)f.draw(sink,matrix,light,overlay,rgb);
            for(int i=0;i<children.size();i++)children.get(i).draw(stack,sink,light,overlay,rgb,cutoff,p,q,pass);
            stack.popPose();
        }
    }
    void attach(int index,PoseStack ps,float[] pose,Quaternionf q){
        var b=bones[index];
        if(b.parent>=0)attach(b.parent,ps,pose,q);
        b.local(ps,pose,q);
    }
    void draw(PoseStack ps,MultiBufferSource src,int light,int overlay,int rgb,float cutoff,
              float[] pose,Quaternionf q,int start){
        var mesh=bones[start];
        mesh.draw(ps,src.getBuffer(RenderType.entityCutoutNoCull(texture)),light,overlay,rgb,cutoff,pose,q,1);
        if(alpha)mesh.draw(ps,src.getBuffer(RenderType.entityTranslucent(texture)),light,overlay,rgb,cutoff,pose,q,2);
    }
}
