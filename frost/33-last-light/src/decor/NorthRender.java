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
    static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/north.png");
    private static final ResourceLocation PATINA=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/patina.png");
    static final ResourceLocation WINTER=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/winter.png");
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

    private record Grid(int x,int y,int z,int sheet){}
    private static int sheet(Place p){
        String id=p.model().name();
        if(id.startsWith("d03_"))return 2;
        if(id.startsWith("lean_")||id.startsWith("green_")||LampLight.fixture(id))return 0;
        return 1;
    }
    private static final class Active{
        final Place p;
        final ScoreHolder holder;
        int previous=-1;
        double changed;
        float startDial,endDial;
        float dial(int state,double now){
            if(previous<0)startDial=endDial=state;
            if(previous!=state){
                startDial=endDial;
                endDial+=Math.floorMod(state-Math.round(endDial)+2,4)-2;
                changed=now;
            }
            float tick=Lumen.ease((float)Math.clamp((now-changed)/9,0,1));
            return 30*((startDial+(endDial-startDial)*tick)%4+4)%120;
        }
        float travel(int state,double now){
            if(previous<0)changed=now-24;
            else if(previous!=state)changed=now;
            return state>0?Lumen.ease((float)Math.clamp((now-changed)/19,0,1)):0;
        }
        float frame(int state,double now){
            if(p.motion()==null||!p.active(state))return -1;
            if(previous<0)changed=now-(p.repeat()?0:p.motion().samples());
            else if(previous==0)changed=now;
            double frames=Math.max(0,now-changed)*3;
            return (float)(p.repeat()?frames%(p.motion().samples()-1):Math.min(p.motion().samples()-1,frames));
        }
        Active(Place p){
            this.p=p;
            String flag=switch(p.flag()){
                case "dial1" -> "mirror1";
                case "dial2" -> "mirror2";
                case "relief0","relief1","relief2" -> "heat";
                default -> p.flag();
            };
            this.holder=flag.isEmpty()?null:ScoreHolder.forNameOnly(flag);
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
            if(p.moving()||courtPane(p))moving.add(new Active(p));else fixed.add(p);
        }
        void bake(RenderType type) {
            if(fixed.isEmpty()||baked!=null)return;
            try(ByteBufferBuilder buf=new ByteBufferBuilder(16384)){
                BufferBuilder target=new BufferBuilder(buf,type.mode(),type.format());
                for(Place p:fixed){
                    p.base(model,grid.x,grid.y,grid.z);
                    int lum=Afterglow.reflected(p,light(p));
                    for(int i=0;i<p.model().parts().length;i++){
                        pose(local,p.model(),null,-1,i);
                        emit(target,p.model().parts()[i],model.mul(local,combined),lum,p.model().name());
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
    static void emit(BufferBuilder target,Part part,Matrix4f transform,int light){
        emit(target,part,transform,light,"");
    }
    static void emit(BufferBuilder target,Part part,Matrix4f transform,int light,String name){
        float[] q=part.quads();
        for(int i=0;i<q.length;i+=STRIDE){
            transform.transformDirection(q[i],q[i+1],q[i+2],normal).normalize();
            boolean hot=q[i+3]!=0;
            int lum=q[i+3]==2?LightTexture.pack(Math.max(13,LightTexture.block(light)),LightTexture.sky(light)):hot?LightTexture.FULL_BRIGHT:light;
            int shade=hot?255:Math.round(235+20*normal.y);
            int tile=(int)(q[i+7]*6)+6*(int)(q[i+8]*6);
            // Blue skylight on snow catches the contour even deep below the glass roof.
            boolean cap=name.startsWith("d03_snow_");
            int small=cap?(int)(q[i+7]*8)+8*(int)(q[i+8]*4):-1;
            if(!hot&&(small==5||small==16||(tile==13||tile==14)&&(name.equals("winter_elm")||name.startsWith("flare_")))){
                lum=LightTexture.pack(Math.max(8,LightTexture.block(light)),Math.max(11,LightTexture.sky(light)));
            }
            int color=hot&&LampLight.fixture(name)?LampLight.light(name,tile):
                0xff000000|shade*0x010101;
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
    static VertexBuffer upload(BufferBuilder target){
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

    private static boolean courtPane(Place p){
        return p.model().name().equals("floor_view")&&p.y()<142&&p.z()>-2827;
    }
    private static boolean glazed(){
        return scene.getBlockState(new BlockPos(2162,140,-2824)).is(net.minecraft.world.level.block.Blocks.GLASS)
                &&scene.getBlockState(new BlockPos(2174,140,-2824)).is(net.minecraft.world.level.block.Blocks.GLASS);
    }
    private static void clear(){
        CourtLens.clear();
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
        Afterglow.index(places);
        CourtLens.index(places,bank.get("d03_repose"));
        Map<Grid,Section> groups=new LinkedHashMap<>();
        for(Place p:places){
            Grid grid=new Grid((int)Math.floor(p.x())&~15,(int)Math.floor(p.y())&~15,(int)Math.floor(p.z())&~15,sheet(p));
            groups.computeIfAbsent(grid,Section::new).add(p);
        }
        sections=groups.values().stream().sorted(Comparator.comparing(s->s.grid.sheet)).toArray(Section[]::new);
        LOG.info("LAST LIGHT READY atlas={} models={} placements={} chunks={}",ATLAS,bank.size(),places.size(),sections.length);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES&&scene!=null&&scene==Minecraft.getInstance().level&&!broken){
            Afterglow.draw(e);return;
        }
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
        boolean openLens=ob!=null&&Afterglow.flag(board,ob,"well")&&glazed();
        double clock=scene.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Lumen.update(board,ob,clock,eye);var travel=ob==null?null:board.getPlayerScoreInfo(ScoreHolder.forNameOnly("gateTravel"),ob);
        float progress=travel==null?0:travel.value();
        if(progress>0&&progress<36)progress=progress-1+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float slide=2.736f*Lumen.ease(progress/36f);
        int draws=0;
        int sheet=0;
        type.setupRenderState();
        try {
            for(Section s:sections){
                Grid g=s.grid;
                if(s.bounds.distanceToSqr(eye)>232*232||!e.getFrustum().isVisible(s.bounds)||
                   !scene.hasChunk(g.x>>4,g.z>>4))continue;
                boolean patina=g.sheet==2;
                if(g.sheet!=sheet){
                    VertexBuffer.unbind();
                    type.clearRenderState();
                    sheet=g.sheet;
                    type=RenderType.entityCutout(patina?PATINA:sheet==1?WINTER:ATLAS);
                    type.setupRenderState();
                }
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
                    if(patina&&s.bounds.distanceToSqr(eye)>72*72)continue;
                    if(p.flag().startsWith("relief")){
                        if(state<1||ob==null)continue;
                        int t=Math.floorMod(scene.getGameTime()-(p.flag().charAt(6)-'0')*33,100);
                        if(t>36||t<24&&t%8>=5)continue;
                        var drain=board.getPlayerScoreInfo(ScoreHolder.forNameOnly("drain"),ob);
                        var purge=board.getPlayerScoreInfo(ScoreHolder.forNameOnly("purge"),ob);
                        if(drain!=null&&drain.value()>0||purge!=null&&purge.value()>0)continue;
                    }
                    boolean dial=p.flag().startsWith("dial");
                    float frame=dial?a.dial(state,clock):patina?a.frame(state,clock):p.sample(state,clock);
                    boolean vent=p.model().name().equals("vent_closed");
                    boolean pump=p.model().name().equals("pump_rest");
                    float open=vent||pump?a.travel(state,clock):0;
                    if(patina&&((p.flag().equals("bloom")&&state==0)||(p.flag().startsWith("silver")&&state!=0)))continue;
                    if(p.model().name().startsWith("d03_pollen")){
                        if(state>0)continue;
                        frame=(float)(clock*3%(p.motion().samples()-1));
                    }
                    if(courtPane(p)&&openLens||p.flag().equals("well")&&!openLens)continue;
                    int mirror=patina?0:p.flag().equals("mirror1")?1:p.flag().equals("mirror2")?2:0;
                    boolean gate=p.model().name().equals("gate_shut")&&p.flag().equals("solved");
                    Model m=gate||vent||pump||p.model().name().startsWith("d03_pollen")?p.model():mirror==0?p.variant(state,frame):p.alt();
                    if(TRACE&&state!=a.previous)LOG.info("LAST LIGHT FLAG id={} score={} t={} frame={}",p.id(),state,clock,frame);
                    a.previous=state;
                    if(m==null)continue;
                    p.base(model,eye.x,eye.y,eye.z);
                    e.getModelViewMatrix().mul(model,view);
                    for(int i=0;i<m.parts().length;i++){
                        VertexBuffer part=partBuffer(type,m.parts()[i]);
                        pose(local,m,m==p.model()?p.motion():null,frame,i);
                        if(mirror!=0&&!m.parts()[i].name().equals("Root"))local.rotateY(Lumen.angle(mirror));
                        if(open>0){
                            String piece=m.parts()[i].name();
                            if(vent&&piece.startsWith("Louver")){
                                float y=.59375f+.6875f*(piece.charAt(6)-'0');
                                local.translate(0,y,0).rotateX(-1.25664f*open).translate(0,-y,0);
                            }else if(vent&&piece.equals("Crank")){
                                local.translate(2.2f,1.27f,0).rotateZ(-7.854f*open).translate(-2.2f,-1.27f,0);
                            }else if(pump&&piece.equals("Driver")){
                                local.translate(0,1.18f,0).rotateZ(7.854f*open).translate(0,-1.18f,0);
                            }
                        }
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
        if(eye.y>140.90&&eye.distanceToSqr(2168.5,141,-2824.45)<12*12&&openLens)
            CourtLens.draw(e,eye,board,ob);
        Lumen.draw(e);if(first&&draws>0){
            first=false;
            LOG.info("LAST LIGHT VISIBLE batches={} gametime={} scoreboard={}",draws,clock,ob!=null);
        }
    }
}
