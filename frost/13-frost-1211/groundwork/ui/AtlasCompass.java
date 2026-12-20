package groundwork;

import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** A pocket compass with a single bearing. It cannot display the chart or other players. */
@EventBusSubscriber(modid="luckygroundwork",value=Dist.CLIENT)
public final class AtlasCompass {
    private static final int GOLD=0xffe6bf72, PAPER=0xffffedc5, MINT=0xff98e8d1, INK=0xff122e30;
    private static AtlasNetwork.Bearing target;
    private static long expires;

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> AtlasNetwork.guide=message -> {
            target=message.n()>0 ? message : null;
            expires=Util.getMillis()+3000L;
        });
    }

    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        target=null;
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        var b=target;
        if (b==null) return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if (p==null || !p.isAlive() || p.level().dimension()!=Level.OVERWORLD
                || Util.getMillis()>expires || !b.id().equals(AtlasItem.id(p.getMainHandItem()))) {
            target=null;
            return;
        }
        if (mc.options.hideGui || mc.screen!=null || mc.getCameraEntity()!=p) return;
        var g=event.getGuiGraphics();
        var font=mc.font;
        int distance=(int)Math.round(Math.hypot(b.dx(),b.dz())*AtlasLibrary.STEP/10.0)*10;
        String range=distance==0 ? "На месте" : "~"+distance+" м";
        String count=b.n()+"/"+b.total();
        int metrics=font.width(range)+font.width(count)+27;
        int available=Math.min(120,g.guiWidth()-metrics-48);
        if (available<16) return;
        String name=b.label();
        if (font.width(name)>available) name=font.plainSubstrByWidth(name,available-font.width("…"))+"…";
        int width=font.width(name)+metrics+32;
        int x=(g.guiWidth()-width)/2, end=x+width, y=8;
        g.fill(x+8,y+1,end,y+20,0x5520150b);
        g.fill(x+9,y,end,y+18,0xed102c2d);
        g.fill(x+9,y,end-2,y+1,0xff977544);
        g.fill(x+9,y+17,end-2,y+18,0xff977544);
        g.fill(end-2,y+2,end,y+16,GOLD);
        int right=end-7-font.width(count);
        g.drawString(font,count,right,y+5,GOLD,false);
        g.fill(right-6,y+4,right-5,y+14,0xff53756b);
        g.drawString(font,range,right-12-font.width(range),y+5,MINT,false);
        g.drawString(font,name,x+30,y+5,PAPER,false);
        // Minecraft yaw zero points south. A right turn towards west is positive.
        float angle=(float)Math.atan2(-b.dx(),b.dz())-(float)Math.toRadians(p.getYRot());
        compass(g,x+12,y+9,angle,distance==0);
    }

    private static void compass(GuiGraphics g,int x,int y,float angle,boolean reached) {
        // Stepped brass bezel, four cardinal notches and a two-tone needle.
        for (int j=-11;j<=11;j++) {
            int w=(int)Math.sqrt(133-j*j);
            g.fill(x-w,y+j,x+w+1,y+j+1,GOLD);
            if (Math.abs(j)<11) {
                int inner=(int)Math.sqrt(110-j*j);
                g.fill(x-inner,y+j,x+inner+1,y+j+1,INK);
            }
        }
        g.fill(x-1,y-12,x+2,y-9,PAPER);
        g.fill(x,y+9,x+1,y+11,GOLD);
        g.fill(x-10,y,x-8,y+1,GOLD);
        g.fill(x+9,y,x+11,y+1,GOLD);
        if (!reached) {
            var pose=g.pose();
            pose.pushPose();
            pose.translate(x+.5,y+.5,0);
            pose.mulPose(Axis.ZP.rotation(angle));
            for (int i=0;i<8;i++) {
                int w=1+(7-i)/3;
                g.fill(-w,-i-1,0,-i,GOLD);
                g.fill(0,-i-1,w,-i,PAPER);
                if (i<7) g.fill(1-w,i,w,i+1,0xff55ad9e);
            }
            pose.popPose();
        }
        g.fill(x-1,y-1,x+2,y+2,reached?MINT:0xff93542d);
        g.fill(x,y,x+1,y+1,PAPER);
    }
}
