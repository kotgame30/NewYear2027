package frostbases.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/**
 * Moving subassemblies in the world. The same small parts are used by
 * hundreds of devices, sometimes dozens of times in a single animation.
 * Cache the immutable mesh in draw order, never a camera or a light level.
 * No simplification of nearby parts, textures, animation or silhouettes.
 */
final class FacingMesh {
    private static volatile Map<BakedModel,FacingMesh> cache=new IdentityHashMap<>();
    private static final Direction[] DIRECTIONS=Direction.values();

    static void invalidate(){
        // A resource reload can replace every atlas coordinate.
        cache=new IdentityHashMap<>();
    }

    static void draw(BlockEntity node,ModelResourceLocation ref,PoseStack.Pose layer,
                     MultiBufferSource buffers,int light,int overlay){
        draw(node,ref,layer,buffers,light,overlay,1,1,1);
    }

    static void draw(BlockEntity node,ModelResourceLocation ref,PoseStack.Pose layer,
                     MultiBufferSource buffers,int light,int overlay,float r,float g,float b){
        var game=Minecraft.getInstance();
        var model=game.getModelManager().getModel(ref);
        var pen=buffers.getBuffer(Sheets.cutoutBlockSheet());
        // Honour other renderers, custom models, damage overlays, virtual
        // worlds and off-thread renderers through their normal entry point.
        if(model.getClass()!=SimpleBakedModel.class || pen.getClass()!=BufferBuilder.class ||
           game.level==null || game.level!=node.getLevel() || !RenderSystem.isOnRenderThread()){
            game.getBlockRenderer().getModelRenderer().renderModel(layer,pen,node.getBlockState(),
                model,r,g,b,light,overlay);
            return;
        }
        var mesh=cache.computeIfAbsent(model,FacingMesh::new);
        mesh.emit(layer,pen,light,overlay,r,g,b,Math.abs(RenderSystem.getProjectionMatrix().m23())>.5f);
    }

    /** The hand renderer requests only the unculled list of a loose tool.
     * Enchanted, tinted or sided replacements go back to ItemRenderer. */
    static boolean hand(BakedModel model,PoseStack.Pose layer,VertexConsumer pen,int light,int overlay){
        if(model.getClass()!=SimpleBakedModel.class || pen.getClass()!=BufferBuilder.class ||
                !RenderSystem.isOnRenderThread())return false;
        var mesh=cache.computeIfAbsent(model,FacingMesh::new);
        if(!mesh.handSafe)return false;
        // A hand may be mirrored, bobbing or half way through an equip.
        // Match every vertex and leave all clipping to the game.
        mesh.emit(layer,pen,light,overlay,1,1,1,false);
        return true;
    }

    private final boolean handSafe;
    private final BakedQuad[] quads;
    private final byte[] axes;
    private final float[] planes;
    private final int[] normals;
    private static final int BULK=-1;

    private FacingMesh(BakedModel source){
        // Only exact SimpleBakedModel instances reach here. Their lists
        // depend on side alone. Retain all six lists, then the unculled
        // list, including any duplicates, in ModelBlockRenderer order.
        var list=new ArrayList<BakedQuad>();
        var random=RandomSource.create(42);
        for(var d:DIRECTIONS)list.addAll(source.getQuads(null,d,random,ModelData.EMPTY,null));
        boolean unsided=list.isEmpty();
        list.addAll(source.getQuads(null,null,random,ModelData.EMPTY,null));
        handSafe=unsided && list.stream().noneMatch(BakedQuad::isTinted);
        quads=list.toArray(BakedQuad[]::new);
        axes=new byte[quads.length];
        planes=new float[quads.length];
        normals=new int[quads.length];
        for(int i=0;i<quads.length;i++){
            var q=quads[i];
            normals[i]=BULK;
            if(q.getClass()!=BakedQuad.class)continue;
            int[] v=q.getVertices();
            if(v.length!=32)continue;
            normals[i]=flatNormal(v);
            var d=q.getDirection();
            int a=switch(d.getAxis()){case X->0;case Y->1;case Z->2;};
            if(v[a]!=v[a+8] || v[a]!=v[a+16] || v[a]!=v[a+24])continue;
            int sign=d.getAxisDirection().getStep();
            // Ignore rotated chamfers, folded sheets and ambiguous winding.
            if(!outward(v,a,8,16,sign) || !outward(v,a,16,24,sign))continue;
            axes[i]=(byte)(sign*(a+1));
            planes[i]=value(v,a);
        }
    }

