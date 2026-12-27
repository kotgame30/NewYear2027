package fw.north;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.logging.LogUtils;
import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import static org.lwjgl.opengl.GL11.*;
import static fw.north.NorthAssets.*;

/** Local lens bloom for the pass. There is no global shader or screen capture.
 * Geometry and UVs come from the regular opaque pass. Only the glow is blended. */
public final class FrostGlass {
    private static final Logger LOG=LogUtils.getLogger();
    private static final ResourceLocation GLOW=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/amber.png");
    private static final boolean TRACE=Boolean.getBoolean("fwnorth.trace");
    private static final boolean DISABLED=Boolean.getBoolean("fwnorth.noBloom");
    private static final int RANGE=41;
    private static final class Lamp {
        final Vec3 p;
        final float width,height,depth;
        final String tint;
        final BlockPos block;
        Vec3 lastEye;
        boolean visible;
        long checked;
        Lamp(Vec3 p,float w,float h,String tint,BlockPos block){
            this(p,w,h,w,tint,block);
        }
        Lamp(Vec3 p,float w,float h,float d,String tint,BlockPos block){
            this.p=p;this.width=w;this.height=h;this.depth=d;this.tint=tint;this.block=block;
        }
    }
    private record Wick(String part,float x,float y,float z,float w,float h,float d,String tint){}
    private static final IdentityHashMap<Part,List<Wick>> lenses=new IdentityHashMap<>();
    private static final List<Lamp> fixed=new ArrayList<>(), moving=new ArrayList<>(), blocks=new ArrayList<>();
    private static final Map<LevelChunk,List<Lamp>> torches=new WeakHashMap<>();
    private static final Vector3f temp=new Vector3f(),right=new Vector3f(),up=new Vector3f();
    private static final Matrix4f frame=new Matrix4f();
    private static VertexBuffer buffer;
    private static int cx,cz;
    private static long next;
    private static boolean ready;

