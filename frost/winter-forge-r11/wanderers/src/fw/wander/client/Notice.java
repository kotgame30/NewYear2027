package fw.wander.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import java.util.UUID;

/** A single short-lived line clear of the R13 temperature gauge. Only this
 * mod's wrapped action bars are moved. Other chat, HUD and titles are untouched. */
@EventBusSubscriber(modid="frostwanderers",value=Dist.CLIENT)
public final class Notice {
    static Component line;
    static UUID player;
    static int from,length;
    static boolean trail;
    @SubscribeEvent public static void onMessage(ClientChatReceivedEvent.System event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||!event.isOverlay()||!(event.getMessage().getContents() instanceof TranslatableContents t))return;
        if(!"hud.frostwanderers.trail".equals(t.getKey())&&!"hud.frostwanderers.warning".equals(t.getKey()))return;
        trail="hud.frostwanderers.trail".equals(t.getKey());
        line=event.getMessage();player=mc.player.getUUID();
        from=mc.player.tickCount;length=trail?82:54;
        event.setCanceled(true);
    }
    @SubscribeEvent public static void draw(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(line==null)return;
        if(mc.player==null||!mc.player.getUUID().equals(player)){line=null;return;}
        int f=mc.player.tickCount-from;
        if(f>=length||f<0){line=null;return;}
        if(mc.options.hideGui||mc.screen!=null)return;
        var g=event.getGuiGraphics();
        double a=Math.min(1,Math.min((f+1)/4.,(length-f)/13.));
        int fg=((int)(255*a))<<24;
        int w=mc.font.width(line);
        float scale=Math.min(1,(g.guiWidth()-34f)/Math.max(w,1));
        int y=g.guiHeight()-94+(int)((1-a)*3);
        int start=(int)(-w/2.-19),end=(int)(w/2.+8);
        var pose=g.pose();
        pose.pushPose();pose.translate(g.guiWidth()/2,y,0);
        pose.scale(scale,scale,1);
        g.fill(start,-3,end,12,((int)(176*a)<<24)|0x0b1624);
        int color=trail?0xffd798:0xa1deff;
        int cx=start+8;
        for(int i=-3;i<=3;i++){
            int d=3-Math.abs(i);
            g.fill(cx-d,4+i,cx+d+1,5+i,fg|color);
        }
        g.fill(cx-1,3,cx+2,6,fg|0x293d54);
        g.drawString(mc.font,line,-w/2,1,fg|0xffffff,true);
        pose.popPose();
    }
}
