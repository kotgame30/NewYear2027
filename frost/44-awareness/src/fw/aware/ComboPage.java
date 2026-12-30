package fw.aware;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Local reference only. The caller owns the book transform and open/close state. */
final class ComboPage {
    private static final ResourceLocation MENU = texture("menu");
    private static final ResourceLocation[] PAGES = {texture("sheet0"), texture("sheet1"), texture("sheet2")};
    private static final int LEFT = 164, TOP = 164, PITCH = 50, WIDTH = 342, PAIRS = 15;
    private int selected;

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("frosteye", "textures/combopage/" + name + ".png");
    }

    private static void menu(GuiGraphics g, int x, int y, int w, int h, int u, int v) {
        g.blit(MENU, x, y, w, h, (float)u, (float)v, w, h, 1680, 861);
    }

    static void button(GuiGraphics g, boolean hover) {
        menu(g, 150, 95, 150, 55, hover ? 1146 : 994, 760);
    }

    private static int row(int x, int y) {
        if (x < LEFT || x >= LEFT + WIDTH || y < TOP || y >= TOP + PAIRS * PITCH) return -1;
        return (y - TOP) / PITCH;
    }

    void click(int x, int y) {
        int i = row(x, y);
        if (i >= 0) selected = i;
    }

    void render(GuiGraphics g, int mx, int my) {
        int over = row(mx, my);
        menu(g, 146, 80, 994, 861, 0, 0);
        menu(g, LEFT, TOP + selected * PITCH, WIDTH, PITCH, 994, selected * PITCH);
        if (over >= 0 && over != selected)
            menu(g, LEFT, TOP + over * PITCH, WIDTH, PITCH, 1336, over * PITCH);
        int page = selected % 6;
        g.blit(PAGES[selected / 6], 522, TOP, 600, 750,
                (page % 3) * 600f, (page / 3) * 750f, 600, 750, 1800, 1500);
    }
}
