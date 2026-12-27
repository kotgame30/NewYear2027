package fw.orangery;

import java.util.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import static fw.orangery.NorthAssets.*;
import static fw.orangery.NorthRender.*;

/** A magnifying glass in the middle bay. The two side bays remain direct, full-depth
 * sight lines. This pass uses the actual court floor blocks, tree and three mirror
 * placements. No image, mob, simulated encounter or extra world geometry is spawned.
 */
final class CourtLens {
    private static final List<Place> architecture=new ArrayList<>(),fixtures=new ArrayList<>(),mirrors=new ArrayList<>();
    private static final Vec3 centre=new Vec3(2168.5,65,-2831.5);
    private static final AABB window=new AABB(2164.9,133,-2828,2172.1,140.8,-2820);
    private static VertexBuffer court,sleeper,lights;
    private static Model resting;
    private static final net.minecraft.resources.ResourceLocation skin=
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("fwnocturne","textures/m5.png");
    private static final VertexBuffer[] glass=new VertexBuffer[3];
    private static int flags=-1;
    static void clear(){
        if(court!=null)court.close();
        if(sleeper!=null)sleeper.close();
        if(lights!=null)lights.close();
        court=sleeper=lights=null;resting=null;
        fixtures.clear();
        for(int i=0;i<3;i++){if(glass[i]!=null)glass[i].close();glass[i]=null;}
        flags=-1;architecture.clear();mirrors.clear();
    }
    static void index(List<Place> placements,Model figure){
        if(Minecraft.getInstance().getResourceManager().getResource(skin).isPresent())resting=figure;
        for(Place p:placements){
            if(p.y()>76||p.y()<64||Math.hypot(p.x()-centre.x,p.z()-centre.z)>25.4)continue;
            String name=p.model().name();
            if(name.equals("lean_whole"))mirrors.add(p);
            if(name.equals("nightpost"))fixtures.add(p);
            if(name.equals("winter_elm")||name.startsWith("flare_")||name.equals("island_edge")||name.equals("orbital"))architecture.add(p);
        }
    }
    private static void add(BufferBuilder target,Place p,Model m,int light){
        if(m==null)return;
        Matrix4f base=p.base(new Matrix4f(),centre.x,centre.y,centre.z),local=new Matrix4f(),matrix=new Matrix4f();
        for(int i=0;i<m.parts().length;i++){
            pose(local,m,null,-1,i);
            emit(target,m.parts()[i],base.mul(local,matrix),light,m.name());
        }
    }
    private static void tile(BufferBuilder b,float x,float y,float z,float u,float v,int light){
        b.addVertex(x,y,z,-1,u,v,OverlayTexture.NO_OVERLAY,light,0,1,0);
    }
    private static VertexBuffer floor(RenderType type,int light){
        var level=Minecraft.getInstance().level;
        try(var raw=new ByteBufferBuilder(2097152)){
            var b=new BufferBuilder(raw,type.mode(),type.format());
            for(int x=-25;x<=25;x++)for(int z=-25;z<=25;z++){
                if(x*x+z*z>25*25)continue;
                var pos=new BlockPos(2168+x,64,-2832+z);
                var state=level.getBlockState(pos);
                if(state.isAir())continue;
                var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                boolean snow=id.contains("snow")||level.getBlockState(pos.above()).is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK);
                int ix=snow?13:id.contains("oxidiz")?9:id.contains("copper")?10:id.contains("deepslate")?2:id.contains("brick")?1:0;
                float u=(ix%6+.042f)/6f,v=(ix/6+.042f)/6f;
                float y=snow?.085f:0;
                tile(b,x-.5f,y,z-.5f,u,v,light);tile(b,x-.5f,y,z+.5f,u,v+.07f,light);
                tile(b,x+.5f,y,z+.5f,u+.07f,v+.07f,light);tile(b,x+.5f,y,z-.5f,u+.07f,v,light);
            }
            for(Place p:architecture)add(b,p,p.model(),light);
            return upload(b);
        }
    }
    static void draw(RenderLevelStageEvent e,Vec3 eye,Scoreboard board,Objective o){
        if(o==null||mirrors.size()!=3||!e.getFrustum().isVisible(window))return;
        int state=0;
        for(int j=0;j<mirrors.size();j++)if(Afterglow.flag(board,o,mirrors.get(j).flag()))state|=1<<j;
        if(Afterglow.flag(board,o,"heat"))state|=8;
        if(Afterglow.flag(board,o,"solved"))state|=16;
        int light=LightTexture.pack((state&16)!=0?15:(state&8)!=0?11:8,5);
        // Inclined like the large reflectors below. True parallax when walking across the bay.
        var view=new Matrix4f(e.getModelViewMatrix())
                .translate((float)(2168.5-eye.x),(float)(136.48-eye.y),(float)(-2824.06-eye.z))
                .rotateX(-.76f).rotateY(-1.5707964f).scale(.128f);
        var type=RenderType.entityCutout(WINTER);
        type.setupRenderState();
        try{
            if(court==null||(flags&24)!=(state&24)){
                if(court!=null)court.close();
                court=floor(type,light);
            }
            court.bind();court.drawWithShader(view,e.getProjectionMatrix(),RenderSystem.getShader());
        }finally{VertexBuffer.unbind();type.clearRenderState();}
        type=RenderType.entityCutout(ATLAS);
        type.setupRenderState();
        try{
            if(!fixtures.isEmpty()){
                if(lights==null||(flags&24)!=(state&24)){
                    if(lights!=null)lights.close();
                    try(var raw=new ByteBufferBuilder(131072)){
                        var b=new BufferBuilder(raw,type.mode(),type.format());
                        for(var p:fixtures)add(b,p,p.model(),light);
                        lights=upload(b);
                    }
                }
                lights.bind();lights.drawWithShader(view,e.getProjectionMatrix(),RenderSystem.getShader());
            }
            for(int i=0;i<3;i++){
                var p=mirrors.get(i);
                if(glass[i]==null||((state^flags)&(24|(1<<i)))!=0){
                    if(glass[i]!=null)glass[i].close();
                    try(var raw=new ByteBufferBuilder(131072)){
                        var b=new BufferBuilder(raw,type.mode(),type.format());
                        add(b,p,(state&(1<<i))==0?p.model():p.alt(),light);
                        glass[i]=upload(b);
                    }
                }
                glass[i].bind();glass[i].drawWithShader(view,e.getProjectionMatrix(),RenderSystem.getShader());
            }
        }finally{VertexBuffer.unbind();type.clearRenderState();}
        if(resting!=null&&Afterglow.flag(board,o,"atRest")){
            type=RenderType.entityCutout(skin);
            type.setupRenderState();
            try{
                if(sleeper==null){
                    try(var raw=new ByteBufferBuilder(524288)){
                        var b=new BufferBuilder(raw,type.mode(),type.format());
                        // Same root coordinate as the first legal W11 spawn.
                        var at=new Matrix4f().translation(12,.045f,0);
                        for(var part:resting.parts())emit(b,part,at,LightTexture.pack(11,5));
                        sleeper=upload(b);
                    }
                }
                sleeper.bind();sleeper.drawWithShader(view,e.getProjectionMatrix(),RenderSystem.getShader());
            }finally{VertexBuffer.unbind();type.clearRenderState();}
        }
        flags=state;
    }
}
