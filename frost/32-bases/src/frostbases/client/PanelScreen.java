package frostbases.client;

import frostbases.FrostBases;
import frostbases.Panel;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid=FrostBases.ID, value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class PanelScreen extends AbstractContainerScreen<Panel> {
    private static final int INK = 0xff12191a, STEEL = 0xff343d3e, RIM = 0xff75817f;
    private static final int BONE = 0xffebe4ca, MUTED = 0xffbac5b9, AMBER = 0xfff0aa45, HOT = 0xffff9276;
    private final Panel.View view;
    private int ticks;
    private boolean sent;
    private Key hover;

    @SubscribeEvent public static void screens(RegisterMenuScreensEvent event) {
        event.register(FrostBases.PANEL.get(), PanelScreen::new);
    }
    private PanelScreen(Panel menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        view = menu.view();
        ticks = view.ticks();
        imageWidth = 296;
        imageHeight = 210;
    }
    @Override protected void containerTick() { if (ticks > 0) ticks--; }
    @Override protected void init() {
        super.init();
        for (int i = 0; i < view.lines().size(); i++) {
            if (i < view.cells()) {
                int columns = Math.min(view.cells(), 3);
                addRenderableWidget(new Key(i, 17 + (3 - columns) * 19 + i % 3 * 38,
                    59 + (3 - (view.cells() + 2) / 3) * 19 + i / 3 * 38, 35, 35));
            } else if (view.style() != Panel.Style.LIST) {
                addRenderableWidget(new Key(i, 145, 128 + (i - view.cells()) * 23, 132, 26));
            } else {
                int space = (5 - view.lines().size()) * 10;
                addRenderableWidget(new Key(i, 17, 55 + space + i * 24, imageWidth - 34, 21));
            }
        }
        addRenderableWidget(new Key(-1, imageWidth - 32, 10, 20, 16));
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        hover = null;
        super.render(g, mx, my, partial);
        if (hover != null && !hover.line.icon().isEmpty())
            g.renderTooltip(font, hover.line.icon(), mx, my);
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        int accent = view.style() == Panel.Style.RAID ? HOT : AMBER;
        bevel(g, x + 3, y + 4, w, h, 0x98000000, 0x88000000, 0x88000000);
        bevel(g, x, y, w, h, INK, 0xff8b9185, 0xff434d4e);
        bevel(g, x + 5, y + 5, w - 10, h - 10, 0xff1a2021, STEEL, 0xff1e2728);
        g.fill(x + 9, y + 9, x + w - 9, y + 29, 0xff303838);
        for (int i = 0; i < 3; i++)
            g.fill(x + 16 + 4*i, y + 20 - 3*i, x + 19 + 4*i, y + 24, accent);
        g.drawString(font, view.title(), x + 36, y + 15, BONE, false);
        g.drawString(font, view.summary(), x + 17, y + 36, MUTED, false);
        g.fill(x + 16, y + 49, x + w - 16, y + 50, 0xff4a5451);
        g.fill(x + 16, y + 177, x + w - 16, y + 178, 0xff4a5451);
        int lineY = y + 183;
        for (var row : font.split(Component.literal(view.note()), w - 34)) {
            g.drawString(font, row, x + 17, lineY, view.note().endsWith("!") ? HOT : MUTED, false);
            lineY += 10;
        }
        if (view.style() != Panel.Style.LIST) {
            g.fill(x + 135, y + 61, x + 136, y + 169, 0xff495451);
            if (view.style() == Panel.Style.RAID) {
                g.drawString(font, "ДО ЗАКРЫТИЯ", x + 148, y + 71, accent, false);
                int seconds = (ticks + 19) / 20;
                g.drawString(font, String.format("%02d  :  %02d", seconds / 60, seconds % 60),
                    x + 148, y + 91, BONE, false);
                g.fill(x + 148, y + 108, x + 272, y + 112, INK);
                g.fill(x + 148, y + 108, x + 148 + 124 * ticks / Math.max(1, view.ticks()), y + 112, accent);
                g.drawString(font, "1 шт. за выбор", x + 148, y + 132, MUTED, false);
            } else {
                long filled = view.lines().stream().limit(view.cells()).filter(i -> !i.icon().isEmpty()).count();
                g.drawString(font, "ХРАНИЛИЩЕ", x + 148, y + 69, accent, false);
                g.drawString(font, "Занято  " + filled + " / " + view.cells(), x + 148, y + 88, BONE, false);
                for (int i = 0; i < view.cells(); i++)
                    g.fill(x + 148 + 13*i, y + 105, x + 158 + 13*i, y + 110, i < filled ? accent : 0xff485252);
            }
        }
    }
    private static void bevel(GuiGraphics g, int x, int y, int w, int h, int edge, int light, int face) {
        g.fill(x + 2, y, x + w - 2, y + h, edge);
        g.fill(x, y + 2, x + w, y + h - 2, edge);
        g.fill(x + 2, y + 1, x + w - 2, y + h - 2, light);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, face);
    }
    private void choose(int i) {
        if (i < 0) { onClose(); return; }
        if (sent || minecraft.gameMode == null) return;
        sent = true;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.code(i));
    }
    private final class Key extends Button {
        private final Panel.Line line;
        private final boolean cell, close;
        Key(int i, int x, int y, int width, int height) {
            super(leftPos + x, topPos + y, width, height,
                Component.literal(i < 0 ? "Закрыть" : view.lines().get(i).text()), b -> choose(i), DEFAULT_NARRATION);
            close = i < 0;
            line = close ? null : view.lines().get(i);
            cell = !close && i < view.cells();
            active = close || line.enabled();
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float t) {
            boolean focus = isHoveredOrFocused();
            int x = getX(), y = getY(), mid = y + height / 2;
            int face = active ? focus ? 0xff606843 : cell ? 0xff343f40 : 0xff424d43 : 0xff273132;
            bevel(g, x, y, width, height, active && focus ? AMBER : INK, active ? RIM : STEEL, face);
            if (close) { g.drawCenteredString(font, "×", x + width/2, mid - 4, BONE); return; }
            if (isHovered()) hover = this;
            boolean icon = !line.icon().isEmpty();
            if (icon) {
                int ix = x + (cell ? width/2 - 8 : 5);
                g.renderItem(line.icon(), ix, mid - 8);
                g.renderItemDecorations(font, line.icon(), ix, mid - 8);
            }
            if (!cell) {
                int offset = icon ? 26 : 10;
                g.drawString(font, font.plainSubstrByWidth(line.text(), width - offset - 12),
                    x + offset, mid - 4, active ? BONE : MUTED, false);
                if (active) g.fill(x + width - 8, mid - 2, x + width - 5, mid + 2, AMBER);
            }
        }
    }
}
