package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.*;
import java.util.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid="frosttheatre",value=Dist.CLIENT)
public final class SnowRenderer implements BlockEntityRenderer<SnowDecor.Prop> {
    @SubscribeEvent public static void crossways(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        Scenery.theatre(e);
        Scenery.passages(e);
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerBlockEntityRenderer(SnowDecor.type(),context->new SnowRenderer());
    }
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath("frosttheatre","decor/atlas.png");
    // xyz bits at the four UV corners of each face in supplied Blender order.
    static final int[][] FACES={{3,2,0,1},{6,7,5,4},{2,6,4,0},{7,3,1,5},{0,4,5,1},{6,2,3,7}};
    static final int[][] NORMAL={{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,-1,0},{0,1,0}};
    private static final int[] ORDER={0,3,2,1};
    // Short, non-solid mount touching the ceiling chain. Packed once per installed size.
    private record Fitting(int size,float[][][] faces){}
    private static final Map<SnowRig,List<Fitting>> MOUNTS=mounts();
    private static Map<SnowRig,List<Fitting>> mounts(){
        var out=new IdentityHashMap<SnowRig,List<Fitting>>();
        record Key(String code,int size){}
        var input=new LinkedHashMap<Key,List<SnowRig.Box>>();
        try(var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                SnowRenderer.class.getResourceAsStream("/assets/frosttheatre/decor/bridles.tsv")),java.nio.charset.StandardCharsets.US_ASCII))){
            for(String s;(s=in.readLine())!=null;){
                String[] r=s.split("\\t");
                var key=new Key(r[0],Integer.parseInt(r[1]));
                input.computeIfAbsent(key,k->new ArrayList<>()).add(new SnowRig.Box(
                    Float.parseFloat(r[3]),Float.parseFloat(r[4]),Float.parseFloat(r[5]),
                    Float.parseFloat(r[6]),Float.parseFloat(r[7]),Float.parseFloat(r[8]),Integer.parseInt(r[2]),63));
            }
        }catch(IOException error){throw new UncheckedIOException(error);}
        input.forEach((key,arr)->{
            var b=new SnowRig.Bone("socket",arr.toArray(SnowRig.Box[]::new));
            out.computeIfAbsent(Objects.requireNonNull(SnowRig.find(key.code())),k->new ArrayList<>())
                .add(new Fitting(key.size(),pack(new SnowRig.Bone[]{b})));
        });
        return out;
    }
    static float[][][] hanger(SnowRig rig,float scale){
        var fits=MOUNTS.get(rig);
        if(fits!=null)for(int i=0;i<fits.size();i++){
            var fit=fits.get(i);
            if(fit.size()==Math.round(scale*1000))return fit.faces();
        }
        return null;
    }
    private final Map<SnowRig,float[][][]> cache=new IdentityHashMap<>();
    private final Matrix4f bone=new Matrix4f(),model=new Matrix4f();
    private final Vector3f normal=new Vector3f();
    private float[] work=new float[0];

    @Override public int getViewDistance(){return 160;}
    @Override public AABB getRenderBoundingBox(SnowDecor.Prop prop){
        return prop.rig!=null&&(prop.rig.code.equals("02_03")||prop.rig.code.equals("03_02"))
            ?prop.bounds.inflate(3,1,2):prop.bounds;
    }
    @Override public void render(SnowDecor.Prop prop,float partial,PoseStack ps,MultiBufferSource buffers,int light,int overlay){
        var rig=prop.rig;
        if(rig==null||prop.getLevel()==null)return;
        var packed=cache.computeIfAbsent(rig,SnowRenderer::pack);
        if(work.length<rig.rest.length)work=new float[rig.rest.length];
        var pose=prop.motion==null?rig.rest:prop.motion.sample(prop.age(partial),work);
        ps.pushPose();
        try{
            ps.translate(.5,0,.5);
            LanternLight.carrier(prop,pose);
            if(prop.motion!=null&&"part".equals(prop.motion.name())){
                float amount=Math.clamp((float)(prop.age(partial)/prop.motion.ticks()),0,1);
                if(amount>0)wings(ps.last(),buffers.getBuffer(RenderType.entityTranslucent(ATLAS)),amount,overlay);
            }
            if(rig.code.equals("02_03")||rig.code.equals("03_02"))
                KeyFaces.draw(this,prop,ps,buffers.getBuffer(RenderType.entityCutout(ATLAS)),light,overlay);
            if(prop.turn!=0)ps.mulPose(Axis.YP.rotationDegrees(-90*prop.turn));
            ps.scale(prop.scale,prop.scale,prop.scale);
            var pen=buffers.getBuffer(RenderType.entityCutout(ATLAS));
            int fill=LightTexture.pack(Math.max(8,LightTexture.block(light)),LightTexture.sky(light));
            boolean lamp=rig.code.equals("02_03");
            float power=lamp?illumination(prop.motion,prop.age(partial)):0;
            boolean high=prop.throwLength()==7;
            draw(ps.last(),pen,pose,packed,fill,overlay,power,high);
            var socket=hanger(rig,prop.scale);
            if(socket!=null)draw(ps.last(),pen,rig.rest,socket,fill,overlay);
            if(power>.01f){
                var ray=buffers.getBuffer(RenderType.entityTranslucent(ATLAS));
                beam(ps.last(),ray,rig,pose,prop.scale,high,power,overlay);
            }
        }finally{ps.popPose();}
    }

    /** Immutable arrays shared by all occurrences of each rig. Sort by bone/face
     * so normal transforms are paid once per direction, not per cuboid or vertex. */
    static float[][][] pack(SnowRig rig){
        return pack(rig.bones);
    }
    static float[][][] pack(SnowRig.Bone[] bones){
        var result=new float[bones.length][6][];
        for(int i=0;i<bones.length;i++){
            var cubes=bones[i].boxes();
            for(int f=0;f<6;f++){
                int count=0;
                for(var b:cubes)if((b.mask()&(1<<f))!=0)count++;
                float[] target=result[i][f]=new float[count*21];
                int index=0;
                for(var b:cubes){
                    if((b.mask()&(1<<f))==0)continue;
                    float left=(b.tile()&7)*16,top=(b.tile()>>3)*16;
                    target[index++]=(b.tile()==16||b.tile()==17)?1:b.tile()==31?2:0;
                    float uw=Math.clamp((f<2||f>3?b.x1()-b.x0():b.z1()-b.z0())*16,1.05f,15.3f);
                    float vh=Math.clamp((f>3?b.z1()-b.z0():b.y1()-b.y0())*16,1.05f,15.3f);
                    for(int corner:ORDER){
                        int bits=FACES[f][corner];
                        target[index++]=(bits&1)==0?b.x0():b.x1();
                        target[index++]=(bits&2)==0?b.y0():b.y1();
                        target[index++]=(bits&4)==0?b.z0():b.z1();
                        target[index++]=(left+((corner==0||corner==3)?.35f:.35f+uw))/128;
                        target[index++]=(top+(corner<2?.35f:.35f+vh))/64;
                    }
                }
            }
        }
        return result;
    }

    void draw(PoseStack.Pose root,VertexConsumer pen,float[] p,float[][][] packed,int light,int overlay){
        draw(root,pen,p,packed,light,overlay,0,true);
    }
    void draw(PoseStack.Pose root,VertexConsumer pen,float[] p,float[][][] packed,int light,int overlay,float power,boolean high){
        for(int i=0;i<packed.length;i++){
            int t=i*12;
            bone.set(p[t],p[t+4],p[t+8],0,p[t+1],p[t+5],p[t+9],0,p[t+2],p[t+6],p[t+10],0,p[t+3],p[t+7],p[t+11],1);
            root.pose().mul(bone,model);
            for(int f=0;f<6;f++){
                float[] q=packed[i][f];
                if(q.length==0)continue;
                int[] n=NORMAL[f];
                bone.transformDirection(n[0],n[1],n[2],normal);
                if(normal.lengthSquared()<.000001f)continue;
                normal.normalize();
                int tone=Math.round(230+24*normal.y);
                int color=0xff000000|tone*0x010101;
                root.transformNormal(normal,normal);
                for(int j=0;j<q.length;j+=21){
                    boolean active=q[j]==2&&power>.025;
                    boolean hot=q[j]==1||active;
                    int lum=hot?LightTexture.FULL_BRIGHT:light;
                    float du=active?(high?-112f:-96f)/128:0;
                    float dv=active?-16f/64:0;
                    int paint=active?0xff000000|(Math.round(78+177*power)*0x10101):hot?-1:color;
                    for(int k=j+1;k<j+21;k+=5){
                        float x=q[k],y=q[k+1],z=q[k+2];
                        pen.addVertex(
                            model.m00()*x+model.m10()*y+model.m20()*z+model.m30(),
                            model.m01()*x+model.m11()*y+model.m21()*z+model.m31(),
                            model.m02()*x+model.m12()*y+model.m22()*z+model.m32(),
                            paint,q[k+3]+du,q[k+4]+dv,overlay,lum,normal.x,normal.y,normal.z);
                    }
                }
            }
        }
    }

    static float illumination(SnowRig.Clip clip,double age){
        if(clip==null)return 0;
        float t=Math.clamp((float)(age/clip.ticks()),0,1);
        t=t*t*(3-2*t);
        return switch(clip.name()){
            case "power_on" -> t;
            case "power_off" -> 1-t;
            default -> 0;
        };
    }

    // One frustum with a thin inner core and three stepped pools of light.
    // The target face is 6.5 or 7.5 blocks in front of the centre of the base.
    private static final float[] COS=new float[17],SIN=new float[17];
    static{
        for(int i=0;i<16;++i){
            COS[i]=(float)Math.cos(i*Math.PI/8);
            SIN[i]=(float)Math.sin(i*Math.PI/8);
        }
        COS[16]=1;SIN[16]=0;
    }
    void beam(PoseStack.Pose root,VertexConsumer pen,SnowRig rig,float[] pose,float scale,boolean high,float power,int overlay){
        // Lens centre is transformed by the very same sampled child bone as the rim.
        int k=12*rig.bone("lens");
        float ly=7.4f*.165f,lz=(4.32f-.125f)*.165f;
        float x=pose[k+1]*ly+pose[k+2]*lz+pose[k+3];
        float y=pose[k+5]*ly+pose[k+6]*lz+pose[k+7];
        float z=pose[k+9]*ly+pose[k+10]*lz+pose[k+11];
        float v=3.5f/scale,w=(high?6.484f:7.484f)/scale;
        float u=high?.0625f:.1875f;
        model.set(root.pose());
        for(int r=0;r<2;r++){
            float r0=(.12f+.21f*power)*(r==0?1:.52f);
            float r1=(.53f+.52f*power)/scale*(r==0?1:.55f);
            int c=(Math.round((r==0?42:28)*power)<<24)|0xffffff;
            for(int i=0;i<16;i++){
                photon(pen,x+r0*COS[i],y+r0*SIN[i],z,c,u,overlay);
                photon(pen,x+r0*COS[i+1],y+r0*SIN[i+1],z,c,u,overlay);
                photon(pen,r1*COS[i+1],v+r1*SIN[i+1],w,c,u,overlay);
                photon(pen,r1*COS[i],v+r1*SIN[i],w,c,u,overlay);
            }
        }
        // Five horizontal stripes per pool keep the silhouette pixelated.
        for(int r=0;r<3;r++){
            float d=(.54f+.59f*power)*(1-.29f*r)/scale;
            int c=(Math.round((84+r*35)*power)<<24)|0xffffff;
            float depth=w-.004f*r;
            for(int i=-2;i<=2;i++){
                float half=d*(Math.abs(i)==2?.63f:i==0?1:.92f);
                float low=v+d*(i-.5f)*.4f,top=v+d*(i+.5f)*.4f;
                photon(pen,-half,low,depth,c,u,overlay);
                photon(pen,-half,top,depth,c,u,overlay);
                photon(pen,half,top,depth,c,u,overlay);
                photon(pen,half,low,depth,c,u,overlay);
            }
        }
    }
    /** Four soft paths from the moving curtain cue. They terminate outside the
     * playable centre. No moving targets, luminous damage circles or screen wash. */
    private void wings(PoseStack.Pose root,VertexConsumer pen,float amount,int overlay){
        model.set(root.pose());
        for(int i=0;i<4;i++){
            boolean rear=i>=2;
            float strength=Math.clamp(amount*1.6f-i*.2f,0,1);
            if(strength==0)continue;
            strength=strength*strength*(3-2*strength);
            float sign=i%2==0?1:-1;
            float x=sign*(rear?11.49f:10.54f),y=10.91f,z=rear?3.29f:18.71f;
            float tx=sign*(rear?8.37f:7.51f),tz=rear?7.34f:14.66f;
            float u=rear?.0625f:.1875f;
            float r0=.108f+.228f*strength,r1=.612f+1.052f*strength;
            int a=(Math.round(strength*31)<<24)|0xffffff;
            int b=(Math.round(strength*10)<<24)|0xffffff;
            for(int j=0;j<16;j++){
                photon(pen,x+r0*COS[j+1],y,z+r0*SIN[j+1],a,u,overlay);
                photon(pen,x+r0*COS[j],y,z+r0*SIN[j],a,u,overlay);
                photon(pen,tx+r1*COS[j],.041f,tz+r1*SIN[j],b,u,overlay);
                photon(pen,tx+r1*COS[j+1],.041f,tz+r1*SIN[j+1],b,u,overlay);
            }
            // A feathered spill, deliberately fainter than the boss telegraphs.
            for(int j=-3;j<=3;j++){
                float half=r1*(Math.abs(j)==3?.52f:Math.abs(j)==2?.808f:1);
                int c=(Math.round(strength*(28-3*Math.abs(j)))<<24)|0xffffff;
                float north=tz+(j-.5f)*r1*.291f,south=tz+(j+.5f)*r1*.291f;
                photon(pen,tx-half,.021f,north,c,u,overlay);
                photon(pen,tx-half,.021f,south,c,u,overlay);
                photon(pen,tx+half,.021f,south,c,u,overlay);
                photon(pen,tx+half,.021f,north,c,u,overlay);
            }
        }
    }
    private void photon(VertexConsumer v,float x,float y,float z,int color,float u,int overlay){
        v.addVertex(model.m00()*x+model.m10()*y+model.m20()*z+model.m30(),
                    model.m01()*x+model.m11()*y+model.m21()*z+model.m31(),
                    model.m02()*x+model.m12()*y+model.m22()*z+model.m32(),
                    color,u,.625f,overlay,LightTexture.FULL_BRIGHT,0,1,0);
    }
}
