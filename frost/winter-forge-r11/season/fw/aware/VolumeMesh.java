package fw.aware;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/**
 * Animated binding for the 1280 × 720 discovery scene. The two boards and paper
 * blocks pivot around a common hinge. Loose leaves preserve their length as they
 * curl. Geometry is projected before submission, so the HUD does not need its own
 * depth attachment. Each book uses one texture and one draw call.
 */
final class VolumeMesh {
    private static final ResourceLocation[] SHEETS = new ResourceLocation[Chapters.CAP];
    static {
        for(var chapter:Chapters.books){
            int root=chapter.id();
            SHEETS[root]=ResourceLocation.fromNamespaceAndPath("frosteye","textures/scene10/mesh"+root+".png");
        }
    }

    // Regions baked by scene10/pages10.py. Half-pixel insets prevent atlas bleed.
    private record Tile(float u,float v,float u1,float v1) {
        static Tile of(int x,int y,int w,int h){
            return new Tile(x+.5f,y+.5f,x+w-.5f,y+h-.5f);
        }
    }
    private static final Tile PORTRAIT=Tile.of(0,0,320,400),WEAPON=Tile.of(320,0,320,400),
        COVER=Tile.of(640,0,192,240),BACK=Tile.of(640,240,192,240),SPINE=Tile.of(832,0,68,240),
        EDGES=Tile.of(900,0,60,240),LEAF=Tile.of(832,240,160,200),SOLID=Tile.of(1001,491,12,12);
    private static final int WHITE=0xffffffff;
    private static final int STRIPS=16;
    private static final float END=.265f;
    private final BufferBuilder out;
    private final Matrix4f matrix;
    private final float pitchS,pitchC,baseX,baseZ,yaw,angleLeft,angleRight,gleam,time;

