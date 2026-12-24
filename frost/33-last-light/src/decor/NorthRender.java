package fw.orangery;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.logging.LogUtils;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import static fw.orangery.NorthAssets.*;

@EventBusSubscriber(modid=North.ID,value=Dist.CLIENT)
public final class NorthRender {
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/north.png");
    private static final Logger LOG=LogUtils.getLogger();
    private static ClientLevel scene;
    private static Section[] sections={};
    private static Map<String,Model> bank;
    private static final Matrix4f view=new Matrix4f(),model=new Matrix4f(),local=new Matrix4f(),combined=new Matrix4f();
    private static final Vector3f normal=new Vector3f();
    private static final Map<Part,VertexBuffer> articulated=new IdentityHashMap<>();
    private static boolean first;
    private static boolean broken;
    private static final boolean TRACE=Boolean.getBoolean("fwlastlightdecor.trace");

    private record Grid(int x,int y,int z){}
    private static final class Active{
        final Place p;
        final ScoreHolder holder;
        int previous;
        Active(Place p){
            this.p=p;
            this.holder=p.flag().isEmpty()?null:ScoreHolder.forNameOnly(p.flag());
        }
    }
    private static final class Section{
        final Grid grid;
        final List<Place> fixed=new ArrayList<>();
        final List<Active> moving=new ArrayList<>();
        VertexBuffer baked;
        AABB bounds;
        Section(Grid g){grid=g;}
        void include(Place p,Model m){
            Matrix4f r=p.base(new Matrix4f(),0,0,0);
            float[] b=m.bounds();
            for(int i=0;i<8;i++){
                Vector3f v=r.transformPosition(b[(i&1)*3],b[1+(i&2)*3/2],b[2+(i>>2)*3],new Vector3f());
                AABB pt=new AABB(v.x-.03,v.y-.03,v.z-.03,v.x+.03,v.y+.03,v.z+.03);
                bounds=bounds==null?pt:bounds.minmax(pt);
            }
        }
        void add(Place p){
            include(p,p.model());
            if(p.alt()!=null)include(p,p.alt());
            if(p.moving())moving.add(new Active(p));else fixed.add(p);
        }
        void bake(RenderType type) {
            if(fixed.isEmpty()||baked!=null)return;
            try(ByteBufferBuilder buf=new ByteBufferBuilder(16384)){
                BufferBuilder target=new BufferBuilder(buf,type.mode(),type.format());
                for(Place p:fixed){
                    p.base(model,grid.x,grid.y,grid.z);
                    int lum=light(p);
                    for(int i=0;i<p.model().parts().length;i++){
                        pose(local,p.model(),null,-1,i);
                        emit(target,p.model().parts()[i],model.mul(local,combined),lum);
                    }
                }
                baked=upload(target);
            }
        }
    }
    private static int light(Place p){
        int actual=LevelRenderer.getLightColor(scene,BlockPos.containing(p.x(),p.y()+1,p.z()));
        return LightTexture.pack(Math.max(8,LightTexture.block(actual)),LightTexture.sky(actual));
    }
    private static void emit(BufferBuilder target,Part part,Matrix4f transform,int light){
        float[] q=part.quads();
        for(int i=0;i<q.length;i+=STRIDE){
            transform.transformDirection(q[i],q[i+1],q[i+2],normal).normalize();
            boolean hot=q[i+3]!=0;
            int lum=q[i+3]==2?LightTexture.pack(Math.max(13,LightTexture.block(light)),LightTexture.sky(light)):hot?LightTexture.FULL_BRIGHT:light;
            int shade=hot?255:Math.round(235+20*normal.y);
            int color=0xff000000|shade*0x010101;
            for(int k=i+4;k<i+STRIDE;k+=5){
                float x=q[k],y=q[k+1],z=q[k+2];
                target.addVertex(
                    transform.m00()*x+transform.m10()*y+transform.m20()*z+transform.m30(),
                    transform.m01()*x+transform.m11()*y+transform.m21()*z+transform.m31(),
                    transform.m02()*x+transform.m12()*y+transform.m22()*z+transform.m32(),
                    color,q[k+3],q[k+4],OverlayTexture.NO_OVERLAY,lum,normal.x,normal.y,normal.z);
            }
        }
    }
    private static VertexBuffer upload(BufferBuilder target){
        var b=new VertexBuffer(VertexBuffer.Usage.STATIC);
        b.bind();
        b.upload(target.buildOrThrow());
        return b;
    }
    private static VertexBuffer partBuffer(RenderType type,Part part){
        VertexBuffer b=articulated.get(part);
        if(b==null){
            try(ByteBufferBuilder buf=new ByteBufferBuilder(16384)){
                BufferBuilder target=new BufferBuilder(buf,type.mode(),type.format());
                emit(target,part,new Matrix4f(),LightTexture.pack(11,7));
                b=upload(target);
                articulated.put(part,b);
            }
        }
        return b;
    }

