package fw.lynx;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid="frostlynx", value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class StashScreen extends AbstractContainerScreen<StashMenu> {
    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        event.register(Stash.MENU.get(), StashScreen::new);
    }

    public StashScreen(StashMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 151;
    }

    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        super.render(g, x, y, dt);
        renderTooltip(g, x, y);
    }

    @Override protected void renderBg(GuiGraphics g, float dt, int mx, int my) {
        int l = leftPos, t = topPos;
        g.fill(l - 2, t - 2, l + imageWidth + 2, t + imageHeight + 2, 0xff0a1219);
        g.fill(l - 1, t - 1, l + imageWidth + 1, t + imageHeight + 1, 0xff62849b);
        g.fillGradient(l, t, l + imageWidth, t + imageHeight, 0xff163348, 0xff0c1a28);
        g.fill(l + 10, t + 47, l + imageWidth - 10, t + 48, 0xff345164);
        for (var slot : menu.slots) {
            int x = l + slot.x, y = t + slot.y;
            int edge = slot.index < 3 ? 0xffefb763 : 0xff39576e;
            g.fill(x - 1, y - 1, x + 17, y + 17, edge);
            g.fill(x, y, x + 16, y + 16, 0xff0b1c28);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        g.drawCenteredString(font, title, imageWidth / 2, 8, 0xffffe0a6);
        g.drawString(font, playerInventoryTitle, 8, 55, 0xffb6dbeb, false);
    }
}
