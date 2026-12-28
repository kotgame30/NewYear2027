package shelterchecks;

import frostbases.Part;
import frostbases.PowerNode;
import frostbases.PowerType;
import frostbases.client.StationScreen;
import java.io.File;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Loopback QA only. The offhand marker exists exclusively in the test
 * inventory. All actions go through the rendered button and vanilla use key. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class CombatHands {
    private static final BlockPos POST=new BlockPos(100,10,98);
    private static boolean seated,pressed;
    private static int panel,lock;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(pressed || !Boolean.getBoolean("frostbases.clientCheck") ||
            !"combatPair".equals(System.getProperty("frostbases.capture")))return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.getCurrentServer()==null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:") ||
            !Part.SPANNER.is(mc.player.getMainHandItem()) ||
            mc.player.distanceToSqr(POST.getCenter())>=7.3 ||
            !(mc.level.getBlockEntity(POST) instanceof PowerNode n) || n.type()!=PowerType.LANCER)return;
        var marker=mc.player.getOffhandItem();
        if(!seated && marker.is(Items.COMPASS) && mc.screen instanceof StationScreen screen){
            var m=screen.getMenu();
            if(m.type!=PowerType.LANCER || !m.panel.getBoolean("owner") ||
                !m.panel.getString("guidance").contains("За рычаги") || ++panel<6)return;
            seated=true;
            Screenshot.grab(new File("."),"manual-lever.png",mc.getMainRenderTarget(),
                msg->System.out.println("FROSTBASES SCREEN manual-lever"));
            GuideClient.click(screen,screen.getGuiLeft()+60,screen.getGuiTop()+174);
            System.out.println("FROSTBASES MANUAL front-page lever");
        }
        if(seated && marker.is(Items.CLOCK) && mc.screen==null && (n.dial()>>7&7)==2 && ++lock>=3){
            pressed=true;
            System.out.println("FROSTBASES MANUAL native use at "+mc.hitResult);
            KeyMapping.click(mc.options.keyUse.getKey());
        }
    }
}
