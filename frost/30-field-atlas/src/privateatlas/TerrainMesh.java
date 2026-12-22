package privateatlas;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import hunternif.mc.impl.atlas.client.TileRenderIterator;
import hunternif.mc.impl.atlas.client.TileTextureMap;
import hunternif.mc.impl.atlas.client.texture.TileTexture;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.joml.Matrix4f;

/**
 * One viewport owned by one open screen. Bake AA's changing iterator into immutable quads grouped by
 * runtime texture. Ink, routes and the player remain live. Never share geometry between a proof and
 * the original, or keep it after the book closes.
 */
final class TerrainMesh implements AutoCloseable {
    private record Patch(int x,int y,int u,int v,int sx,int sz,boolean shade,boolean alpine){}
    private record Batch(ResourceLocation texture,VertexBuffer vertices){}
    private final List<Batch> batches=new ArrayList<>();
    private FolioClient.Layer source;
    private int resourceGeneration,left,top,right,bottom,unit;
    private boolean color,relief,dirty;
    private Overview overview;
    private static final int MARGIN=5;

    void render(GuiGraphics g,Chart c,FolioClient.Layer layer){
        if(layer.content.land.isEmpty()){if(source!=null)close();return;}
        int ax=(c.blockX(c.x)>>4)-1,az=(c.blockZ(c.y)>>4)-1;
        int bx=(c.blockX(c.x+c.w)>>4)+1,bz=(c.blockZ(c.y+c.h)>>4)+1;
        int n=(int)Math.round(c.scale*16);
        boolean broad=n<6||(long)(bx-ax)*(bz-az)>15000;
        boolean stale=source!=layer||resourceGeneration!=MapPigments.generation()
            ||color!=MapPigments.enabled()||relief!=MapRelief.enabled()||(overview!=null)!=broad
            ||!broad&&(dirty||unit!=n||ax<left||az<top||bx>right||bz>bottom);
        if(stale){
            g.flush();close();
            source=layer;source.view=this;resourceGeneration=MapPigments.generation();
            color=MapPigments.enabled();relief=MapRelief.enabled();unit=n;dirty=false;
            if(broad)overview=new Overview(layer,color&&relief);
            else{
                left=ax-MARGIN;top=az-MARGIN;right=bx+MARGIN;bottom=bz+MARGIN;
                tiles();
            }
        }
        if(overview!=null){overview.render(g,c,ax,az,bx,bz,n);return;}
        if(batches.isEmpty())return;
        g.flush();
        var matrix=new Matrix4f(RenderSystem.getModelViewMatrix()).mul(g.pose().last().pose())
            .translate(c.sx(left*16),c.sy(top*16),0);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        try{
            for(var batch:batches){
                boolean pigment=batch.texture!=null;
                if(pigment)RenderSystem.setShaderTexture(0,batch.texture);
                var shader=pigment?GameRenderer.getPositionTexColorShader():GameRenderer.getPositionColorShader();
                batch.vertices.bind();
                batch.vertices.drawWithShader(matrix,RenderSystem.getProjectionMatrix(),shader);
            }
        }finally{
            VertexBuffer.unbind();RenderSystem.disableBlend();
        }
    }

    private void tiles(){
        var world=source.atlas.getWorldData(Minecraft.getInstance().level.dimension());
        var tiles=new TileRenderIterator(world);tiles.setStep(1);tiles.setScope(left,top,right,bottom);
        var groups=new LinkedHashMap<ResourceLocation,List<Patch>>();
        int half=unit/2;
        for(var quartet:tiles)for(var sub:quartet){
            if(sub==null||sub.tile==null||!(TileTextureMap.instance().getTexture(sub) instanceof TileTexture tile))continue;
            var paint=MapPigments.textureFor(tile,sub);
            var position=(ReliefTileAccess)sub;
            int sx=position.frostSampleX(),sz=position.frostSampleZ();
            boolean shade=relief&&paint!=tile&&MapPigments.terrain(sub.tile)
                &&source.heights.height(sx,sz)!=ReliefField.NO_HEIGHT;
            var q=new Patch(sub.x*half,sub.y*half,sub.getTextureU(),sub.getTextureV(),sx,sz,shade,shade&&MapPigments.alpine(sub.tile));
            groups.computeIfAbsent(paint.getTexture(),k->new ArrayList<>()).add(q);
        }
        var h=source.heights;
        for(var group:groups.entrySet()){
            var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            for(var q:group.getValue()){
                int x=q.x,y=q.y;
                float u=q.u/4f,v=q.v/6f;
                int a=255,d=255,e=255,f=255;
                if(q.shade){
                    a=h.lightAt(q.sx,q.sz);d=h.lightAt(q.sx,q.sz+1);
                    e=h.lightAt(q.sx+1,q.sz+1);f=h.lightAt(q.sx+1,q.sz);
                }
                b.addVertex(x,y,0).setUv(u,v).setColor(a,a,a,255);
                b.addVertex(x,y+half,0).setUv(u,v+1f/6f).setColor(d,d,d,255);
                b.addVertex(x+half,y+half,0).setUv(u+.25f,v+1f/6f).setColor(e,e,e,255);
                b.addVertex(x+half,y,0).setUv(u+.25f,v).setColor(f,f,f,255);
            }
            upload(group.getKey(),b);
        }
        if(color&&relief){
            var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(var group:groups.values())for(var q:group)if(q.shade)
                MapRelief.tint(b,h,q.sx,q.sz,q.x,q.y,half,q.alpine);
            upload(null,b);
        }
        if(color&&relief&&half>=7){
            var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            var identity=new Matrix4f();
            for(var group:groups.values())for(var q:group)if(q.shade)
                MapRelief.contours(h,q.sx,q.sz,q.x,q.y,half,identity,b);
            upload(null,b);
        }
    }

    void changed(long pos,Folio.Terrain cell){
        if(overview!=null){overview.changed(pos,cell);return;}
        int u=ChunkPos.getX(pos),v=ChunkPos.getZ(pos);
        // Neighbours affect biome edges, contour interpolation and the illumination of a corner.
        if(u>=left-2&&u<=right+2&&v>=top-2&&v<=bottom+2)dirty=true;
    }

    private void upload(ResourceLocation key,BufferBuilder builder){
        var mesh=builder.build();if(mesh==null)return;
        var buffer=new VertexBuffer(VertexBuffer.Usage.STATIC);
        try{
            buffer.bind();buffer.upload(mesh);batches.add(new Batch(key,buffer));
        }catch(RuntimeException failure){
            buffer.close();throw failure;
        }finally{VertexBuffer.unbind();}
    }
    @Override public void close(){
        for(var batch:batches)batch.vertices.close();
        if(overview!=null){overview.close();overview=null;}
        if(source!=null&&source.view==this)source.view=null;
        batches.clear();source=null;
    }
}
