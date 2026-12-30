package frostdeath;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import static frostdeath.WinterPlate.*;

/** Native-pixel sewing patterns. Opening a smaller window removes cloth at the
 * centre seam, never stretches the hardware or shifts the click targets. */
final class Kit {
    private static final ResourceLocation ART=ResourceLocation.fromNamespaceAndPath("frostdeath","textures/gui/fieldwork.png");
    private Kit(){}
    private static void piece(GuiGraphics g,int x,int y,int u,int v,int w,int h){
        if(w>0&&h>0)g.blit(ART,x,y,(float)u,(float)v,w,h,1024,1024);
    }
    private static void cut(GuiGraphics g,int x,int y,int w,int h,int u,int v,int mw,int mh){
        if(w<=0||h<=0)return;
        if(w==mw&&h==mh){piece(g,x,y,u,v,w,h);return;}
        int left=w==mw?w:w/2,top=h==mh?h:h/2,right=w-left,lower=h-top;
        piece(g,x,y,u,v,left,top);
        if(right>0)piece(g,x+left,y,u+mw-right,v,right,top);
        if(lower>0)piece(g,x,y+top,u,v+mh-lower,left,lower);
        if(lower>0&&right>0)piece(g,x+left,y+top,u+mw-right,v+mh-lower,right,lower);
    }
    private static void drop(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x+5,y+5,x+w+3,y+h,0x64050809);
        g.fill(x+8,y+h-2,x+w,y+h+3,0x7d0d1110);
    }
    static void kit(GuiGraphics g,int x,int y,int w,int h){
        drop(g,x,y,w,h);cut(g,x,y,w,h,0,0,512,266);
    }
    static void bag(GuiGraphics g,int x,int y,int w,int h,boolean flap){
        drop(g,x,y,w,h);
        if(flap)cut(g,x,y,w,h,0,430,284,260);
        else cut(g,x,y,w,h,0,272,396,144);
    }
    static void machine(GuiGraphics g,int x,int y,int w,int h,int finish){
        drop(g,x,y,w,h);cut(g,x,y,w,h,512,0,512,266);
        cut(g,x+4,y+4,w-8,20,304,586+22*finish,516,20);
    }
    static void note(GuiGraphics g,int x,int y,int w,int h,boolean job){
        drop(g,x,y,w,h);
        if(w>256||h>304)g.fillGradient(x,y,x+w,y+h,0xfffff0ca,0xffead1a0);
        else cut(g,x,y,w,h,job?410:678,272,256,304);
        int a=x+w-25;
        g.fill(a,y-2,a+8,y+1,0xff62482d);
        g.fill(a+1,y-2,a+7,y,0xffdfae6d);
        g.fill(a+2,y-2,a+6,y-1,0xfff9df9f);
    }
    static void pocket(GuiGraphics g,int x,int y,int size,int skin){
        cut(g,x,y,size,size,310+26*skin,660,24,24);
    }
    static void empty(GuiGraphics g,int x,int y,int cell){
        piece(g,x,y,(cell<40?39-cell:cell-36)*16,880,16,16);
    }
    static void badge(GuiGraphics g,int x,int y){piece(g,x,y,150,880,21,21);}
    static void key(GuiGraphics g,int x,int y,int w,int h,int state,int label){
        if(w>512||h>26){
            tile(g,x,y,w,h,state==2||state==3?0xffe6af60:IRON,SHADE);
            return;
        }
        boolean grip=w>=70&&w-label>31&&h>=20;
        cut(g,x,y,w,h,grip?512:0,704+28*state,512,26);
    }
    /** The same raised pip is used for immediate supplies. A load seal and a
     * blocked purchase have distinct contours, even with no colour perception. */
    static void mark(GuiGraphics g,int x,int y,boolean now,boolean blocked,int color){
        g.pose().pushPose();g.pose().translate(0,0,221);
        g.fill(x,y,x+8,y+8,0xf0181e1b);
        if(blocked){
            g.fill(x+1,y+1,x+7,y+7,color);g.fill(x+2,y+3,x+6,y+5,0xff422626);
        }else if(now){
            g.fill(x+3,y+1,x+5,y+6,color);
            g.fill(x+1,y+3,x+7,y+4,color);
            g.fill(x+2,y+4,x+6,y+5,color);
            g.fill(x+3,y+5,x+5,y+6,color);
            g.fill(x+1,y+6,x+7,y+7,0xff5eb694);
        }else{
            g.fill(x+2,y+1,x+6,y+5,color);g.fill(x+1,y+2,x+7,y+4,color);
            g.fill(x+2,y+5,x+3,y+7,color);g.fill(x+5,y+5,x+6,y+7,color);
            g.fill(x+3,y+2,x+5,y+4,0xff694422);
        }
        g.pose().popPose();
    }
}
