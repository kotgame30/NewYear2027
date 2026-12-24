package privateatlas;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.ChunkPos;
import org.joml.Matrix4f;

/** At one to four pixels per chunk individual AA stamps become illegible. Cache the coloured
 * relief as 64 x 64 chunk sheets. A pan or a wheel notch only changes the transform. */
final class Overview implements AutoCloseable {
    private static final int SHIFT=6;
    private static final class Sheet {
        final int x,z;
        final Long2ObjectOpenHashMap<Folio.Terrain> cells=new Long2ObjectOpenHashMap<>();
        boolean dirty;
        VertexBuffer ink;
        Sheet(int x,int z){this.x=x;this.z=z;}
        void clear(){if(ink!=null){ink.close();ink=null;}}
    }
    private final Long2ObjectOpenHashMap<Sheet> sheets=new Long2ObjectOpenHashMap<>();
    private final ArrayList<Sheet> resident=new ArrayList<>();
    private final ReliefField heights;
    private final boolean relief;

    Overview(FolioClient.Layer layer,boolean relief){
        heights=layer.heights;this.relief=relief;
        layer.content.land.forEach((p,v)->append(p,v));
    }
    private void append(long key,Folio.Terrain cell){
        int x=ChunkPos.getX(key)>>SHIFT,z=ChunkPos.getZ(key)>>SHIFT;
        long group=ChunkPos.asLong(x,z);
        var sheet=sheets.get(group);
        if(sheet==null){sheet=new Sheet(x,z);sheets.put(group,sheet);}
        sheet.cells.put(key,cell);sheet.dirty=true;
    }
    void changed(long pos,Folio.Terrain cell){
        append(pos,cell);
        if(!relief)return;
        // Corner lighting uses the nearest samples on both sides of a seam.
        int x=ChunkPos.getX(pos),z=ChunkPos.getZ(pos);
        for(int i=(x-1)>>SHIFT;i<=(x+1)>>SHIFT;i++)for(int j=(z-1)>>SHIFT;j<=(z+1)>>SHIFT;j++){
            var near=sheets.get(ChunkPos.asLong(i,j));if(near!=null)near.dirty=true;
        }
    }
    void render(GuiGraphics g,Chart c,int ax,int az,int bx,int bz,int size){
        ax>>=SHIFT;az>>=SHIFT;bx>>=SHIFT;bz>>=SHIFT;
        for(int i=resident.size()-1;i>=0;i--){
            var s=resident.get(i);
            if(s.x<ax-1||s.x>bx+1||s.z<az-1||s.z>bz+1){s.clear();resident.remove(i);}
        }
        g.flush();
        var base=new Matrix4f(RenderSystem.getModelViewMatrix()).mul(g.pose().last().pose());
        var matrix=new Matrix4f();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        try{
            for(int z=az;z<=bz;z++)for(int x=ax;x<=bx;x++){
                var s=sheets.get(ChunkPos.asLong(x,z));if(s==null)continue;
                if(s.ink==null||s.dirty)build(s);
                if(s.ink==null)continue;
                matrix.set(base).translate(c.sx((x<<SHIFT)*16),c.sy((z<<SHIFT)*16),0).scale(size,size,1);
                s.ink.bind();s.ink.drawWithShader(matrix,RenderSystem.getProjectionMatrix(),GameRenderer.getPositionColorShader());
            }
        }finally{VertexBuffer.unbind();RenderSystem.disableBlend();}
    }
    private void build(Sheet s){
        var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var iter=s.cells.long2ObjectEntrySet().fastIterator();
        while(iter.hasNext()){
            var e=iter.next();
            int u=ChunkPos.getX(e.getLongKey()),v=ChunkPos.getZ(e.getLongKey());
            int x=u-(s.x<<SHIFT),y=v-(s.z<<SHIFT);
            var tile=e.getValue().tile();
            int base=MapPigments.overview(tile,255);
            int nw=base,ne=base,sw=base,se=base;
            if(relief&&MapPigments.terrain(tile)&&heights.contains(u,v)){
                boolean alpine=MapPigments.alpine(tile);
                nw=MapRelief.light(base,heights,u*2,v*2,alpine);
                sw=MapRelief.light(base,heights,u*2,v*2+2,alpine);
                se=MapRelief.light(base,heights,u*2+2,v*2+2,alpine);
                ne=MapRelief.light(base,heights,u*2+2,v*2,alpine);
            }
            b.addVertex(x,y,0).setColor(nw);b.addVertex(x,y+1,0).setColor(sw);
            b.addVertex(x+1,y+1,0).setColor(se);b.addVertex(x+1,y,0).setColor(ne);
        }
        var mesh=b.build();if(mesh==null)return;
        if(s.ink==null){s.ink=new VertexBuffer(VertexBuffer.Usage.STATIC);resident.add(s);}
        s.ink.bind();s.ink.upload(mesh);s.dirty=false;
    }
    @Override public void close(){
        for(var s:resident)s.clear();
        resident.clear();sheets.clear();
    }
}