    static void clear(){
        ready=false;
        if(buffer!=null){buffer.close();buffer=null;}
        fixed.clear();moving.clear();blocks.clear();torches.clear();lenses.clear();
        next=-1;
    }
    static void install(List<Place> scene){
        if(DISABLED)return;
        try{
            Map<String,List<Wick>> rows=new HashMap<>();
            try(var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                    FrostGlass.class.getResourceAsStream("/assets/fwnorth/wicks.csv")),java.nio.charset.StandardCharsets.UTF_8))){
                for(String s;(s=in.readLine())!=null;){
                    String[] a=s.split(",");
                    rows.computeIfAbsent(a[0],k->new ArrayList<>()).add(new Wick(a[1],
                        Float.parseFloat(a[2]),Float.parseFloat(a[3]),Float.parseFloat(a[4]),
                        Float.parseFloat(a[5]),Float.parseFloat(a[6]),Float.parseFloat(a[7]),a[8]));
                }
            }
            if(Minecraft.getInstance().getResourceManager().getResource(GLOW).isEmpty())throw new IOException("Missing "+GLOW);
            Matrix4f local=new Matrix4f(),model=new Matrix4f();
            for(Place place:scene){
                for(Model m:new Model[]{place.model(),place.alt()}){
                    if(m==null||!rows.containsKey(m.name()))continue;
                    place.base(model,0,0,0);
                    for(int i=0;i<m.parts().length;i++){
                        Part part=m.parts()[i];
                        if(!lenses.containsKey(part))
                            lenses.put(part,rows.get(m.name()).stream().filter(w->w.part.equals(part.name())).toList());
                        if(place.moving())continue;
                        pose(local,m,null,-1,i);
                        append(fixed,part,model,local,Vec3.ZERO,place.scale());
                    }
                }
            }
            LOG.info("NORTH GLASS {} steady lenses, {} tracked parts",fixed.size(),lenses.size());
            ready=true;
        }catch(Exception ex){fail(ex);}
    }
    private static void fail(Exception ex){
        LOG.error("NORTH GLASS paused until reconnect",ex);clear();
    }
    // Called at the exact interpolated pose already used for the geometry.
    static void track(Part part,Matrix4f model,Matrix4f pose,Vec3 eye,float scale){
        if(ready)append(moving,part,model,pose,eye,scale);
    }
    private static void append(List<Lamp> dest,Part part,Matrix4f model,Matrix4f pose,Vec3 eye,float scale){
        List<Wick> list=lenses.get(part);
        if(list==null||list.isEmpty())return;
        model.mul(pose,frame);
        // Two W11 bridge modules stretch the glass along the span.
        // Keep the rectangular cross section when a bearing swaps X and Z.
        boolean swap=Math.abs(frame.m00())<Math.abs(frame.m20());
        for(Wick w:list){
            frame.transformPosition(w.x,w.y,w.z,temp);
            dest.add(new Lamp(eye.add(temp.x,temp.y,temp.z),scale*(swap?w.d:w.w),scale*w.h,scale*(swap?w.w:w.d),w.tint,null));
        }
    }
    /** World-entity render poses use the same camera-relative origin. */
    public static void carried(Vector3f at,boolean blue){
        if(!ready)return;
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera();
        var p=camera.getPosition().add(at.x,at.y,at.z);
        if(within(p.x,p.z)&&moving.size()<256)
            moving.add(new Lamp(p,blue?.36f:.25f,blue?.41f:.24f,blue?"lynx":"patrol",null));
    }
    /** W11 has no per-block emitters for vanilla lanterns. Discover just the
     * loaded sections that contain their palette entry. The cache unloads
     * with the chunk and never generates terrain or follows the player out. */
    private static List<Lamp> discover(LevelChunk chunk){
        List<Lamp> out=new ArrayList<>();
        int bx=chunk.getPos().getMinBlockX(),bz=chunk.getPos().getMinBlockZ();
        for(int by=64;by<=160;by+=16){
            var section=chunk.getSection(chunk.getSectionIndex(by));
            if(section.hasOnlyAir()||!section.maybeHas(s->s.is(Blocks.LANTERN)))continue;
            for(int y=0;y<16;y++)for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                var state=section.getBlockState(x,y,z);
                if(!state.is(Blocks.LANTERN)||!within(x+bx,z+bz))continue;
                boolean hanging=state.getValue(LanternBlock.HANGING);
                var p=new Vec3(bx+x+.5,by+y+(hanging?.28125:.21875),bz+z+.5);
                out.add(new Lamp(p,.375f,.323f,"warm",BlockPos.containing(p)));
            }
        }
        return out;
    }
    private static boolean within(double x,double z){return x>=3786&&x<4179&&z>=-301&&z< -15;}
    private static void nearby(ClientLevel world,Vec3 eye,long now){
        int x=(int)Math.floor(eye.x/16),z=(int)Math.floor(eye.z/16);
        if(x==cx&&z==cz&&now<next&&next-now<=5)return;
        next=now+5;cx=x;cz=z;
        blocks.clear();
        for(int a=cx-3;a<=cx+3;a++)for(int b=cz-3;b<=cz+3;b++){
            if(!world.hasChunk(a,b))continue;
            LevelChunk chunk=world.getChunk(a,b);
            blocks.addAll(torches.computeIfAbsent(chunk,FrostGlass::discover));
        }
    }
    private static boolean sight(Lamp lamp,ClientLevel world,Vec3 eye,long now){
        // A depth-tested halo alone can peek around an opaque corner. A ray
        // to the wick is required too. Reuse only from almost the same eye.
        if(lamp.lastEye!=null&&now>=lamp.checked&&now-lamp.checked<3&&eye.distanceToSqr(lamp.lastEye)<.00025)
            return lamp.visible;
        lamp.lastEye=eye;lamp.checked=now;
        if(lamp.block!=null&&!world.getBlockState(lamp.block).is(Blocks.LANTERN))return lamp.visible=false;
        // A W11 collision proxy can surround the glass. Its block has no
        // visible surface. The actual metal, people and wood still write
        // the depth buffer. Never exempt a solid because it is near a wick.
        var hit=world.clip(new ClipContext(eye,lamp.p,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,
                     CollisionContext.empty()){
            @Override public VoxelShape getBlockShape(BlockState state,BlockGetter world,BlockPos pos){
                return state.getRenderShape()==RenderShape.INVISIBLE?Shapes.empty():super.getBlockShape(state,world,pos);
            }
        });
        return lamp.visible=hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(lamp.block);
    }
    private static void v(BufferBuilder b,float x,float y,float z,float u,float v,int color){
        b.addVertex(x,y,z).setUv(u,v).setColor(color);
    }
    private static int shade(float value){return 0xff000000|Math.round(value*255)*0x10101;}
    // Project the hot spot onto each visible pane, never onto the join.
    // The W11 props use the four cardinal bearings and upright glass.
    private static void pane(BufferBuilder b,float x,float y,float z,float span,float h,float depth,
            float nx,float nz,float weight,float u){
        float dot=(-x*nx-z*nz);
        if(dot<=depth*.504f)return;
        float visibility=Math.clamp((dot-depth*.48f)/(float)Math.sqrt(x*x+y*y+z*z)*2.1f,0f,1f);
        int color=shade(visibility*weight);
        x+=nx*depth*.509f;z+=nz*depth*.509f;
        float tx=nz*span*.665f,tz=-nx*span*.665f,ty=h*.635f;
        v(b,x-tx,y-ty,z-tz,u,1,color);
        v(b,x+tx,y-ty,z+tz,u+.5f,1,color);
        v(b,x+tx,y+ty,z+tz,u+.5f,.5f,color);
        v(b,x-tx,y+ty,z-tz,u,.5f,color);
    }
    private static boolean paint(Lamp a,RenderLevelStageEvent e,ClientLevel world,
                                   Vec3 eye,long now,BufferBuilder output){
        Vec3 p=a.p;
        double sq=p.distanceToSqr(eye);
        if(sq>=RANGE*RANGE||sq<.04||!world.hasChunkAt(BlockPos.containing(p)))return false;
        float w=(float)Math.sqrt(a.width*a.depth),h=a.height;
        if(!e.getFrustum().isVisible(AABB.ofSize(p,w*3,h*3,w*3))||!sight(a,world,eye,now))return false;
        float d=(float)Math.sqrt(sq);
        float strength=Math.clamp((RANGE-d)/14f,0f,1f)*Math.clamp((d-.58f*w)/(.98f*w),0f,1f);
        if(strength<.004f)return false;
        boolean cold=a.tint.equals("ice")||a.tint.equals("lynx");
        boolean carried=a.tint.equals("lynx")||a.tint.equals("patrol");
        if(carried)strength*=.74f;
        if(a.tint.equals("watch"))strength*=.82f;
        int color=shade(strength);
        // Keep the centre of projection on the flame. Bring the disc just
        // to the camera-facing surface without enlarging it at arm's length.
        float k=Math.max(.15f,1f-(w*1.019f+h*.16f+.02f)/d);
        float x=(float)(p.x-eye.x)*k,y=(float)(p.y-eye.y)*k,z=(float)(p.z-eye.z)*k;
        float sx=w*2.1f*k,sy=(w*.58f+h*.42f)*2.1f*k;
        float dx=right.x*sx,dy=right.y*sx,dz=right.z*sx;
        float ix=up.x*sy,iy=up.y*sy,iz=up.z*sy;
        float u=cold?.5f:0;
        v(output,x-dx-ix,y-dy-iy,z-dz-iz,u,.5f,color);
        v(output,x+dx-ix,y+dy-iy,z+dz-iz,u+.5f,.5f,color);
        v(output,x+dx+ix,y+dy+iy,z+dz+iz,u+.5f,0,color);
        v(output,x-dx+ix,y-dy+iy,z-dz+iz,u,0,color);
        if(carried){
            // A small centre follows the hand instead of assuming a fixed bearing.
            dx*=.35f;dy*=.35f;dz*=.35f;ix*=.35f;iy*=.35f;iz*=.35f;
            v(output,x-dx-ix,y-dy-iy,z-dz-iz,u,1,color);
            v(output,x+dx-ix,y+dy-iy,z+dz-iz,u+.5f,1,color);
            v(output,x+dx+ix,y+dy+iy,z+dz+iz,u+.5f,.5f,color);
            v(output,x-dx+ix,y-dy+iy,z-dz+iz,u,.5f,color);
        }else{
            float ex=(float)(p.x-eye.x),ey=(float)(p.y-eye.y),ez=(float)(p.z-eye.z);
            pane(output,ex,ey,ez,a.depth,h,a.width,Math.signum(-ex),0,strength,u);
            pane(output,ex,ey,ez,a.width,h,a.depth,0,Math.signum(-ez),strength,u);
        }
        return true;
    }
    static void draw(RenderLevelStageEvent e,ClientLevel world){
        if(!ready)return;
        try{
            var camera=e.getCamera();
            Vec3 eye=camera.getPosition();
            if(!within(eye.x,eye.z)||eye.y<32||eye.y>208)return;
            camera.rotation().transform(right.set(1,0,0));
            camera.rotation().transform(up.set(0,1,0));
            long now=world.getGameTime();
            nearby(world,eye,now);
            int models=0,vanilla=0,live=0;
            BufferBuilder b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            for(Lamp a:fixed)if(paint(a,e,world,eye,now,b))models++;
            for(Lamp a:blocks)if(paint(a,e,world,eye,now,b))vanilla++;
            for(Lamp a:moving)if(paint(a,e,world,eye,now,b))live++;
            MeshData mesh=b.build();
            if(mesh==null)return;
            if(TRACE&&now>=traceAt){
                LOG.info("NORTH GLOW fixed={} vanilla={} moving={} tick={}",models,vanilla,live,now);
                traceAt=now+20;
            }
            if(buffer==null)buffer=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.enableBlend();
            // Screen blend approaches white smoothly, preserving texture and the dark metal frame.
            RenderSystem.blendFuncSeparate(GL_ONE,GL_ONE_MINUS_SRC_COLOR,GL_ZERO,GL_ONE);
            try{
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0,GLOW);
                buffer.bind();buffer.upload(mesh);
                buffer.drawWithShader(e.getModelViewMatrix(),e.getProjectionMatrix(),RenderSystem.getShader());
            }finally{
                VertexBuffer.unbind();
                RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();RenderSystem.depthMask(true);
            }
        }catch(Exception ex){fail(ex);}
        finally{moving.clear();}
    }
    private static long traceAt;
}
