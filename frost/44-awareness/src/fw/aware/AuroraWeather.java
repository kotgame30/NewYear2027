package fw.aware;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

import static java.lang.Math.*;

/** Aurora05/weather.js. Coordinates are in the 260 x 204 drawing, t in seconds.
 * The caller clips the canvas and supplies the fade since the last branch change. */
final class AuroraWeather {
    private record Dot(double x, double y, double z, double r) {}
    private static final Dot[] DOTS=new Dot[155];
    private static final int[] SKY={44,27,42,37,29,17,0,26,19,32,91,36};
    private static final int[][][] PLACES={
        {{169,181,23},{140,153,9},{99,173,16}},{{171,159,35},{67,143,10},{248,144,8}},
        {{179,65,21},{220,142,12},{122,154,10}},{{217,126,14}},
        {{194,71,16},{119,89,9},{62,168,10}},{{21,141,16},{195,143,15},{150,168,12}},
        {{116,121,13}},{{164,126,23},{79,153,13},{122,153,13}},{{211,145,16}},
        {{49,21,10},{76,137,19},{186,135,8}},{},{}
    };
    private static final int SIDES=32;
    private static final double[] X=new double[SIDES+1], Y=new double[SIDES+1];
    static {
        // Java int overflow matches Math.imul, including the unsigned conversion.
        int seed=5017;
        double[] f=new double[4];
        for(int i=0;i<DOTS.length;i++){
            for(int j=0;j<4;j++){
                seed=seed*1664525+1013904223;
                f[j]=Integer.toUnsignedLong(seed)*0x1.0p-32;
            }
            DOTS[i]=new Dot(f[0]*260,f[1]*204,f[2]*6.28,f[3]);
        }
        for(int i=0;i<=SIDES;i++){
            X[i]=cos(-2*PI*i/SIDES);
            Y[i]=sin(-2*PI*i/SIDES);
        }
    }

    static void render(GuiGraphics g,int branch,double t,float opacity,int extra){
        if(branch<0||branch>=SKY.length||opacity<=0)return;
        g.flush();
        var previous=RenderSystem.getShader();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        // Canvas "lighter", keeping the alpha of the underlying atlas intact.
        RenderSystem.blendFuncSeparate(SourceFactor.SRC_ALPHA,DestFactor.ONE,SourceFactor.ZERO,DestFactor.ONE);
        RenderSystem.depthMask(false);
        try {
            var stream=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            new AuroraWeather(stream,g.pose().last().pose(),t,opacity,extra).draw(branch);
            var mesh=stream.build();
            if(mesh!=null)BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShader(()->previous);
        }
    }

