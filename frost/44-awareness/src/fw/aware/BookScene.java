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

/** Native 1672×941 port of discovery.js. One atlas and one draw call per frame.
 *  The atlas stores cover, board, page, lights, labels and emblems separately.
 *  Transform and opacity are computed from elapsed time, independent of FPS. */
final class BookScene {
    static final int duration = 3270, fade = 110;
    private static final ResourceLocation ATLAS =
        ResourceLocation.fromNamespaceAndPath("frosteye", "textures/chapters/leaves.png");
    private static final double FX = 615.59375, FY = 476.046875, PERSPECTIVE = 1050;
    private static final int WHITE = 0xffffff;
    private static final String[] TITLES = java.util.Arrays.stream(Chapters.books).map(Chapters.Book::name).toArray(String[]::new);
    private static int index(String title, String key) {
        for (int i=0; i<TITLES.length; i++) if (TITLES[i].equals(title)) return i;
        if (key != null && key.length()==4 && key.charAt(0)=='i') {
            try { return Math.clamp(Integer.parseInt(key.substring(1))-140,0,18); }
            catch (NumberFormatException ignored) {}
        }
        return 0;
    }
    static void render(GuiGraphics g,long elapsed,String title,String key) {
        int i=index(title,key);
        float x=i==19?1024:i>=10 && i<14 ? (300.04f+(i-10)*215.82f) : (231.73f+(i>=14?i-14:i%5)*196.02f);
        float y=i<5?739f:i<10?573f:i<14||i==19?407f:241f;
        render(g,elapsed,title,key,x,y,102.84f);
    }
    static void render(GuiGraphics g,long elapsed,String title,String key,float targetX,float targetY,float diameter) {
        render(g,elapsed,title,key,targetX,targetY,diameter,0);
    }
    static void render(GuiGraphics g,long elapsed,String title,String key,float targetX,float targetY,float diameter,int bleed) {
        if (elapsed<0 || elapsed>=duration+fade) return;
        g.flush();
        var old=RenderSystem.getShader();
        int oldTexture=RenderSystem.getShaderTexture(0);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0,ATLAS);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        try {
            var stream=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            new BookScene(stream,g.pose().last().pose(),bleed).draw(elapsed,index(title,key),targetX,targetY,diameter);
            var mesh=stream.build();
            if(mesh!=null) BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.setShaderTexture(0,oldTexture);
            RenderSystem.setShader(()->old);
        }
    }

    private final BufferBuilder out;
    private final Matrix4f pose;
    private final int bleed;
    private BookScene(BufferBuilder builder,Matrix4f matrix,int bleed){out=builder;pose=matrix;this.bleed=bleed;}
    private static double phase(double time,double start,double len){return Math.clamp((time-start)/len,0,1);}
    private static double cubic(double t,double a,double b){
        return t*(3*(1-t)*((1-t)*a+t*b)+t*t);
    }
    // Like Web Animations, solve x(t) first so the easing is invariant under frame drops.
    private static double curve(double x,double x1,double y1,double x2,double y2){
        if(x<=0 || x>=1)return x;
        double lo=0,hi=1;
        for(int i=0;i<16;i++){
            double mid=(lo+hi)*.5;
            if(cubic(mid,x1,x2)<x)lo=mid;else hi=mid;
        }
        return cubic((lo+hi)*.5,y1,y2);
    }
    private static double smooth(double u){return curve(u,.36,0,.19,1);}
    private void vertex(double x,double y,double u,double v,int color){
        out.addVertex(pose,(float)x,(float)y,12).setUv((float)(u/2048),(float)(v/2048)).setColor(color);
    }
    private void flat(double x,double y,double w,double h,int u,int v,int tw,int th,int tint,double alpha){
        if(alpha<=.001||w<.01||h<.01)return;
        int color=tint|((int)Math.round(alpha*255)<<24);
        vertex(x,y,u,v,color);vertex(x,y+h,u,v+th,color);
        vertex(x+w,y+h,u+tw,v+th,color);vertex(x+w,y,u+tw,v,color);
    }

    private double bx,by,scale,opacity;
    // Rotate about the binding, then apply CSS perspective around the hinge.
    // Vertical strips give accurate foreshortening of the gilding and page lines.
    private void turn(double angle,double z,int u,int v,int width,int height,int offsetX,int offsetY){
        double cos=Math.cos(Math.toRadians(angle)),sin=Math.sin(Math.toRadians(angle));
        if(Math.abs(cos)<.001 || opacity<=.001)return;
        int color=WHITE|((int)Math.round(255*opacity)<<24);
        int steps=Math.abs(sin)>.02?18:1;
        for(int i=0;i<steps;i++){
            double a=width*(cos>=0?i:i+1)/(double)steps, b=width*(cos>=0?i+1:i)/(double)steps;
            double f=scale*PERSPECTIVE/(PERSPECTIVE-z-(a+offsetX)*sin);
            double h=scale*PERSPECTIVE/(PERSPECTIVE-z-(b+offsetX)*sin);
            double ax=bx+(a+offsetX)*cos*f, cx=bx+(b+offsetX)*cos*h;
            vertex(ax,by+offsetY*f,u+a,v,color);
            vertex(ax,by+(offsetY+height)*f,u+a,v+height,color);
            vertex(cx,by+(offsetY+height)*h,u+b,v+height,color);
            vertex(cx,by+offsetY*h,u+b,v,color);
        }
    }
    private void cover(double p){
        double angle=.15+179.85*p;
        turn(angle,(1-p)*2,angle<=90?744:994,1368,232,288,-36,-124);
    }
    private void book(double t,double dx,double dy){
        double enter=curve(phase(t,0,456),.17,.66,.28,1);
        double move=smooth(phase(t,456,741));
        double rest=phase(t,1197,1225.5);
        double leave=curve(phase(t,2422.5,427.5),.42,0,1,1);
        double initial=.35+.7*enter;
        bx=FX+dx*(1-enter)-80*(enter+initial*(1-enter))+80*move;
        by=FY+dy*(1-enter)-14*(enter+initial*(1-enter))+14*move+6*rest+30*leave;
        scale=initial-.05*move-.15*leave;
        opacity=1-leave;
        turn(0,-3,494,1368,232,288,-36,-124);
        double flip=smooth(phase(t,410,900));
        if(flip>=.5)cover(flip);
        turn(0,-1,530,1700,149,200,0,-82);
        // Left leaves stack in forward order. Right leaves stack in reverse.
        for(int pass=0;pass<2;pass++)for(int j=0;j<5;j++){
            int i=pass==0?j:4-j;
            double p=smooth(phase(t,590+i*103,690));
            double angle=.15+(178.85-i*.85)*p;
            if((angle>=90)==(pass==0))turn(angle,1-p,530,1700,149,200,0,-82);
        }
        if(flip<.5)cover(flip);
    }

    private void draw(long t,int id,float tx,float ty,float diameter){
        double dx=tx-FX,dy=ty-FY;
        int hue=switch(Chapters.books[id].kind()){case "rare"->0x8ae4ff;case "epic"->0xd397ff;case "legendary"->0xffda75;default->0xadf598;};
        double veil=phase(t,0,duration*.14)-phase(t,duration*.81,duration*.19);
        flat(0,80-bleed,1140,861+2*bleed,0,0,1140,861,WHITE,veil);
        double glow=.2*phase(t,0,1227.6)+.67*phase(t,1227.6,251.1)
                   -.48*phase(t,1478.7,474.3)-.39*phase(t,1953,837);
        flat(FX-240,FY-240,480,480,0,1360,480,480,hue,glow);
        if(t<2850)book(t,dx,dy);
        double pop=curve(phase(t,1360,534.8),.13,.74,.22,1);
        double settle=smooth(phase(t,1894.8,343.8)),flight=smooth(phase(t,2658.8,611.2));
        double radius=78*(.12+.92*pop-.04*settle)+(diameter*.5-78)*flight;
        double px=FX+dx*flight,py=FY-79+109-115*pop+6*settle+(dy+79)*flight;
        flat(px-radius,py-radius,radius*2,radius*2,2+160*(id%7),870+160*(id/7),156,156,
             WHITE,pop*(1-phase(t,duration,fade)));
        double appear=curve(phase(t,1570,270.6),0,0,.58,1);
        flat(FX-335,FY+177+14*(1-appear),670,96,1260,2+97*id,670,96,
             WHITE,appear*(1-phase(t,2529.4,270.6)));
        for(int i=0;i<26;i++){
            double f=phase(t,1380+i%5*50,560+i%6*86);
            if(f<=0||f>=1)continue;
            double distance=(176+i%5*24)*(.25+.75*f);
            double x=FX+9+Math.cos(i*2.4)*distance,y=FY-30+Math.sin(i*2.4)*distance*.64;
            double size=(i%3+1)*.34;
            flat(x-9*size,y-13*size,18*size,26*size,780,1700,18,26,hue,f<.25?4*f:(1-f)/.75);
        }
    }
}
