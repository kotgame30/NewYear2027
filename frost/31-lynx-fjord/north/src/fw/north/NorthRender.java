package fw.north;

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
import static fw.north.NorthAssets.*;

@EventBusSubscriber(modid=North.ID,value=Dist.CLIENT)
public final class NorthRender {
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/north.png");
    private static final ResourceLocation SIGNAL=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/distant.png");
    private static final Logger LOG=LogUtils.getLogger();
    private static ClientLevel scene;
    private static Section[] sections={};
    private static Map<String,Model> bank;
    private static final Matrix4f view=new Matrix4f(),model=new Matrix4f(),local=new Matrix4f(),combined=new Matrix4f();
    private static final Vector3f normal=new Vector3f();
    private static final Map<Part,VertexBuffer> articulated=new IdentityHashMap<>();
    private static boolean first;
    private static boolean broken;
    private static final boolean TRACE=Boolean.getBoolean("fwnorth.trace");

    private record Grid(int x,int y,int z,boolean distant){}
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
        long nextProbe;
        int[] lightMap;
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
            if(fixed.isEmpty())return;
            // A chunk can be visible a few ticks before client light data arrives.
            // Query each anchor again after streaming, then stagger later checks.
            long now=scene.getGameTime();
            boolean fresh=baked==null;
            if(!fresh&&now<nextProbe&&nextProbe-now<32)return;
            if(lightMap==null)lightMap=new int[fixed.size()];
            boolean dirty=fresh;
            for(int i=0;i<fixed.size();i++){
                Place p=fixed.get(i);
                int lum=light(p);
                if(lum!=lightMap[i]){
                    if(TRACE&&grid.distant)LOG.info("NORTH LIGHT {} block={} sky={} first={}",p.id(),LightTexture.block(lum),LightTexture.sky(lum),fresh);
                    dirty=true;
                    lightMap[i]=lum;
                }
            }
            nextProbe=now+(fresh?6:20+Math.floorMod(grid.hashCode(),11));
            if(!dirty)return;
            try(ByteBufferBuilder buf=new ByteBufferBuilder(16384)){
                BufferBuilder target=new BufferBuilder(buf,type.mode(),type.format());
                for(int n=0;n<fixed.size();n++){
                    Place p=fixed.get(n);
                    p.base(model,grid.x,grid.y,grid.z);
                    int lum=lightMap[n];
                    for(int i=0;i<p.model().parts().length;i++){
                        pose(local,p.model(),null,-1,i);
                        emit(target,p.model().parts()[i],model.mul(local,combined),lum);
                    }
                }
                VertexBuffer previous=baked;
                baked=upload(target);
                if(previous!=null)previous.close();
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
            if(hot)normal.set(0,1,0);
            int lum=hot?LightTexture.FULL_BRIGHT:light;
            int shade=hot?255:Math.round(248+7*normal.y);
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
        FrostGlass.clear();
        for(Section s:sections)if(s.baked!=null)s.baked.close();
        sections=new Section[0];
        for(VertexBuffer b:articulated.values())b.close();
        articulated.clear();
        scene=null;
        hoistAt=-1;
        broken=false;
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event){
        if(RenderSystem.isOnRenderThread())clear();else RenderSystem.recordRenderCall(NorthRender::clear);
    }
    private static void open(Minecraft mc) throws IOException{
        clear();scene=mc.level;first=true;
        Path f=mc.gameDirectory.toPath().resolve("north.csv");
        if(!Files.isRegularFile(f))f=Path.of("north.csv");
        if(!Files.isRegularFile(f)){
            LOG.warn("NORTH no north.csv in game directory or process working directory");
            return;
        }
        if(bank==null)bank=NorthAssets.load();
        if(mc.getResourceManager().getResource(ATLAS).isEmpty())throw new IOException("Missing "+ATLAS);
        List<Place> places=new ArrayList<>(NorthAssets.read(f,bank));
        // Require the campaign coordinates. Never overlay a local V3 preview map.
        if(places.stream().anyMatch(p->"signal".equals(p.flag()) && Math.abs(p.x()-3830.5)<.2 && Math.abs(p.z()+170.5)<.2)){
            var extra=NorthAssets.supplement();
            places.replaceAll(NorthAssets::seat);
            places.addAll(extra);
            FrostGlass.install(places);
            LOG.info("Distant Light: {} signal works",extra.size());
        }
        Map<Grid,Section> groups=new LinkedHashMap<>();
        for(Place p:places){
            Grid grid=new Grid((int)Math.floor(p.x())&~15,(int)Math.floor(p.y())&~15,(int)Math.floor(p.z())&~15,p.id().startsWith("dl_"));
            groups.computeIfAbsent(grid,Section::new).add(p);
        }
        sections=groups.values().toArray(Section[]::new);
        LOG.info("NORTH READY atlas={} models={} placements={} chunks={}",ATLAS,bank.size(),places.size(),sections.length);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD)return;
        try{
            if(scene!=mc.level)open(mc);
            if(broken||sections.length==0)return;
            renderVisible(e);
            FrostGlass.draw(e,scene);
        }catch(Exception err){
            broken=true;
            LOG.error("NORTH aborting decor pass until next connection",err);
        }
    }
    private static double hoistAt=-1,hoistFrom,hoistTo;
    private static double loadPosition(double clock){
        double t=Math.clamp((clock-hoistAt)/10.,0.,1.);
        return hoistFrom+(hoistTo-hoistFrom)*(t*t*(3-2*t));
    }
    private static void load(PoseStack pose,MultiBufferSource out,net.minecraft.world.level.block.Block block,
                             double x,double y,double z,float width,float height){
        pose.pushPose();
        pose.translate(x-width*.5,y,z-width*.5);
        pose.scale(width,height,width);
        int light=LevelRenderer.getLightColor(scene,BlockPos.containing(x,y,z));
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,out,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    private static void hoist(RenderLevelStageEvent event,Scoreboard board,Objective ob,double clock,Vec3 eye){
        if(ob==null||eye.distanceToSqr(4136.5,86.5,-193.5)>88*88||!scene.hasChunk(4136>>4,-194>>4))return;
        var state=board.getPlayerScoreInfo(ScoreHolder.forNameOnly("hoist_v1"),ob);
        if(state==null||state.value()<1||state.value()>7)return;
        int offset=state.value()-4;
        if(hoistAt<0||clock<hoistAt){
            hoistFrom=hoistTo=offset;hoistAt=clock;
        }else if(hoistTo!=offset){
            hoistFrom=loadPosition(clock);hoistTo=offset;hoistAt=clock;
        }
        var pose=new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        pose.translate(-eye.x,-eye.y,-eye.z);
        var out=Minecraft.getInstance().renderBuffers().bufferSource();
        for(int side:new int[]{-1,1}){
            double x=4136.5+3*side,y=86.5-side*loadPosition(clock)*.64,z=-193.5;
            load(pose,out,net.minecraft.world.level.block.Blocks.CHAIN,x,y+.43,z,1,(float)(89-y-.43));
            load(pose,out,net.minecraft.world.level.block.Blocks.WAXED_CUT_COPPER,x,y-.43,z,.86f,.86f);
            load(pose,out,net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE,x,y-.16,z,.91f,.32f);
            load(pose,out,net.minecraft.world.level.block.Blocks.GOLD_BLOCK,x,y-.047,z,.93f,.094f);
        }
        out.endBatch(RenderType.solid());
        out.endBatch(RenderType.cutout());
        out.endBatch(RenderType.cutoutMipped());
    }
    private static void renderVisible(RenderLevelStageEvent e){
        Vec3 eye=e.getCamera().getPosition();

        Scoreboard board=scene.getScoreboard();
        Objective ob=board.getObjective("north");
        double clock=scene.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        int draws=0;
        for(int pass=0;pass<2;pass++){
        RenderType type=RenderType.entityCutout(pass==0?ATLAS:SIGNAL);
        type.setupRenderState();
        try {
            for(Section s:sections){
                Grid g=s.grid;
                if(g.distant!=(pass==1))continue;
                if(s.bounds.distanceToSqr(eye)>160*160||!e.getFrustum().isVisible(s.bounds)||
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
                    if(p.flag().startsWith("dl_line")){
                        int i=p.flag().charAt(p.flag().length()-1)-'0';
                        state=scene.getBlockState(new BlockPos(3928+i,79,-170)).is(net.minecraft.world.level.block.Blocks.SEA_LANTERN)?1:0;
                    }
                    // The tile is a skin on a real breakable surface. Never leave a ghost over water.
                    if(p.flag().startsWith("crack") && !scene.getBlockState(BlockPos.containing(p.x(),p.y()-.25,p.z())).is(net.minecraft.world.level.block.Blocks.PACKED_ICE))continue;
                    float frame=p.sample(state,clock);
                    Model m=p.variant(state,frame);
                    if(TRACE&&state!=a.previous)LOG.info("NORTH FLAG id={} score={} t={} frame={}",p.id(),state,clock,frame);
                    a.previous=state;
                    if(m==null)continue;
                    p.base(model,eye.x,eye.y,eye.z);
                    e.getModelViewMatrix().mul(model,view);
                    for(int i=0;i<m.parts().length;i++){
                        VertexBuffer part=partBuffer(type,m.parts()[i]);
                        pose(local,m,m==p.model()?p.motion():null,frame,i);
                        FrostGlass.track(m.parts()[i],model,local,eye,p.scale());
                        view.mul(local,combined);
                        part.bind();part.drawWithShader(combined,e.getProjectionMatrix(),RenderSystem.getShader());draws++;
                    }
                }
            }
        }finally{
            VertexBuffer.unbind();
            type.clearRenderState();
        }
        }
        hoist(e,board,ob,clock,eye);
        if(first&&draws>0){
            first=false;
            LOG.info("NORTH VISIBLE batches={} gametime={} scoreboard={}",draws,clock,ob!=null);
        }
    }
}
