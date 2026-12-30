package fw.aware;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import java.io.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static fw.aware.IronDance.*;

/** The fist follows the handle, the forearm follows the wrist. The two transforms share one joint. */
final class Mitten {
    static final int NO=OverlayTexture.NO_OVERLAY;
    static final Map<String,Face[]> parts=new HashMap<>();
    static void bake(){
        if(!parts.isEmpty())return;
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(Mitten.class.getResourceAsStream(
                "/assets/frosteye/forge/glove.bin"))))){
            if(in.readInt()!=0x52494d45||in.readInt()!=0)throw new IOException("Glove rig");
            for(int i=in.readInt();i>0;i--){
                String name=in.readUTF();in.skipNBytes(12);
                Face[] f=new Face[in.readInt()];
                for(int j=0;j<f.length;j++)f[j]=new Face(in);
                parts.put(name,f);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static void glove(String name,PoseStack pose,MultiBufferSource src,int light,int tint,int accent){
        var mat=pose.last();
        var out=src.getBuffer(tint==-1?CUT:GHOST);
        for(Face f:parts.get(name)){
            boolean lit=f.emission==3;
            int c=(tint&0xff000000)|(lit?accent:f.tint);
            for(int i=0,u=0;i<12;i+=3,u+=2)out.addVertex(mat.pose(),f.points[i],f.points[i+1],f.points[i+2]).setColor(c)
                .setUv(f.uv[u],f.uv[u+1]).setOverlay(NO).setLight(lit?LIT:light).setNormal(mat,f.nx,f.ny,f.nz);
        }
    }
    static Quaternionf axes(Vector3f x,Vector3f y,Vector3f z){
        var basis=new Matrix3f().setColumn(0,x).setColumn(1,y).setColumn(2,z);
        return new Quaternionf().setFromNormalized(basis).normalize();
    }
    static Quaternionf along(Vector3f y,Vector3f z){
        var u=new Vector3f(y).normalize();
        Vector3f x=new Vector3f(u).cross(z);
        if(x.lengthSquared()<.0001f)x.set(1,0,0);
        x.normalize();
        return axes(x,u,new Vector3f(x).cross(u).normalize());
    }
    static Quaternionf forearm(Vector3f dir,Vector3f upright){
        var z=new Vector3f(dir).normalize();
        var x=new Vector3f(upright).cross(z);
        if(x.lengthSquared()<.002f)x.set(1,0,0);
        x.normalize();
        return axes(x,new Vector3f(z).cross(x).normalize(),z);
    }
    static void cover(VertexConsumer out,PoseStack.Pose pose,int light,int tint,float x,float y,float end,float u,float v,float span,int side){
        float a=switch(side){case 0->-x;case 1,2->x;default->-x;};
        float b=side==0||side==1?y:-y;
        float c=side==0||side==1?x:-x,d=side==0||side==3?y:-y;
        float nx=side==1?1:side==3?-1:0,ny=side==0?1:side==2?-1:0;
        for(int j=0;j<4;j++){
            boolean begin=j<2,left=j==0||j==3;
            out.addVertex(pose.pose(),left?a:c,left?b:d,begin?.045f:end)
                .setColor(tint).setUv((u+(left?.02f:span-.02f))/64,(v+(begin?8.98f:.03f))/64)
                .setOverlay(NO).setLight(light).setNormal(pose,nx,ny,0);
        }
    }
    /** The user's actual skin UVs, including slim geometry and the independently toggled second sleeve. */
    static void sleeve(AbstractClientPlayer player,PoseStack pose,MultiBufferSource src,int light,int tint,int side,float length,float width){
        var skin=player.getSkin();
        var out=src.getBuffer(RenderType.entityTranslucent(skin.texture()));
        int w=skin.model()==PlayerSkin.Model.SLIM?3:4;
        for(int l=0;l<=1;l++){
            if(l==1&&!player.isModelPartShown(side>0?PlayerModelPart.RIGHT_SLEEVE:PlayerModelPart.LEFT_SLEEVE))break;
            float x=width*(w*.5f+.18f*l),y=width*(2f+.18f*l);
            int u=side>0?40:l==0?32:48,v=side>0?20+l*16:52;
            var mat=pose.last();
            cover(out,mat,light,tint,x,y,length,u+4,v,w,0);
            cover(out,mat,light,tint,x,y,length,u+4+w,v,4,1);
            cover(out,mat,light,tint,x,y,length,u+8+w,v,w,2);
            cover(out,mat,light,tint,x,y,length,u,v,4,3);
        }
    }
    static Vector3f elbow(int side){return new Vector3f(side*.556f,-.496f,-.104f);}
    static void hand(AbstractClientPlayer player,PoseStack pose,MultiBufferSource src,int light,int side,
                     Vector3f grip,Vector3f axis,String type,float k,int accent){
        hand(player,pose,src,light,side,grip,axis,type,k,accent,elbow(side));
    }
    static void hand(AbstractClientPlayer player,PoseStack pose,MultiBufferSource src,int light,int side,
                     Vector3f grip,Vector3f axis,String type,float k,int accent,Vector3f elbow){
        if(player.isInvisible())return;
        bake();
        int tint=VeilView.tint(player);
        var toArm=new Vector3f(elbow).sub(grip).normalize();
        var q=along(axis,toArm);
        boolean open=type.equals("open"),claw=type.equals("claw");
        boolean string=type.equals("draw")||type.equals("loose");
        if(string)q=along(axis,new Vector3f(.84f*side,-.16f,.74f));
        if(open)q=forearm(new Vector3f(.28f*side,-.26f,1),new Vector3f(0,1,0));
        if(claw)q=forearm(toArm,new Vector3f(0,1,0));
        var wrist=(string?new Vector3f(.32f*side,-.96f,3.98f):
            new Vector3f(open||claw?0:.32f*side,open||claw?0:-.34f,claw?1.26f:2.05f)).mul(k).rotate(q).add(grip);
        if(!claw){
            pose.pushPose();pose.translate(grip.x,grip.y,grip.z);pose.mulPose(q);pose.scale(side*k,k,k);
            glove(type,pose,src,light,tint,accent);pose.popPose();
        }
        var dir=elbow.sub(wrist);
        var up=new Vector3f(0,1,0).rotate(q);
        var z=forearm(dir,up);
        pose.pushPose();pose.translate(wrist.x,wrist.y,wrist.z);pose.mulPose(z);
        sleeve(player,pose,src,light,tint,player.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT?-side:side,Math.max(dir.length()+.085f,.32f),k);
        pose.scale(k,k,k);glove("brace",pose,src,light,tint,accent);
        pose.popPose();
    }
}