    private static float value(int[] v,int n){return Float.intBitsToFloat(v[n]);}

    private static boolean outward(int[] v,int axis,int b,int c,int sign){
        int u=(axis+1)%3,w=(axis+2)%3;
        float x=value(v,u),y=value(v,w);
        return sign*((value(v,b+u)-x)*(value(v,c+w)-y)-(value(v,b+w)-y)*(value(v,c+u)-x))>1.e-10f;
    }

    // Ordinary 1.21.1 BLOCK quads have four equal packed normals, with
    // zero meaning the pose-transformed face direction. Keep NeoForge's
    // bulk path for baked lighting and vertex-specific data.
    private static int flatNormal(int[] v){
        int n=v[7]&0xffffff;
        for(int i=0;i<32;i+=8)if(v[i+6]!=0 || (v[i+7]&0xffffff)!=n)return BULK;
        return n;
    }

    private record Range(float low,float high){
        static final Range ALL=new Range(Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY);
        // Project the eye on one local axis. The normal column is
        // perpendicular to the other two columns of the model matrix
        // even under a nonuniform scale. Keep 1.25 WORLD blocks for
        // view bob and camera jitter, including on very small parts.
        static Range along(float tx,float ty,float tz,float dx,float dy,float dz,float nx,float ny,float nz){
            float scale=dx*nx+dy*ny+dz*nz;
            if(!(scale>1.e-6f))return ALL;
            float eye=-(tx*nx+ty*ny+tz*nz);
            float margin=1.25f*(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            return new Range((eye-margin)/scale,(eye+margin)/scale);
        }
    }

    private void emit(PoseStack.Pose layer,VertexConsumer pen,int light,int overlay,
                      float r,float g,float b,boolean perspective){
        var m=layer.pose();
        var n=layer.normal();
        float tx=m.m30(),ty=m.m31(),tz=m.m32();
        Range x=Range.ALL,y=Range.ALL,z=Range.ALL;
        if(perspective && m.determinant3x3()>1.e-8f && tx*tx+ty*ty+tz*tz<70*70){
            x=Range.along(tx,ty,tz,m.m00(),m.m01(),m.m02(),n.m00(),n.m01(),n.m02());
            y=Range.along(tx,ty,tz,m.m10(),m.m11(),m.m12(),n.m10(),n.m11(),n.m12());
            z=Range.along(tx,ty,tz,m.m20(),m.m21(),m.m22(),n.m20(),n.m21(),n.m22());
        }
        r=Mth.clamp(r,0,1);g=Mth.clamp(g,0,1);b=Mth.clamp(b,0,1);
        int tint=0xff000000 | (int)(r*255)<<16 | (int)(g*255)<<8 | (int)(b*255);
        var pos=new Vector3f();
        var normal=new Vector3f();
        for(int i=0;i<quads.length;i++){
            float p=planes[i];
            boolean away=switch(axes[i]){
                case -1->p<x.low;case 1->p>x.high;
                case -2->p<y.low;case 2->p>y.high;
                case -3->p<z.low;case 3->p>z.high;
                default->false;
            };
            if(away)continue;
            var q=quads[i];
            int packed=normals[i];
            boolean colored=q.isTinted();
            if(packed==BULK){
                pen.putBulkData(layer,q,colored?r:1,colored?g:1,colored?b:1,1,light,overlay);
                continue;
            }
            // Same position, normal, tint and overlay as putBulkData,
            // without a scratch byte buffer and two arrays per face.
            if(packed==0){
                var d=q.getDirection();
                layer.transformNormal(d.getStepX(),d.getStepY(),d.getStepZ(),normal);
            }else normal.set((byte)packed/127f,(byte)(packed>>8)/127f,(byte)(packed>>16)/127f).mul(n);
            int color=colored?tint:-1;
            var v=q.getVertices();
            for(int j=0;j<32;j+=8){
                m.transformPosition(value(v,j),value(v,j+1),value(v,j+2),pos);
                pen.addVertex(pos.x,pos.y,pos.z,color,value(v,j+4),value(v,j+5),overlay,light,
                    normal.x,normal.y,normal.z);
            }
        }
    }
}
