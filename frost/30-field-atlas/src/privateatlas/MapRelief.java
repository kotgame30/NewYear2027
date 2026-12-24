package privateatlas;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import hunternif.mc.impl.atlas.client.SubTile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

final class MapRelief {
    private static final int CONTOUR_INTERVAL=16;

    /** Transparent washes over the original biome hatch. Unknown corners carry no invented heights. */
    static int wash(int h,boolean alpine){
        if(h==ReliefField.NO_HEIGHT)return 0;
        if(alpine)return mix(0x322d6b8a,0x62f9f8ff,h,67,140);
        if(h<75)return mix(0x3d137974,0x2d22865a,h,56,75);
        if(h<101)return mix(0x2d22865a,0x41e7a43c,h,75,101);
        if(h<128)return mix(0x41e7a43c,0x57b9633b,h,101,128);
        return mix(0x57b9633b,0x6aede6da,h,128,149);
    }
    private static int mix(int a,int b,int x,int low,int high){
        int n=Math.clamp(x-low,0,high-low),m=high-low;
        int c=0;
        for(int i=0;i<32;i+=8)c|=(((a>>>i&255)*(m-n)+(b>>>i&255)*n+m/2)/m)<<i;
        return c;
    }
    static int light(int base,ReliefField h,int x,int z,boolean alpine){
        int shade=MapPigments.light(base,h.lightAt(x,z));
        int tint=wash(h.contourHeight(x,z),alpine);
        return mix(shade,tint|0xff000000,tint>>>24,0,255);
    }
    static void tint(BufferBuilder b,ReliefField h,int x,int z,int left,int top,int size,boolean alpine){
        b.addVertex(left,top,0).setColor(wash(h.contourHeight(x,z),alpine));
        b.addVertex(left,top+size,0).setColor(wash(h.contourHeight(x,z+1),alpine));
        b.addVertex(left+size,top+size,0).setColor(wash(h.contourHeight(x+1,z+1),alpine));
        b.addVertex(left+size,top,0).setColor(wash(h.contourHeight(x+1,z),alpine));
    }

    private static boolean enabled=true;

    static boolean enabled(){return enabled;}
    static void toggle(){enabled=!enabled;}