    private final BufferBuilder out;
    private final Matrix4f pose;
    private final double t,opacity;
    private AuroraWeather(BufferBuilder out,Matrix4f matrix,double t,float opacity,int extra){
        this.out=out;
        this.t=t;
        this.opacity=min(1,opacity);
        double k=(861.+extra)/861.;
        pose=new Matrix4f(matrix).translate((float)(570-480*k),(float)(80+36*k),0)
            .scale((float)(1050*k/260),(float)(825*k/204),1);
    }
    private void vertex(double x,double y,int color){
        out.addVertex(pose,(float)x,(float)y,0).setColor(color);
    }
    private int color(int rgb,double alpha){
        return rgb|((int)round(255*opacity*alpha)<<24);
    }
    private void strip(double x,double y,double w,double h,int top,int bottom){
        vertex(x,y,top);vertex(x,y+h,bottom);
        vertex(x+w,y+h,bottom);vertex(x+w,y,top);
    }
    private void pixel(double x,double y,double h,int rgb,double alpha,double w){
        int c=color(rgb,alpha);
        if((c>>>24)!=0)strip(round(3*x)/3.,round(3*y)/3.,w,h,c,c);
    }
    private void pixel(double x,double y,double size,int rgb,double alpha){
        pixel(x,y,size,rgb,alpha,size);
    }
    private void light(double x,double y,double r,int rgb,double alpha,double stretch){
        int center=color(rgb,alpha);
        if((center>>>24)==0)return;
        // A radial ramp in the same quad stream, two sectors per quad.
        double rx=r*stretch;
        for(int i=0;i<SIDES;i+=2){
            vertex(x,y,center);
            for(int j=i;j<=i+2;j++)vertex(x+X[j]*rx,y+Y[j]*r,rgb);
        }
    }
    private void curtain(int start,int end,int y0,int y1,int rgb){
        for(int x=start;x<end;x++){
            double k=(x-start)/(double)(end-start);
            double y=y0+(y1-y0)*k+sin(x*.063+t*.37)*3+sin(x*.135-t*.25)*1.3;
            double h=38+14*sin(x*.07+t*.55);
            double a=(.28+.17*sin(x*.095-t*.75)+.09*sin(x*.43+t*.87))*min(1,min(k,1-k)*10);
            int peak=color(rgb,a);
            strip(x,y-h,1,.88*h,rgb,peak);
            strip(x,y-.12*h,1,.12*h,peak,rgb);
        }
    }
    private void drift(int x,int y,int dx,int dy,int rgb,int size){
        for(int i=0;i<19;i++){
            double f=(t*.19+i/19.)%1;
            light(x+dx*f+sin(11*f-t*1.3)*2,y-dy*f,size*(.48+f),rgb,.115*sin(PI*f),1.2);
        }
    }
    private void embers(int x,int y,int rgb){
        for(int i=0;i<19;i++){
            Dot d=DOTS[i];
            double f=(d.r+t*(.24+d.z*.035))%1;
            pixel(x+(d.x-130)*.077+f*6+sin(t*2+d.z)*2,y-f*(20+d.y*.085),
                  .6+d.r*.55,rgb,.84*sin(f*PI));
        }
    }
    private void beacon(){
        double a=.15+.13*sin(t*.4),c=cos(a),s=sin(a);
        int start=color(0xffcf6a,.27);
        vertex(49,21,start);
        vertex(49+149*c-12*s,21+149*s+12*c,0xffcf6a);
        vertex(49+149*c+10*s,21+149*s-10*c,0xffcf6a);
        vertex(49,21,start);
    }
    private void draw(int b){
        switch(b){
            case 0 -> {curtain(12,134,7,60,0x2bf9b9);embers(169,182,0xffb839);}
            case 1 -> {drift(215,55,26,57,0xacb8ea,10);embers(167,160,0xff9933);}
            case 2 -> curtain(150,260,52,10,0xad64ff);
            case 3 -> {
                curtain(0,87,20,77,0x31eebb);
                curtain(80,230,78,-6,0x29ffbb);
                curtain(140,260,82,28,0x3896ec);
            }
            case 4,8 -> {
                for(int i=0;i<8;i++)light((t*3+i*53)%380-60,82+sin(t*.19+i)*6+i%3*24,
                                           11,b==4?0x9766d4:0xbfdcff,.14,5);
            }
            case 5 -> {drift(30,46,54,49,0xbacedb,10);drift(162,22,22,26,0xd7c6ba,6);}
            case 6 -> {
                drift(212,137,2,43,0x8dfd46,7);
                embers(212,137,0xcaff77);
                light(45,55,16,0x51ff46,.35+.15*sin(t*2+45),1);
                light(188,55,16,0x51ff46,.35+.15*sin(t*2+188),1);
            }
            case 9 -> beacon();
            case 11 -> {curtain(0,148,19,57,0x18d79e);curtain(70,219,58,4,0x179ca5);}
            case 10 -> {
                light(128,46,33,0xf49bff,.43+.24*sin(t*.92),1.8);
                light(130,152,30,0xb983ff,.32+.16*sin(t*1.6),1);
                embers(130,154,0xf0abff);
            }
        }
        if(b==3||b==9)for(Dot d:DOTS){
            double u=b==9?125+d.x*.51:d.x,v=(b==9?138:145)+d.y*.28;
            pixel(u+sin(t+d.z)*2,v,.43,b==9||abs(u-218)<9?0xffbf57:0x55e9fa,
                  .33*pow(max(0,sin(t*1.8+d.z*4)),3),1+d.r*6);
        }
        for(int[] p:PLACES[b])
            light(p[0],p[1],p[2],0xff972e,.36+.10*sin(4*t+p[0])+.06*sin(9*t+p[1]),1);
        for(Dot d:DOTS){
            if(d.y<SKY[b]){
                double a=pow(max(0,sin(t*(.67+d.r)+d.z)),5);
                pixel(d.x,d.y,.76,0xcfeaff,a*.87);
                if(d.r>.67){
                    pixel(d.x,d.y-1.6,4,0xcfeaff,a*.63,.42);
                    pixel(d.x-1.6,d.y,.42,0xe1eaff,a*.63,4);
                }
            }
            if(b==10||d.r<(b==6?.75:.22))continue;
            double v=(d.y+t*(3+9*d.r*d.r))%204,u=(d.x+t*2+sin(t*.9+d.z)*2+sin(t*.31)*3)%260;
            double edge=min(min(v/14,(204-v)/8),min(u/7,(260-u)/7));
            pixel(u,v,d.r>.85?1.28:.76,0xe1f5ff,(.22+.53*d.r*d.r)*clamp(edge,0,1));
        }
    }
}
