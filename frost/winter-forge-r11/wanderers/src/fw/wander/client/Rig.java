package fw.wander.client;

import fw.wander.Wanderers;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.*;
import org.joml.Quaternionf;
import java.io.*;
import java.util.*;

/** One local coordinate system per sculpted joint. Rest transforms are immutable;
 * reset the scratch pose on every draw, including nested inventory renders. */
final class Rig {
    static final float RAD=(float)Math.PI/180;
    static final class Face {
        final float[] pos=new float[12];
        final float nx,ny,nz,u,v,s,t;
        final int glow,alpha;
        final boolean tiny;
        Face(DataInputStream d,int pixels)throws IOException{
            nx=d.readByte()/127f;ny=d.readByte()/127f;nz=d.readByte()/127f;
            glow=d.readUnsignedByte();alpha=d.readUnsignedByte();
            int x=d.readUnsignedShort(),y=d.readUnsignedShort(),w=d.readUnsignedShort(),h=d.readUnsignedShort();
            u=(x+.08f)/pixels;v=(y+.08f)/pixels;s=(x+w-.08f)/pixels;t=(y+h-.08f)/pixels;
            tiny=w*h<3&&glow==0;
            for(int i=0;i<pos.length;i++)pos[i]=d.readFloat();
        }
        void vertex(VertexConsumer b,PoseStack.Pose matrix,int i,float x,float y,int pigment,int overlay,int light){
            var out=b.addVertex(matrix,pos[i],pos[i+1],pos[i+2]).setColor(pigment).setUv(x,y)
                .setOverlay(overlay).setLight(light);
            // Full-strength luminous inlays are self-lit. A fixed upward
            // normal prevents their colour from vanishing as they turn.
            if(glow==255)out.setNormal(0f,1f,0f);
            else out.setNormal(matrix,nx,ny,nz);
        }
        void draw(VertexConsumer b,PoseStack.Pose matrix,int light,int overlay,int color,float opacity){
            int pigment=((int)((color>>>24)*(alpha/255f)*opacity))<<24|color&0xffffff;
            if(glow>0){
                int floor=(glow*240/255)&240;
                light=Math.max(floor,light&0xffff)|(Math.max(floor,light>>>16)<<16);
            }
            vertex(b,matrix,0,u,v,pigment,overlay,light);vertex(b,matrix,3,s,v,pigment,overlay,light);
            vertex(b,matrix,6,s,t,pigment,overlay,light);vertex(b,matrix,9,u,t,pigment,overlay,light);
        }
    }
    static final class Bone {
        final String key;
        final float tx,ty,tz,ax,ay,az;
        Bone parent;
        final Face[] faces;
        final ArrayList<Bone> children=new ArrayList<>(4);
        final Quaternionf spin=new Quaternionf();
        float x,y,z,rx,ry,rz,sx,sy,sz,opacity;
        int color;
        boolean hidden;
        Bone(String key,DataInputStream d,int size)throws IOException{
            this.key=key;
            tx=d.readFloat();ty=d.readFloat();tz=d.readFloat();
            ax=d.readFloat();ay=d.readFloat();az=d.readFloat();
            faces=new Face[d.readUnsignedShort()];
            for(int i=0;i<faces.length;i++)faces[i]=new Face(d,size);
            reset();
        }
        void reset(){
            x=y=z=rx=ry=rz=0;sx=sy=sz=opacity=1;color=0xffffff;hidden=false;
        }
        Bone rotate(double a,double b,double c){rx+=a;ry+=b;rz+=c;return this;}
        Bone shift(double a,double b,double c){x+=a;y+=b;z+=c;return this;}
        Bone scale(double a,double b,double c){sx*=a;sy*=b;sz*=c;return this;}
        Bone size(double a){return scale(a,a,a);}
        Bone tint(int rgb){color=rgb;return this;}
        Bone fade(double a){opacity=(float)Math.clamp(a,0.,1.);return this;}
        Bone show(boolean visible){hidden=!visible;return this;}
        static int shade(int a,int b){
            if(b==0xffffff)return a;
            return (a&0xff000000)|((a>>16&255)*(b>>16&255)/255<<16)|((a>>8&255)*(b>>8&255)/255<<8)|(a&255)*(b&255)/255;
        }
        void draw(PoseStack stack,VertexConsumer b,int light,int overlay,int rgba,float fade,boolean alpha,boolean far){
            if(hidden||opacity<.005f||sx<.001f||sy<.001f||sz<.001f)return;
            rgba=shade(rgba,color);fade*=opacity;
            stack.pushPose();stack.translate(tx+x,ty+y,tz+z);
            stack.mulPose(spin.rotationZYX((az+rz)*RAD,(ay+ry)*RAD,(ax+rx)*RAD));
            if(sx!=1||sy!=1||sz!=1)stack.scale(sx,sy,sz);
            var matrix=stack.last();
            for(Face f:faces){
                if((fade<.999f||f.alpha<255)!=alpha||far&&f.tiny)continue;
                f.draw(b,matrix,light,overlay,rgba,fade);
            }
            for(int i=0;i<children.size();i++)children.get(i).draw(stack,b,light,overlay,rgba,fade,alpha,far);
            stack.popPose();
        }
    }
    final ResourceLocation texture;
    final Bone[] bones;
    final Map<String,Bone> parts=new HashMap<>();
    Rig(String id){
        texture=Wanderers.id("textures/entity/"+id+".png");
        var key=Wanderers.id("rig/"+id+".bin");
        try(var d=new DataInputStream(new BufferedInputStream(Minecraft.getInstance().getResourceManager().open(key)))){
            if(d.readInt()!=0x46574d31)throw new IOException("Wrong rig");
            bones=new Bone[d.readUnsignedShort()];int size=d.readUnsignedShort();
            for(int i=0;i<bones.length;i++){
                String name=d.readUTF();int parent=d.readShort();
                var bone=new Bone(name,d,size);
                if(parts.put(name,bone)!=null||parent>=i||i>0&&parent<0)throw new IOException(name);
                bones[i]=bone;
                if(parent>=0){bone.parent=bones[parent];bone.parent.children.add(bone);}
            }
            if(d.read()!=-1)throw new IOException("Trailing data");
        }catch(IOException e){throw new IllegalStateException("Invalid "+key,e);}
    }
    Bone b(String key){return Objects.requireNonNull(parts.get(key),key);}
    void reset(){for(Bone b:bones)b.reset();}
    void draw(PoseStack stack,VertexConsumer b,int light,int overlay,int rgba,boolean overlayPass,boolean far){
        stack.pushPose();
        float k=1f/24;
        stack.scale(k,k,k);
        bones[0].draw(stack,b,light,overlay,rgba,1,overlayPass,far);
        stack.popPose();
    }
}
