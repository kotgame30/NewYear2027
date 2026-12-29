package fw.market.client;

import com.google.gson.JsonObject;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** One transient local receipt. Never put the contents of a trade into chat or a history. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class TradeReceipt {
    private static String person="",paid="",received="";
    private static long until;
    public static void show(JsonObject o){
        person=o.get("receipt").getAsString();
        paid=MarketScreen.local(o.get("paid").getAsString());
        received=MarketScreen.local(o.get("received").getAsString());
        until=Util.getMillis()+6100;
    }
    private static void clear(){person=paid=received="";until=0;}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event){clear();}
    @SubscribeEvent public static void draw(RenderGuiEvent.Post event){
        if(until==0)return;
        long remaining=until-Util.getMillis();
        if(remaining<=0){clear();return;}
        var m=Minecraft.getInstance();
        if(m.screen!=null||m.player==null||m.options.hideGui)return;
        var g=event.getGuiGraphics();
        var font=m.font;
        int w=Math.min(315,g.guiWidth()-14),x=(g.guiWidth()-w)/2;
        var left=font.split(Component.literal(paid),w-86);
        var right=font.split(Component.literal(received),w-86);
        int height=35+10*(left.size()+right.size());
        int y=9-(int)(height*Math.pow(Math.max(0,1-remaining/310.0),2));
        g.fill(x+1,y+1,x+w+1,y+height+2,0x60121a22);
        g.fill(x,y,x+w,y+height,0xecc49156);
        g.fill(x+1,y+1,x+w-1,y+height-1,0xf1142b37);
        g.fill(x+5,y+5,x+7,y+height-5,0xff85c4ae);
        g.drawString(font,"✓  Обмен завершён · "+person,x+14,y+6,0xffffd18a,false);
        y+=22;
        g.drawString(font,"Отдал",x+14,y,0xffffb398,false);
        for(var line:left){g.drawString(font,line,x+73,y,0xffffecc9,false);y+=10;}
        y+=4;
        g.drawString(font,"Получил",x+14,y,0xff8fe3c7,false);
        for(var line:right){g.drawString(font,line,x+73,y,0xffffecc9,false);y+=10;}
    }
}
