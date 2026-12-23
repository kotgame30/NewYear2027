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
    private static String capture;
    private static int captureTicks;
    private static boolean lab() {
        var mc = Minecraft.getInstance();
        return Boolean.getBoolean("frostbases.clientCheck") && mc.player != null && mc.level != null &&
            mc.getCurrentServer() != null && mc.getCurrentServer().ip.startsWith("127.0.0.1:");
    }

    @SubscribeEvent public static void scene(net.neoforged.neoforge.client.event.ClientChatReceivedEvent.System e) {
        if (!lab() || !"design".equals(System.getProperty("frostbases.capture"))) return;
        String input = e.getMessage().getString();
        if (!input.matches("FB_FRAME [a-z0-9-]{1,42}")) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        capture = input.substring(9);
        mc.options.hideGui = true;
        if (capture.equals("pack")) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (capture.equals("hand")) mc.options.hideGui = false;
        captureTicks = 0;
    }
    @SubscribeEvent public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        if (!lab() || capture == null || captureTicks < 12) return;
        var mc = Minecraft.getInstance();
        final String name = capture;
        if (name.endsWith("-storage")) {
            var inv = mc.player.getInventory();
            if (inv.countItem(net.minecraft.world.item.Items.DIAMOND)!=2 ||
                    !inv.getItem(9).isEmpty() || !inv.getItem(11).isEmpty() ||
                    inv.countItem(net.minecraft.world.item.Items.DIRT) != 0)
                throw new AssertionError("Client inventory after deposit does not match server");
            System.out.println("FROSTBASES OK backpack synchronised " + name);
        }
        Screenshot.grab(new File("."), name + ".png", mc.getMainRenderTarget(),
            msg -> System.out.println("FROSTBASES SCREEN " + name));
        if (name.equals("pack")) mc.setScreen(null);
        capture = null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("frostbases.clientCheck")) return;
        var mc = Minecraft.getInstance();
        if (Scenario.soloMode(System.getProperty("frostbases.check", ""))) {
            if (Scenario.soloDone) { mc.stop(); return; }
            if (Scenario.takePhoto && mc.level != null && mc.player != null && mc.screen == null) {
                time++;
                mc.options.hideGui = time < 30;
                if (time == 28) Screenshot.grab(new File("."), "workshop.png", mc.getMainRenderTarget(), msg -> {});
                if (time >= 30 && time < 162) {
                    int slot = (time - 30) / 22;
                    mc.player.getInventory().selected = slot;
                    if ((time-30)%22 == 20) Screenshot.grab(new File("."), "hand-"+slot+".png",
                        mc.getMainRenderTarget(), msg -> { if (slot == 5) Scenario.takePhoto = false; });
                }
            }
            return;
        }
        if (mc.screen instanceof DisconnectedScreen && joined) { mc.stop(); return; }
        if (mc.player == null || mc.level == null || mc.getCurrentServer() == null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:")) return;
        joined = true;
        if ("design".equals(System.getProperty("frostbases.capture"))) {
            if (capture != null) captureTicks++;
            return;
        }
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