    static void draw(GuiGraphics g,int root,float cx,float cy,float scale,float yaw,float tilt,
                     float roll,float opening,float flip,float gleam,float seconds){
        if(scale<=0 || root<0 || root>=SHEETS.length || SHEETS[root]==null)return;
        g.flush();
        var old=RenderSystem.getShader();
        int texture=RenderSystem.getShaderTexture(0);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0,SHEETS[root]);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        try {
            Matrix4f pose=new Matrix4f(g.pose().last().pose()).translate(cx,cy,0).rotateZ(roll).scale(scale,scale,1);
            var vertices=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            new VolumeMesh(vertices,pose,yaw,tilt,opening,gleam,seconds).render(flip);
            var mesh=vertices.build();
            if(mesh!=null)BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.setShaderTexture(0,texture);
            RenderSystem.setShader(()->old);
        }
    }

    private VolumeMesh(BufferBuilder out,Matrix4f matrix,float yaw,float tilt,float open,float gleam,float seconds){
        this.out=out;
        this.matrix=matrix;
        this.yaw=yaw;
        this.gleam=gleam;
        time=seconds;
        pitchS=(float)sin(tilt);
        pitchC=(float)cos(tilt);
        angleLeft=open*((float)PI-END);
        angleRight=open*END;
        float shift=-44*(float)(cos(angleLeft)+cos(angleRight));
        baseX=shift*(float)cos(yaw);
        baseZ=shift*(float)sin(yaw);
    }

    private record Point(float x,float y){}
    private Point point(float a,float u,float y,float depth){
        float c=(float)cos(a+yaw),s=(float)sin(a+yaw);
        return new Point(baseX+u*c-depth*s,y*pitchC+(baseZ+u*s+depth*c)*pitchS);
    }
    private void vertex(Point p,float u,float v,int color){
        out.addVertex(matrix,p.x,p.y,0).setUv(u/1024f,v/512f).setColor(color);
    }
    private void quad(Tile t,Point a,Point b,Point c,Point d,int color){
        // Accepted winding is clockwise in GUI coordinates after the y-flipped projection.
        // Handle both directions here instead of changing the caller's culling state.
        boolean flip=(b.x-a.x)*(d.y-a.y)-(b.y-a.y)*(d.x-a.x)<0;
        vertex(a,t.u,t.v,color);
        if(flip)vertex(b,t.u1,t.v,color);else vertex(d,t.u,t.v1,color);
        vertex(c,t.u1,t.v1,color);
        if(flip)vertex(d,t.u,t.v1,color);else vertex(b,t.u1,t.v,color);
    }
    private static int shade(float facing){
        int k=(int)(max(0,.8f-abs(facing))*97);
        return WHITE-k*0x010101;
    }

    private void block(float a,float near,float far,float x0,float x1,float h,Tile front,Tile back,boolean paper){
        float facing=(float)cos(a+yaw);
        Point fa=point(a,x0,-h,far),fb=point(a,x1,-h,far),fc=point(a,x1,h,far),fd=point(a,x0,h,far);
        Point ba=point(a,x0,-h,near),bb=point(a,x1,-h,near),bc=point(a,x1,h,near),bd=point(a,x0,h,near);
        Tile edges=paper?EDGES:SOLID;
        int side=paper?0xffefe0cd:0xff51232e,top=paper?0xffe6c6bd:0xffb8753c;
        if(sin(a+yaw)>0)quad(edges,bb,fb,fc,bc,side);
        else quad(edges,fa,ba,bd,fd,side);
        if(pitchS>0)quad(edges,ba,fa,fb,bb,top);
        else quad(edges,fd,bd,bc,fc,top);
        if(facing>=0)quad(front,fa,fb,fc,fd,shade(facing));
        else quad(back,bb,ba,bd,bc,shade(facing));
        if(front==COVER && facing>0 && gleam>0 && gleam<1)glint(a,far);
    }

    // A diagonal specular sweep follows the board, including its yaw and roll.
    private static int shine(float distance,float peak){
        float fade=max(0,1-abs(distance)/50);
        return ((int)(peak*255*fade*fade)<<24)|0xfff7ce;
    }
    private void gloss(Point point,float distance,float peak){
        vertex(point,SOLID.u,SOLID.v,shine(distance,peak));
    }
    private void glint(float angle,float depth){
        float mid=-90+gleam*365,peak=(float)(.45+.13*sin(time*6));
        // Each row is clipped to the board. Vertex alpha creates the falloff at its sides.
        for(int i=0;i<16;i++){
            float y=-110+i*13.75f,y1=y+13.75f;
            float x=mid-y*.22f,x1=mid-y1*.22f;
            for(int j=-3;j<3;j++){
                float a=j*17,b=a+17;
                float l=max(0,min(176,x+a)),r=max(0,min(176,x+b));
                float l1=max(0,min(176,x1+a)),r1=max(0,min(176,x1+b));
                if(l==r && l1==r1)continue;
                gloss(point(angle,l,y,depth),l-x,peak);
                gloss(point(angle,l1,y1,depth),l1-x1,peak);
                gloss(point(angle,r1,y1,depth),r1-x1,peak);
                gloss(point(angle,r,y,depth),r-x,peak);
            }
        }
    }

    private void leaf(float angle,float bend){
        float x=baseX+2*(float)cos(yaw),z=baseZ+2*(float)sin(yaw);
        float h=101*pitchC;
        Point a=new Point(x,z*pitchS-h),d=new Point(x,z*pitchS+h);
        for(int i=0;i<STRIPS;i++){
            float f=i/(float)STRIPS,t=angle+yaw+bend*(.42f-f-.5f/STRIPS);
            float cosine=(float)cos(t);
            x+=cosine*169/STRIPS;
            z+=(float)sin(t)*169/STRIPS;
            Point b=new Point(x,z*pitchS-h),c=new Point(x,z*pitchS+h);
            float u=cosine<0?1-f:f,du=(cosine<0?-1f:1f)/STRIPS;
            float w=LEAF.u1-LEAF.u;
            Tile strip=new Tile(LEAF.u+w*u,LEAF.v,LEAF.u+w*(u+du),LEAF.v1);
            quad(strip,a,b,c,d,shade(cosine));
            a=b;
            d=c;
        }
    }

    private void render(float flip){
        boolean front=cos(angleLeft+yaw)>0;
        boolean rear=cos(angleRight+yaw)<0;
        if(!rear)block(angleRight,-32,-22,-2,176,110,BACK,BACK,false);
        block(angleRight,-22,0,3,169,104,WEAPON,LEAF,true);
        if(!front)block(angleLeft,22,32,-2,176,110,COVER,BACK,false);
        block(angleLeft,0,22,3,169,104,LEAF,PORTRAIT,true);
        if(front)block(angleLeft,22,32,-2,176,110,COVER,BACK,false);
        if(rear)block(angleRight,-32,-22,-2,176,110,BACK,BACK,false);
        if(sin(yaw+(angleLeft+angleRight)/2)<0){
            quad(SPINE,point(angleRight,-2,-110,-32),point(angleLeft,-2,-110,32),
                 point(angleLeft,-2,110,32),point(angleRight,-2,110,-32),WHITE);
        }
        if(!front && !rear){
            quad(SOLID,point(angleLeft,4,-104,0),point(angleRight,4,-104,0),
                 point(angleRight,4,104,0),point(angleLeft,4,104,0),0xff583024);
        }
        // Draw outside leaves first on either side of the vertical plane.
        if(flip>0 && flip<1){
            for(int pass=0;pass<2;pass++)for(int j=0;j<6;j++){
                int i=pass==0?j:5-j;
                float p=(flip-i*.104f)/.48f;
                if(p<=0 || p>=1)continue;
                float angle=angleRight+(angleLeft-angleRight)*p*p*(3-2*p);
                if((cos(angle+yaw)<0)==(pass==0))leaf(angle,.94f*(float)sin(PI*p));
            }
        }
    }
}