    private static void clear(){
        for(Section s:sections)if(s.baked!=null)s.baked.close();
        sections=new Section[0];
        for(VertexBuffer b:articulated.values())b.close();
        articulated.clear();
        scene=null;Lumen.last=-1;
        broken=false;
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event){
        if(RenderSystem.isOnRenderThread())clear();else RenderSystem.recordRenderCall(NorthRender::clear);
    }
    private static void open(Minecraft mc) throws IOException{
        clear();scene=mc.level;first=true;
        if(bank==null)bank=NorthAssets.load();
        if(mc.getResourceManager().getResource(ATLAS).isEmpty())throw new IOException("Missing "+ATLAS);
        List<Place> places=NorthAssets.read(bank);
        Map<Grid,Section> groups=new LinkedHashMap<>();
        for(Place p:places){
            Grid grid=new Grid((int)Math.floor(p.x())&~15,(int)Math.floor(p.y())&~15,(int)Math.floor(p.z())&~15);
            groups.computeIfAbsent(grid,Section::new).add(p);
        }
        sections=groups.values().toArray(Section[]::new);
        LOG.info("LAST LIGHT READY atlas={} models={} placements={} chunks={}",ATLAS,bank.size(),places.size(),sections.length);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD)return;
        try{
            if(mc.level.dimension()!=net.minecraft.world.level.Level.OVERWORLD||mc.level.getScoreboard().getObjective("llglass")==null)return;
            if(scene!=mc.level)open(mc);
            if(broken||sections.length==0)return;
            renderVisible(e);
        }catch(Exception err){
            broken=true;
            LOG.error("LAST LIGHT aborting decor pass until next connection",err);
        }
    }
    private static void renderVisible(RenderLevelStageEvent e){
        Vec3 eye=e.getCamera().getPosition();
        RenderType type=RenderType.entityCutout(ATLAS);
        Scoreboard board=scene.getScoreboard();
        Objective ob=board.getObjective("llglass");
        double clock=scene.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Lumen.update(board,ob,clock,eye);var travel=ob==null?null:board.getPlayerScoreInfo(ScoreHolder.forNameOnly("gateTravel"),ob);
        float progress=travel==null?0:travel.value();
        if(progress>0&&progress<36)progress=progress-1+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float slide=2.125f*Lumen.ease(progress/36f);
        int draws=0;
        type.setupRenderState();
        try {
            for(Section s:sections){
                Grid g=s.grid;
                if(s.bounds.distanceToSqr(eye)>232*232||!e.getFrustum().isVisible(s.bounds)||
                   !scene.hasChunk(g.x>>4,g.z>>4))continue;
                s.bake(type);
                if(s.baked!=null){
                    view.set(e.getModelViewMatrix()).translate((float)(g.x-eye.x),(float)(g.y-eye.y),(float)(g.z-eye.z));
                    s.baked.bind();s.baked.drawWithShader(view,e.getProjectionMatrix(),RenderSystem.getShader());draws++;
                }
                for(int j=0;j<s.moving.size();j++){
                    Active a=s.moving.get(j);Place p=a.p;
                    ReadOnlyScoreInfo score=ob==null||a.holder==null?null:board.getPlayerScoreInfo(a.holder,ob);
                    int state=score==null?0:score.value();
                    // The tile is a skin on a real breakable surface. Never leave a ghost over water.
                    if(p.flag().startsWith("crack") && scene.getBlockState(BlockPos.containing(p.x(),p.y()-.25,p.z())).isAir())continue;
                    float frame=p.sample(state,clock);
                    int mirror=p.flag().equals("mirror1")?1:p.flag().equals("mirror2")?2:0;
                    boolean gate=p.model().name().equals("gate_shut")&&p.flag().equals("solved");
                    Model m=gate?p.model():mirror==0?p.variant(state,frame):p.alt();
                    if(TRACE&&state!=a.previous)LOG.info("LAST LIGHT FLAG id={} score={} t={} frame={}",p.id(),state,clock,frame);
                    a.previous=state;
                    if(m==null)continue;
                    p.base(model,eye.x,eye.y,eye.z);
                    e.getModelViewMatrix().mul(model,view);
                    for(int i=0;i<m.parts().length;i++){
                        VertexBuffer part=partBuffer(type,m.parts()[i]);
                        pose(local,m,m==p.model()?p.motion():null,frame,i);
                        if(mirror!=0&&!m.parts()[i].name().equals("Root"))local.rotateY(Lumen.angle(mirror));
                        if(gate){
                            String leaf=m.parts()[i].name();
                            if(leaf.equals("Leaf-1"))local.translate(-slide,0,0);
                            if(leaf.equals("Leaf1"))local.translate(slide,0,0);
                        }
                        view.mul(local,combined);
                        part.bind();part.drawWithShader(combined,e.getProjectionMatrix(),RenderSystem.getShader());draws++;
                    }
                }
            }
        }finally{
            VertexBuffer.unbind();
            type.clearRenderState();
        }
        Lumen.draw(e);if(first&&draws>0){
            first=false;
            LOG.info("LAST LIGHT VISIBLE batches={} gametime={} scoreboard={}",draws,clock,ob!=null);
        }
    }
}