    static boolean draw(GuiGraphics graphics,ResourceLocation texture,SubTile tile,int size){
        if(!enabled)return false;
        var source=(ReliefTileAccess)tile;
        var field=source.frostRelief();
        if(field==null)return false;
        int x=source.frostSampleX(),z=source.frostSampleZ(),step=source.frostSampleStep();
        if(field.height(x+step/2,z+step/2)==ReliefField.NO_HEIGHT)return false;
        int nw=field.lightAt(x,z),ne=field.lightAt(x+step,z);
        int sw=field.lightAt(x,z+step),se=field.lightAt(x+step,z+step);
        if(nw==255&&ne==255&&sw==255&&se==255&&size<7)return false;

        int left=tile.x*size,top=tile.y*size,right=left+size,bottom=top+size;
        float u=tile.getTextureU()/4f,v=tile.getTextureV()/6f,u1=u+0.25f,v1=v+1f/6f;
        RenderSystem.setShaderTexture(0,texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        var pose=graphics.pose().last().pose();
        var quad=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        quad.addVertex(pose,left,top,0).setUv(u,v).setColor(nw,nw,nw,255);
        quad.addVertex(pose,left,bottom,0).setUv(u,v1).setColor(sw,sw,sw,255);
        quad.addVertex(pose,right,bottom,0).setUv(u1,v1).setColor(se,se,se,255);
        quad.addVertex(pose,right,top,0).setUv(u1,v).setColor(ne,ne,ne,255);
        BufferUploader.drawWithShader(quad.buildOrThrow());
        if(step==1&&size>=7)contours(field,x,z,left,top,size,pose,null);
        return true;
    }

    static void contours(ReliefField field,int x,int z,int left,int top,int size,Matrix4f pose,BufferBuilder shared){
        int nw=field.contourHeight(x,z),ne=field.contourHeight(x+1,z);
        int sw=field.contourHeight(x,z+1),se=field.contourHeight(x+1,z+1);
        int low=Math.min(Math.min(nw,ne),Math.min(sw,se));
        if(low==ReliefField.NO_HEIGHT)return;
        int high=Math.max(Math.max(nw,ne),Math.max(sw,se));
        int interval=high-low>96?CONTOUR_INTERVAL*4:size<10||high-low>48?CONTOUR_INTERVAL*2:CONTOUR_INTERVAL;
        int level=(Math.floorDiv(low,interval)+1)*interval;
        if(level>high)return;

        if(shared==null)RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var lines=shared!=null?shared:Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        // Follow the same NW–SE diagonal as the two triangles making up the lit terrain quad.
        for(;level<=high;level+=interval){
            int alpha=Math.floorMod(level,CONTOUR_INTERVAL*2)==0?118:74;
            trace(lines,pose,level,alpha,left,top,nw,left,top+size,sw,left+size,top+size,se);
            trace(lines,pose,level,alpha,left,top,nw,left+size,top+size,se,left+size,top,ne);
        }
        if(shared!=null)return;
        var mesh=lines.build();
        if(mesh!=null)BufferUploader.drawWithShader(mesh);
    }

    private static void trace(BufferBuilder lines,Matrix4f pose,int level,int alpha,
                              float ax,float ay,int a,float bx,float by,int b,float cx,float cy,int c){
        if(level<=Math.min(a,Math.min(b,c))||level>Math.max(a,Math.max(b,c)))return;
        if((a<level)==(b<level)){
            segment(lines,pose,level,alpha,cx,cy,c,ax,ay,a,bx,by,b);
        }else if((b<level)==(c<level)){
            segment(lines,pose,level,alpha,ax,ay,a,bx,by,b,cx,cy,c);
        }else{
            segment(lines,pose,level,alpha,bx,by,b,cx,cy,c,ax,ay,a);
        }
    }

    private static void segment(BufferBuilder lines,Matrix4f pose,int level,int alpha,
                                float ax,float ay,int a,float bx,float by,int b,float cx,float cy,int c){
        float ab=(level-a)/(float)(b-a),ac=(level-a)/(float)(c-a);
        float x0=ax+(bx-ax)*ab,y0=ay+(by-ay)*ab;
        float x1=ax+(cx-ax)*ac,y1=ay+(cy-ay)*ac;
        float dx=x1-x0,dy=y1-y0;
        float length=(float)Math.sqrt(dx*dx+dy*dy);
        if(length<0.02f)return;
        float w=alpha>90?.355f:.24f;
        float px=-dy*w/length,py=dx*w/length;
        lines.addVertex(pose,x0+px,y0+py,0).setColor(58,54,38,alpha);
        lines.addVertex(pose,x1+px,y1+py,0).setColor(58,54,38,alpha);
        lines.addVertex(pose,x1-px,y1-py,0).setColor(58,54,38,alpha);
        lines.addVertex(pose,x0-px,y0-py,0).setColor(58,54,38,alpha);
        // Survey hachures on major contours. The perpendicular points towards the low
        // side of this measured triangle. Never carry the stroke into unsurveyed ground.
        if(alpha<100||length<10||Math.max(a,Math.max(b,c))-Math.min(a,Math.min(b,c))<4)return;
        float x=(x0+x1)*.5f,y=(y0+y1)*.5f;
        float nx=-dy/length,ny=dx/length;
        if(((ax-x)*nx+(ay-y)*ny>0)!=(a<level)){nx=-nx;ny=-ny;}
        float k=Math.min(4f,.22f*length),u=x+k*nx,v=y+k*ny;
        float det=(bx-ax)*(cy-ay)-(cx-ax)*(by-ay);
        if(det==0)return;
        float i=((u-ax)*(cy-ay)-(v-ay)*(cx-ax))/det;
        float j=((v-ay)*(bx-ax)-(u-ax)*(by-ay))/det;
        if(i<0||j<0||i+j>1)return;
        px=-ny*.56f;py=nx*.56f;
        lines.addVertex(pose,x+px,y+py,0).setColor(70,50,31,158);
        lines.addVertex(pose,u+px*.4f,v+py*.4f,0).setColor(70,50,31,93);
        lines.addVertex(pose,u-px*.4f,v-py*.4f,0).setColor(70,50,31,93);
        lines.addVertex(pose,x-px,y-py,0).setColor(70,50,31,158);
    }

    private MapRelief(){}
}
