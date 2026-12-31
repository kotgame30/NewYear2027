package fw.midnight;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.io.*;
import java.util.*;

@Mod(value="frostmidnight",dist=Dist.CLIENT)
@EventBusSubscriber(modid="frostmidnight",value=Dist.CLIENT)
public final class Midnight {
    static final double X=1680.5,Y=66,Z=-1570.5;
    static final BlockPos HUB=new BlockPos(1680,65,-1571),STAR=new BlockPos(1680,87,-1586);
    static final ArrayList<Batch> batches=new ArrayList<>();
    static final Matrix4f frame=new Matrix4f();
    static ClientLevel scene;
    static boolean bad;
    record Batch(RenderType type,VertexBuffer mesh,AABB bounds,int phase){}
    static void release(){
        for(Batch b:batches)b.mesh.close();
        batches.clear();scene=null;bad=false;
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){
        if(RenderSystem.isOnRenderThread())release();else RenderSystem.recordRenderCall(Midnight::release);
    }
    static void load(ClientLevel level)throws IOException {
        scene=level;
        int total=0;
        try(var d=new DataInputStream(new BufferedInputStream(Midnight.class.getResourceAsStream("/assets/frostmidnight/plaza.bin")))){
            if(d.readInt()!=0x53515731)throw new IOException("Midnight format");
            int count=d.readInt();
            for(int i=0;i<count;i++){
                RenderType type=RenderType.entityCutout(ResourceLocation.parse(d.readUTF()));
                int pulse=d.readInt();
                AABB bbox=new AABB(X+d.readFloat(),Y+d.readFloat(),Z+d.readFloat(),X+d.readFloat(),Y+d.readFloat(),Z+d.readFloat());
                int quads=d.readInt();
                if(quads<=0 || quads>300000)throw new IOException("Invalid group");
                total+=quads;
                try(ByteBufferBuilder buf=new ByteBufferBuilder(quads*144+128)){
                    BufferBuilder v=new BufferBuilder(buf,type.mode(),type.format());
                    for(int j=0;j<quads;j++){
                        float nx=d.readFloat(),ny=d.readFloat(),nz=d.readFloat();
                        boolean glow=d.readFloat()>.001f;
                        int color=d.readInt();
                        for(int k=0;k<4;k++)
                            v.addVertex(d.readFloat(),d.readFloat(),d.readFloat(),color,d.readFloat(),d.readFloat(),
                                OverlayTexture.NO_OVERLAY,glow?LightTexture.FULL_BRIGHT:LightTexture.pack(11,15),
                                glow?0:nx,glow?1:ny,glow?0:nz);
                    }
                    var mesh=new VertexBuffer(VertexBuffer.Usage.STATIC);
                    batches.add(new Batch(type,mesh,bbox,pulse));
                    mesh.bind();mesh.upload(v.buildOrThrow());
                }
            }
            if(d.read()!=-1)throw new IOException("Trailing data");
            System.out.println("MIDNIGHT PLAZA READY groups="+count+" quads="+total);
        }finally{VertexBuffer.unbind();}
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var level=Minecraft.getInstance().level;
        if(scene!=null && scene!=level)release();
        if(bad||level==null||level.dimension()!=Level.OVERWORLD)return;
        var eye=event.getCamera().getPosition();
        if(eye.distanceToSqr(X,Y+6,Z-5)>145*145){
            if(scene!=null)release();
            return;
        }
        if(!level.hasChunkAt(HUB)||!level.hasChunkAt(STAR)||
           !level.getBlockState(HUB).is(Blocks.SEA_LANTERN)||!level.getBlockState(STAR).is(Blocks.PEARLESCENT_FROGLIGHT))return;
        RenderType active=null;
        float[] old=RenderSystem.getShaderColor();
        float red=old[0],green=old[1],blue=old[2],alpha=old[3];
        try{
            if(scene==null)load(level);
            double t=level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
            frame.set(event.getModelViewMatrix()).translate((float)(X-eye.x),(float)(Y-eye.y),(float)(Z-eye.z));
            for(Batch b:batches){
                if(!event.getFrustum().isVisible(b.bounds)||b.bounds.distanceToSqr(eye)>112*112)continue;
                if(active!=b.type){
                    VertexBuffer.unbind();
                    if(active!=null)active.clearRenderState();
                    active=b.type;active.setupRenderState();
                }
                float lit=b.phase<0?1f:(float)(.88+.12*Math.cos(.115*t+b.phase*1.571));
                RenderSystem.setShaderColor(lit,lit,lit,1f);
                b.mesh.bind();b.mesh.drawWithShader(frame,event.getProjectionMatrix(),RenderSystem.getShader());
            }
        }catch(Exception ex){
            release();bad=true;System.err.println("MIDNIGHT PLAZA ERROR "+ex);ex.printStackTrace();
        }finally{
            VertexBuffer.unbind();
            if(active!=null)active.clearRenderState();
            RenderSystem.setShaderColor(red,green,blue,alpha);
        }
    }
}
