package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.*;
import java.util.*;
import org.joml.Matrix3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Local optical scatter. The original sprites, solid fixtures, light map, torch colours,
 * camera settings and block light are untouched. One depth-tested, additive batch.
 */
@EventBusSubscriber(modid="frosttheatre",value=Dist.CLIENT)
public final class LanternLight {
    private static final boolean ACTIVE=!"false".equalsIgnoreCase(System.getProperty("frost.theatre.lanterns"));
    private static final RenderType GLOW=RenderType.eyes(ResourceLocation.fromNamespaceAndPath("frosttheatre","decor/falloff.png"));
    private static final class Bulb {
        BlockPos source;
        double x,y,z;
        boolean cold;
        float glass;
        AABB volume;
        Matrix3f pane;
        int mask;
        void align(Wick f,float scale){
            mask=f.mask;
            if(pane==null)pane=new Matrix3f();
            pane.set(basis).scale(scale*f.rx,scale*f.ry,scale*f.rz);
        }
        void at(BlockPos p,double x,double y,double z,boolean cold,float radius){
            this.source=p;this.x=x;this.y=y;this.z=z;this.cold=cold;this.glass=radius;
        }
    }
    private static final class Index {
        static final Bulb[] FIXED=read();
        private static Bulb[] read(){
            try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(
                    LanternLight.class.getResourceAsStream("/assets/frosttheatre/decor/lanterns.bin"))))){
                if(in.readInt()!=0x474c4f31)throw new IOException("Unknown theatre lamp index");
                var lights=new Bulb[in.readUnsignedShort()];
                for(int i=0;i<lights.length;i++){
                    var p=SnowPlay.at(in.readShort(),in.readShort(),in.readShort());
                    int style=in.readUnsignedByte();
                    var b=lights[i]=new Bulb();
                    b.at(p,p.getX()+.5,p.getY()+((style&2)!=0?4.5:3.5)/16,p.getZ()+.5,(style&1)!=0,.207f);
                    b.volume=new AABB(p).inflate(1.02);
                }
                if(in.read()!=-1)throw new IOException("Damaged theatre lamp index");
                return lights;
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        }
    }
    private static final Bulb[] stage=new Bulb[160];
    private static int used;
    private static final Matrix3f basis=new Matrix3f();
    private static void add(BlockPos origin,double dx,double dy,double dz,Wick wick,float scale){
        if(!ACTIVE||used==stage.length)return;
        if(stage[used]==null)stage[used]=new Bulb();
        var bulb=stage[used++];
        bulb.at(origin,origin.getX()+.5+dx,origin.getY()+dy,origin.getZ()+.5+dz,wick.cold,wick.glass*scale);
        if(!wick.cold)bulb.align(wick,scale);
    }
    record Wick(int offset,float x,float y,float z,float glass,boolean cold,float rx,float ry,float rz,int mask){}
    private static final Wick[] NONE={};
    private static final Map<SnowRig,Wick[]> lanterns=new IdentityHashMap<>();
    private static Wick core(int offset,SnowRig.Box b){
        float width=b.x1()-b.x0(),h=b.y1()-b.y0(),depth=b.z1()-b.z0();
        if((b.tile()!=16&&b.tile()!=17)||h<.304f||width<.144f||depth<.155f||width>.82f)return null;
        return new Wick(offset,(b.x1()+b.x0())*.5f,(b.y1()+b.y0())*.5f,(b.z1()+b.z0())*.5f,
                Math.clamp(Math.max(width,depth)*.55f,.134f,.367f),b.tile()==17,
                width*.5f,h*.5f,depth*.5f,b.mask());
    }
    private static Wick[] panes(SnowRig rig){
        if(!switch(rig.code){case "00_01","00_03","00_05","02_04","04_02"->true;default->false;})return NONE;
        List<Wick> list=new ArrayList<>();
        for(int i=0;i<rig.bones.length;i++)for(var b:rig.bones[i].boxes()){
            Wick u=core(i*12,b);if(u!=null)list.add(u);
        }
        return list.toArray(Wick[]::new);
    }
    static void carrier(SnowDecor.Prop prop,float[] bone){
        if(!ACTIVE)return;
        for(var f:lanterns.computeIfAbsent(prop.rig,LanternLight::panes)){
            int a=f.offset;
            float x=bone[a]*f.x+bone[a+1]*f.y+bone[a+2]*f.z+bone[a+3];
            float y=bone[a+4]*f.x+bone[a+5]*f.y+bone[a+6]*f.z+bone[a+7];
            float z=bone[a+8]*f.x+bone[a+9]*f.y+bone[a+10]*f.z+bone[a+11];
            float dx=switch(prop.turn){case 1->-z;case 2->-x;case 3->z;default->x;};
            float dz=switch(prop.turn){case 1->x;case 2->-z;case 3->-x;default->z;};
            if(!f.cold)basis.set(bone[a],bone[a+4],bone[a+8],bone[a+1],bone[a+5],bone[a+9],
                    bone[a+2],bone[a+6],bone[a+10]).rotateLocalY((float)Math.toRadians(-90*prop.turn));
            add(prop.getBlockPos(),dx*prop.scale,y*prop.scale,dz*prop.scale,f,prop.scale);
        }
    }
    static Wick[] trim(SnowRig.Box[] boxes,int motion){
        if(!ACTIVE||(motion&127)>1)return NONE;
        List<Wick> list=null;
        for(var b:boxes){
            var wick=core(0,b);
            if(wick==null)continue;
            if(list==null)list=new ArrayList<>();
            list.add(wick);
        }
        return list==null?NONE:list.toArray(Wick[]::new);
    }
    static void trim(BlockPos anchor,Wick[] panes,float x,float y,float z,float yaw,float roll,float pitch,float scale){
        if(panes.length==0)return;
        double a=Math.toRadians(yaw),b=Math.toRadians(roll),c=Math.toRadians(pitch);
        double ca=Math.cos(a),sa=Math.sin(a),cb=Math.cos(b),sb=Math.sin(b),cc=Math.cos(c),sc=Math.sin(c);
        basis.rotationY((float)a).rotateZ((float)b).rotateX((float)c);
        for(var v:panes){
            double r=v.y*cc-v.z*sc,d=v.z*cc+v.y*sc;
            double u=v.x*cb-r*sb,h=r*cb+v.x*sb;
            add(anchor,x+(u*ca+d*sa)*scale,y+h*scale,z+(d*ca-u*sa)*scale,v,scale);
        }
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer out,float x,float y,int color,int u,int v){
        out.addVertex(pose.pose(),x,y,0).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0,0,1);
    }
    // A small pale core belongs on the glass, never across its wooden muntins.
    // Reuse the sampled half axes of each pane. The original frame writes depth
    // before this light pass, so a moving post or a wire still shades the wick.
    private static void kindle(PoseStack pose,VertexConsumer out,Bulb lamp,double x,double y,double z,double gain){
        if(gain<=.005)return;
        var a=lamp.pane;
        int color=0xff000000|((int)(51*gain)<<16)|((int)(56*gain)<<8)|(int)(80*gain);
        // Dot with each outward half-axis. Submit at most three visible faces.
        for(int i=0;i<3;i++){
            int axis=i==0?2:i-1;
            double vx=a.get(axis,0),vy=a.get(axis,1),vz=a.get(axis,2);
            double projected=x*vx+y*vy+z*vz;
            if(Math.abs(projected)<=vx*vx+vy*vy+vz*vz)continue;
            int face=i*2+(projected<0?1:0);
            if((lamp.mask&(1<<face))==0)continue;
            // Keep the offset inside the trim, even on a miniature.
            var matrix=pose.last().pose();
            for(int j=0;j<4;j++){
                int bits=SnowRenderer.FACES[face][(-j)&3];
                float sx=(bits&1)==0?-1:1,sy=(bits&2)==0?-1:1,sz=(bits&4)==0?-1:1;
                float px=a.m00()*sx+a.m10()*sy+a.m20()*sz;
                float py=a.m01()*sx+a.m11()*sy+a.m21()*sz;
                float pz=a.m02()*sx+a.m12()*sy+a.m22()*sz;
                // Preserve UV corners so the centre fades into the edge of each pane.
                out.addVertex(matrix,(float)x+px*1.004f,(float)y+py*1.004f,(float)z+pz*1.004f)
                    .setColor(color).setUv(j<2?.454f:.546f,j==0||j==3?.454f:.546f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,0,1);
            }
        }
    }
    private static void paint(RenderLevelStageEvent e,Minecraft mc,Bulb lamp,boolean fixed,Vec3 eye,VertexConsumer out){
        double x=lamp.x-eye.x,y=lamp.y-eye.y,z=lamp.z-eye.z;
        double d2=x*x+y*y+z*z;
        if(d2>=44*44||d2<.35)return;
        if(fixed){
            if(!e.getFrustum().isVisible(lamp.volume)||!mc.level.hasChunkAt(lamp.source))return;
            if(!mc.level.getBlockState(lamp.source).is(lamp.cold?Blocks.SOUL_LANTERN:Blocks.LANTERN))return;
        }
        // Cut the entire glow when the glass itself is hidden. Depth testing also clips the
        // halo against a nearer jamb. Models with multiple collision cells share an origin.
        var hit=mc.level.clip(new ClipContext(eye,new Vec3(lamp.x,lamp.y,lamp.z),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        if(hit.getType()==HitResult.Type.BLOCK&&!hit.getBlockPos().equals(lamp.source)
            &&(fixed||!SnowDecor.origin(mc.level,hit.getBlockPos()).equals(lamp.source)))return;
        double dist=Math.sqrt(d2);
        double gain=Math.clamp((44-dist)/12.,0,1)*Math.clamp((dist-.59)/1.31,0,1);
        // Keep the frame visible at arm's length. No animation on a static wick.
        double core=!fixed&&!lamp.cold?Math.clamp((26-dist)/11.,0,1):0;
        if(core>0)kindle(e.getPoseStack(),out,lamp,x,y,z,gain*core);
        int warm=(int)((125-23*core)*gain),green=(int)((72-8*core)*gain),blue=(int)(25*gain);
        int color=lamp.cold?0xff000000|blue<<16|(int)(89*gain)<<8|(int)(115*gain)
                :0xff000000|warm<<16|green<<8|blue;
        float r=(float)(.584+lamp.glass*2.08+Math.min(dist,26)*.008);
        double shift=1-Math.min(dist*.23,lamp.glass*1.295+.017)/dist;
        var ps=e.getPoseStack();
        ps.pushPose();
        ps.translate(x*shift,y*shift,z*shift);
        ps.mulPose(e.getCamera().rotation());
        var m=ps.last();
        vertex(m,out,-r,-r,color,0,1);vertex(m,out,r,-r,color,1,1);
        vertex(m,out,r,r,color,1,0);vertex(m,out,-r,r,color,0,0);
        ps.popPose();
    }
    @SubscribeEvent public static void scatter(RenderLevelStageEvent e){
        if(!ACTIVE||e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        int n=used;used=0;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD||mc.player==null)return;
        Vec3 eye=e.getCamera().getPosition();
        var base=SnowPlay.BASE;
        if(Math.abs(eye.x-base.getX()-53)>120||Math.abs(eye.z-base.getZ()+27)>118||eye.y< -77||eye.y>123)return;
        var batch=mc.renderBuffers().bufferSource();
        var out=batch.getBuffer(GLOW);
        for(var bulb:Index.FIXED)paint(e,mc,bulb,true,eye,out);
        for(int i=0;i<n;i++)paint(e,mc,stage[i],false,eye,out);
        batch.endBatch(GLOW);
    }
    private LanternLight(){}
}
