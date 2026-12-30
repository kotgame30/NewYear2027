package fw.season;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Local notebook. No chat, logs, local cache or clipboard. */
final class FolioScreen extends Screen {
    private final Pages.Sheet sheet;
    private static final int PAPER=0xfff0e2bc, INK=0xff2e312d, RULE=0xffbead83, STAMP=0xff98422c;
    private int x, y, w, h, top, shown, scroll, focus = -1;
    private List<FormattedCharSequence> lines = List.of();
    private boolean sent;

    private FolioScreen(Pages.Sheet sheet) {
        super(Component.literal(sheet.heading()));
        this.sheet = sheet;
    }
    static void accept(Pages.Sheet view) {
        var mc = Minecraft.getInstance();
        if (view.token() == 0) {
            if (mc.screen instanceof FolioScreen) mc.setScreen(null);
        } else if (mc.player != null && mc.player.isAlive() && (mc.screen == null || mc.screen instanceof FolioScreen))
            mc.setScreen(new FolioScreen(view));
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() {
        w = Math.min(398, width - 18);
        h = Math.min(286, height - 12);
        x = (width-w)/2;
        y = (height-h)/2;
        int n = sheet.labels().size();
        top = y + h - 24 - ((n+1)/2) * 25;
        shown = Math.max(1,(top-y-49)/11);
        lines = new ArrayList<>();
        for (String line : sheet.body().split("\n",-1)) {
            if (line.isEmpty()) lines.add(FormattedCharSequence.EMPTY);
            else lines.addAll(font.split(Component.literal(line), w-51));
        }
        scroll = Math.clamp(scroll,0,Math.max(0,lines.size()-shown));
    }
    private void label(GuiGraphics g, String value, int a, int b, int max, int color) {
        if (font.width(value) <= max) g.drawString(font,value,a,b,color,false);
        else {
            var text = font.split(Component.literal(value),max);
            for (int i=0;i<Math.min(2,text.size());i++)
                g.drawString(font,text.get(i),a,b-5+i*10,color,false);
        }
    }
    private int left(int i) { return x+15+(i%2)*((w-26)/2); }
    private int baseline(int i) { return top+(i/2)*25; }
    private int span(int i) { return i%2==0 && i==sheet.labels().size()-1 ? w-30 : (w-34)/2; }
    private boolean hit(int i,double a,double b) {
        return a>=left(i) && a<left(i)+span(i) && b>=baseline(i) && b<baseline(i)+23;
    }
    private boolean closeHit(double a, double b) {
        return a>=x+w-34 && a<x+w-5 && b>=y+4 && b<y+32;
    }
    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        // Screen.render applies the configured blur. Draw the paper after that single pass.
        super.render(g,mx,my,delta);
        int right = x+w, end = y+h;
        g.fill(x+4,y+4,right+5,end+5,0x66091218);
        g.fill(x-2,y-2,right+2,end+2,0xff463f33);
        g.fill(x,y,right,end,PAPER);
        g.fill(x+4,y,x+8,end,0xff285951);
        g.fill(x+12,y+5,right-6,y+30,0xffe6d3a8);
        for (int k=y+8;k<end-4;k+=12) g.fill(x+3,k,x+9,k+1,0xffe3d5ad);
        label(g,sheet.heading(),x+20,y+14,w-56,INK);
        g.drawString(font,"×",right-22,y+13,closeHit(mx,my)?0xffc45728:INK,false);
        g.fill(x+16,y+34,right-15,y+35,RULE);
        for (int i=0;i<shown && i+scroll<lines.size();i++) {
            g.drawString(font,lines.get(i+scroll),x+21,y+42+i*11,INK,false);
        }
        int limit = Math.max(0,lines.size()-shown);
        if (limit > 0) {
            int a=y+41, bar=top-a-7;
            int knob=Math.max(9,bar*shown/lines.size());
            int start=a+(bar-knob)*scroll/limit;
            g.fill(right-16,a,right-14,a+bar,RULE);
            g.fill(right-17,start,right-13,start+knob,STAMP);
        }
        for (int i=0;i<sheet.labels().size();i++) {
            boolean on=hit(i,mx,my) || i==focus;
            int a=left(i), b=baseline(i), wide=span(i);
            g.fill(a,b,a+wide,b+23,on?0xff285951:0xffcbb88f);
            g.fill(a,b,a+2,b+23,on?0xfff4a246:STAMP);
            label(g,sheet.labels().get(i),a+7,b+8,wide-11,on?0xfffcf8df:INK);
        }
        g.fill(x+15,end-21,right-15,end-20,RULE);
        String footer=limit>0 ? "Колесо или ↑ ↓    "+(scroll+1)+" / "+(limit+1) : "Личная запись";
        g.drawString(font,footer,x+19,end-15,0xff695b44,false);
        g.drawString(font,"Стол",right-80,end-15,tableHit(mx,my)?STAMP:0xff285951,false);
        g.drawString(font,"Esc",right-39,end-15,STAMP,false);
    }
    private boolean tableHit(double a,double b) {
        return a>=x+w-87 && a<x+w-49 && b>=y+h-20 && b<y+h-1;
    }
    private void press(int slot) {
        if (sent) return;
        sent = true;
        PacketDistributor.sendToServer(new Pages.Click(sheet.token(),slot));
        minecraft.setScreen(null);
    }
    @Override public void onClose() { press(-1); }
    @Override public boolean mouseClicked(double a,double b,int button) {
        if (button != 0) return false;
        if (tableHit(a,b)) { onClose(); TableWire.open(); return true; }
        if (closeHit(a,b)) { onClose(); return true; }
        for (int i=0;i<sheet.labels().size();i++) if (hit(i,a,b)) { press(i); return true; }
        return false;
    }
    @Override public boolean mouseScrolled(double a,double b,double across,double up) {
        scroll = Math.clamp(scroll-(int)Math.signum(up)*2,0,Math.max(0,lines.size()-shown));
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        int n=sheet.labels().size();
        if (key==GLFW.GLFW_KEY_UP || key==GLFW.GLFW_KEY_DOWN)
            return mouseScrolled(0,0,0,key==GLFW.GLFW_KEY_UP?1:-1);
        if (key==GLFW.GLFW_KEY_TAB && n>0) {
            focus = Math.floorMod(focus+(hasShiftDown() ? -1 : 1), n);
            return true;
        }
        if (key==GLFW.GLFW_KEY_ENTER && focus>=0) { press(focus); return true; }
        return super.keyPressed(key,scan,mods);
    }
}
