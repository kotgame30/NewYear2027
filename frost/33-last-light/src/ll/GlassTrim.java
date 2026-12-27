package fw.ll;

import java.io.*;
import java.util.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

/** Extra surfaces bound to the exact W11 bone indices, including the elite variants. */
final class GlassTrim {
    static final ResourceLocation texture=Visual.tex("patina");
    record Patch(int part,int flags,float[] mesh){}
    final List<Patch> patches=new ArrayList<>();
    final boolean soft;
    final float[] anchor={1,0,0,0,0,1,0,0,0,0,1,0};
    GlassTrim(int kind,Visual.Bank bank){
        soft=kind==3;
        try(var in=new DataInputStream(new BufferedInputStream(Nocturne.file("trim"+kind+".bin")))){
            for(int i=in.readInt();i>0;i--){
                int j=in.readInt(),flags=in.readInt();
                float[] mesh=Visual.Bank.read(in);
                if(j<0||j>=(soft?bank.stride/3:bank.names.length)||mesh.length%24!=0)throw new IOException("Broken anchor "+j);
                patches.add(new Patch(j,flags,mesh));
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    void draw(Actor a,PoseStack.Pose camera,MultiBufferSource buffers,Surface surface,float[] bones,int over,int light){
        boolean keeper=a.keeper();
        if(patches.isEmpty())return;
        var vc=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        for(var q:patches){
            if(q.flags>=2&&!keeper)continue;
            int lum=(q.flags&1)!=0?LightTexture.FULL_BRIGHT:light;
            if(soft){
                if(a.clip().equals("death"))continue;
                int at=q.part*3;
                anchor[3]=bones[at];anchor[7]=bones[at+1];anchor[11]=bones[at+2];
                surface.draw(camera,vc,anchor,0,q.mesh,over,lum);
            }else surface.draw(camera,vc,bones,q.part*12,q.mesh,over,lum);
        }
    }
}
