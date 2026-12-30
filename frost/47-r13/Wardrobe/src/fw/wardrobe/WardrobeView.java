package fw.wardrobe;

import java.util.List;
import java.math.BigDecimal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid="frostwardrobe", value=Dist.CLIENT)
public final class WardrobeView {
    // Custom, pixel-aligned empty-slot pictograms. The inset matches vanilla's
    // slot geometry, with a cooler tint to distinguish clothing from armor.
    private static final String[][] ICONS = {
        { ".....++.....", "....++++....", ".....##.....", "...######...", "..########..", ".##########.",
          ".##+####+##.", ".##########.", "++++++++++++", "++++++++++++", "##........##", "##........##" },
        { "...++..++...", "..##++++##..", ".####++####.", "#####..#####", "##.##..##.##", "##.##+.##.##",
          "##.##..##.##", "##.##+.##.##", "++.##..##.++", "...##+.##...", "...##..##...", "...++++++..." },
        { "..++++++++..", "..###++###..", "..########..", "..+######+..", "..###..###..", "..###..###..",
          "..###..###..", "..###..###..", "..###..###..", "..###..###..", "..+++..+++..", "..+++..+++.." },
        { "............", ".++++..++++.", ".++++..++++.", ".####..####.", ".####..####.", ".####..####.",
          ".####..####.", "#####..#####", "#####..#####", "+++++..+++++", "............", "............" }
    };
    public static void draw(AbstractContainerScreen<?> screen, GuiGraphics g, boolean creative) {
        var p=Minecraft.getInstance().player;
        if(p==null) return;
        Clothes clothes=Clothes.of(p);
        int left=screen.getGuiLeft(), top=screen.getGuiTop();
        if(!creative) frame(g,left+Clothes.SHIELD_X,top+62,false);
        for(int i=0;i<Clothes.COUNT;i++) {
            int x=left+(creative?Clothes.creativeX(i):Clothes.X);
            int y=top+(creative?Clothes.creativeY(i):Clothes.y(i));
            frame(g,x,y,true);
            if(!clothes.getItem(i).isEmpty())continue;
            String[] icon=ICONS[i];
            for(int j=0;j<icon.length;j++) {
                for(int k=0;k<icon[j].length();) {
                    char c=icon[j].charAt(k);
                    int start=k++;
                    while(k<icon[j].length()&&icon[j].charAt(k)==c) k++;
                    if(c!='.')g.fill(x+2+start,y+2+j,x+2+k,y+3+j,c=='#'?0xFF536B79:0xFFB6DBE9);
                }
            }
        }
    }

    private static void frame(GuiGraphics g,int x,int y,boolean clothing) {
        g.fill(x-1,y-1,x+17,y+17,clothing?0xFF435766:0xFF373737);
        g.fill(x,y,x+17,y+17,clothing?0xFFEAF8FF:0xFFFFFFFF);
        g.fill(x,y,x+16,y+16,clothing?0xFF829BA9:0xFF8B8B8B);
    }

    private static Component value(ItemStack stack) {
        double n=FrostWardrobe.warmth(Minecraft.getInstance().player,stack).cold();
        String amount=(n>0?"+":"")+BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
        return Component.translatable("frostwardrobe.warmth",amount).withColor(0x99DFFE);
    }

    @SubscribeEvent public static void hover(ScreenEvent.Render.Post e) {
        if(!(e.getScreen() instanceof AbstractContainerScreen<?> s))return;
        boolean creative=s instanceof CreativeModeInventoryScreen c && c.isInventoryOpen();
        if(!creative && !(s instanceof InventoryScreen))return;
        var slot=s.getSlotUnderMouse();
        var mc=Minecraft.getInstance();
        if(slot==null || slot.hasItem() || !s.getMenu().getCarried().isEmpty() || mc.player==null)return;
        for(int i=0;i<Clothes.COUNT;i++){
            if(slot.x!=(creative?Clothes.creativeX(i):Clothes.X) || slot.y!=(creative?Clothes.creativeY(i):Clothes.y(i))) continue;
            var sample=Clothes.example(i);
            e.getGuiGraphics().renderComponentTooltip(mc.font,List.of(sample.getHoverName(),
                value(sample),Component.translatable("frostwardrobe.separate").withColor(0xB7BEC9)),
                e.getMouseX(),e.getMouseY());
            return;
        }
    }

    @SubscribeEvent public static void garment(ItemTooltipEvent e){
        if(Clothes.part(e.getItemStack())<0 || Minecraft.getInstance().player==null) return;
        var tip=e.getToolTip();
        int at=Math.min(tip.size(),1);
        tip.add(at,value(e.getItemStack()));
        tip.add(at+1,Component.translatable("frostwardrobe.separate").withColor(0xB7BEC9));
    }
}
