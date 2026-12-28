package shelterchecks;

import frostbases.client.StationScreen;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Four short views in the existing local trials. Does not change input,
 * camera direction, displayed information or the trial's timing. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class MarketLens {
    private static final String MODE=System.getProperty("frostbases.capture","");
    private static final Set<String> SEEN=new HashSet<>();
    private static String last="";
    private static int steady;
    private static String view(Minecraft mc){
        if(mc.screen instanceof StationScreen s){
            var t=s.getMenu().panel;
            if(t.getBoolean("choose") || !t.getBoolean("owner") || t.getBoolean("on"))return "";
            return switch(s.getMenu().type){
                case SENTRY -> t.getString("mark").contains("Снег")?"return-snow":"";
                case SNARE -> t.getString("mark").contains("Срез")?"return-thread":"";
                case VIEWER -> t.getString("mark").contains("Обрывок")?"return-paper":"";
                default -> "";
            };
        }
        if(!MODE.equals("marketPair") || mc.screen!=null || SEEN.contains("delivery-slot") ||
            !mc.player.getMainHandItem().isEmpty() || mc.player.distanceToSqr(101.5,10,96.6)>.3)return "";
        try{
            var field=Gui.class.getDeclaredField("overlayMessageString");
            if(field.trySetAccessible() && field.get(mc.gui) instanceof Component msg && msg.getString().contains("Снежки") &&
                msg.getString().contains("без прохода"))return "delivery-slot";
        }catch(ReflectiveOperationException ignored){/* optional screenshot */}
        return "";
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(!Boolean.getBoolean("frostbases.clientCheck") ||
            !MODE.equals("marketPair") && !MODE.equals("photoPair"))return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.getCurrentServer()==null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:"))return;
        String id=view(mc);
        if(!id.equals(last)){last=id;steady=0;}
        if(id.isEmpty() || ++steady<3 || !SEEN.add(id))return;
        Screenshot.grab(new File("."),id+".png",mc.getMainRenderTarget(),
            msg->System.out.println("FROSTBASES SCREEN "+id));
    }
}
