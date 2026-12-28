package shelterchecks;

import frostbases.PrintMenu;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Screenshots only in the two explicit loopback verification runs. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class DuelLens {
    private static final String MODE=System.getProperty("frostbases.capture","");
    private static final Set<String> SEEN=new HashSet<>();
    private static String last="";
    private static int steady;
    private static boolean previous,hidden;
    private static String scene(Minecraft mc){
        if(mc.player==null || mc.level==null || mc.getCurrentServer()==null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:"))return "";
        if(mc.player.containerMenu instanceof PrintMenu && mc.screen!=null)return "evidence";
        if(mc.screen!=null)return "";
        double z=mc.player.getZ();
        if(Math.abs(z-42.5)<.02)return "bridge";
        if(Math.abs(z-65.5)<.02)return "kiosks";
        if(Math.abs(z-71.6)<.02)return "counter";
        if(Math.abs(z-95.35)<.02)return "studio";
        if(Math.abs(z-95.55)<.02)return "alarm";
        if(Math.abs(z-97.65)<.02)return "tray";
        return "";
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("frostbases.clientCheck") ||
            !MODE.equals("duelPair") && !MODE.equals("duelSwap"))return;
        var mc=Minecraft.getInstance();
        var id=scene(mc);
        if(!last.equals(id)){
            if(hidden){mc.options.hideGui=previous;hidden=false;}
            last=id;steady=0;
        }
        if(id.isEmpty() || SEEN.contains(id))return;
        if(!hidden && !id.equals("evidence")){
            previous=mc.options.hideGui;mc.options.hideGui=true;hidden=true;
        }
        int wait=switch(id){case "bridge","kiosks" -> 48;case "studio" -> 134;case "tray","evidence" -> 7;default -> 10;};
        if(++steady<wait)return;
        SEEN.add(id);
        var name="duel-"+(MODE.equals("duelSwap")?"b-":"a-")+id;
        Screenshot.grab(new File("."),name+".png",mc.getMainRenderTarget(),
            msg->System.out.println("FROSTBASES SCREEN "+name));
    }
}
