package shelterchecks;

import java.io.File;
import java.util.HashSet;
import frostbases.Panel;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="frostbases_checks", value=Dist.CLIENT)
public final class ProofClient {
    private static final HashSet<String> saved = new HashSet<>();
    private static Panel last;
    private static int time;
    private static boolean joined;
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("frostbases.clientCheck")) return;
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof DisconnectedScreen && joined) { mc.stop(); return; }
        if (mc.player == null || mc.level == null || mc.getCurrentServer() == null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:")) return;
        joined = true;
        if (!(mc.screen instanceof AbstractContainerScreen<?> gui) || !(gui.getMenu() instanceof Panel m)) {
            last = null; return;
        }
        if (last != m) { last = m; time = 0; }
        time++;
        String title = m.view().title() + m.view().style();
        if (time == 8 && saved.add(title)) {
            Screenshot.grab(new File("."), "panel-" + saved.size() + ".png", mc.getMainRenderTarget(),
                msg -> System.out.println("FROSTBASES SCREEN " + title));
        }
        if (time == 14 && m.view().title().equals("Новое убежище")) {
            int index = -1;
            for (int i=0; i<m.view().lines().size(); i++)
                if (m.view().lines().get(i).text().startsWith("Закрепить")) index=i;
            if (index < 0) throw new AssertionError("Registration action missing");
            mc.gameMode.handleInventoryButtonClick(m.containerId, m.code(index));
            System.out.println("FROSTBASES CLIENT CONFIRMED");
        }
    }
}
