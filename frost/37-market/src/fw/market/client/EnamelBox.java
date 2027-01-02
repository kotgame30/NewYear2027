package fw.market.client;

import com.google.gson.JsonObject;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import static fw.market.client.MarketScreen.Part;

/** Shared enamel casting, backlit lettering, needles and brass key caps. */
abstract class EnamelBox extends ServicePanel {
    static final ResourceLocation GAUGE=MarketScreen.art("crossing");
    static final ResourceLocation ART=MarketScreen.art("freight");
    static final int PAPER=0xffffedc6,BRASS=0xffffcd78,JADE=0xff95ffc2;
    final Font font=Minecraft.getInstance().font;
    final long began=Util.getMillis();
    void label(GuiGraphics g,String text,int x,int y,int room,int c){
        float scale=Math.min(1,room/(float)Math.max(1,font.width(text)));
        if(scale<.76f){
            text=font.plainSubstrByWidth(text,(int)(room/.76)-font.width("…"))+"…";scale=.76f;
        }
        var pose=g.pose();pose.pushPose();
        pose.translate(Math.round(x-font.width(text)*scale*.5f),y+Math.round(4*(1-scale)),0);
        pose.scale(scale,scale,1);g.drawString(font,text,0,0,c,false);pose.popPose();
    }
    static void blit(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,688);
    }
    void gauge(GuiGraphics g,int x,double progress,boolean lit){
        double t=(Util.getMillis()-began)/245.;
        double swing=1-Math.exp(-1.7*t)*Math.cos(3.2*t);
        double angle=Math.toRadians(216-246*progress*swing);
        var pose=g.pose();pose.pushPose();pose.translate(x,141,3);
        pose.mulPose(com.mojang.math.Axis.ZP.rotation((float)-angle));
        g.fill(-4,-1,13,1,lit?0xffff984b:0xff9cb5b6);
        g.fill(-1,-1,11,0,lit?0xfffeeaba:0xffb7d6db);
        pose.popPose();
        g.fill(x-2,139,x+2,143,0xff603b27);g.fill(x-2,139,x+1,142,BRASS);
    }
}
