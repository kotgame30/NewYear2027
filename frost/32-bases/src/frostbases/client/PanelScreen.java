package frostbases.client;

import frostbases.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import static frostbases.Panel.Mark.*;
import static frostbases.Panel.Style.*;

/** One set of controls. Series change the chassis, illustrations and badge, never hit targets. */
@EventBusSubscriber(modid=FrostBases.ID, value=Dist.CLIENT)
public final class PanelScreen extends AbstractContainerScreen<Panel> {
    private static final int INK = 0xff111519, GREEN = 0xffb8df94;
    private static final int PAPER = 0xfff4e6c7, MUTED = 0xffbdc7c4, HOT = 0xffff9278;
    private static final ResourceLocation ICONS = sprite("symbols"), GRID_PAPER = sprite("blueprint");
    private final ResourceLocation caseArt, panorama;
    private final Panel.View v;
    private final Inventory inventory;
    private final int accent;
    private final Dials brass;
    private final Dials.Hand reserve = new Dials.Hand();
    private int ticks;
    private boolean sent;
    private Key hover;
    private int mouseX,mouseY;
    private String detail;
    private final Dials.Reading reading=new Dials.Reading();
    // Repair consumes a single untouched stack from the main 36 slots. Never
    // add stacks together here, and leave the final decision to the menu.
    private int kits(){
        int largest=0;
        for(int i=0;i<36;i++){
            var stack=inventory.getItem(i);
            if(Part.REPAIR_KIT.clean(stack))largest=Math.max(largest,stack.getCount());
        }
        return largest;
    }
    // The title, status and action cells use the game font at normal scale.
    // The ribbon also opens the exact text that the server sent to this menu.
    private void block(GuiGraphics g,String value,int x,int y,int w,int h,int color,boolean middle) {
        Dials.rows(g,font,value,x,y,w,h,color,middle);
        if(mouseX>=x-2 && mouseX<x+w+2 && mouseY>=y-1 && mouseY<y+h+1 &&
            font.split(Component.literal(value),w).size()>Math.max(1,h/font.lineHeight))detail=value;
    }

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(FrostBases.ID, "textures/gui/" + name + ".png");
    }
    @SubscribeEvent public static void screens(RegisterMenuScreensEvent event) {
        event.register(FrostBases.PANEL.get(), PanelScreen::new);
    }
    private PanelScreen(Panel menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        v = menu.view(); this.inventory = inventory;
        brass = Dials.of(v.series());
        caseArt = brass.art("face");
        panorama = sprite("outpost_" + v.series().getSerializedName());
        ticks = v.ticks();
        imageWidth = 312; imageHeight = 222;
        accent = v.style() == RAID || v.style() == FAULT || v.style() == BREACH ? HOT :
            switch (v.series()) { case STANDARD -> 0xffffca6b; case DESPICABLE -> 0xffffd14d; case PHINEAS -> 0xffffa4ee; };
    }
    @Override protected void containerTick() { if (ticks > 0) ticks--; }
    @Override protected void init() {
        super.init();
        int count = v.lines().size();
        for (int i = 0; i < count; i++) {
            if (v.style() == GRID) {
                if (i < v.cells()) {
                    int row = i / 3, inRow = Math.min(3, v.cells()-row*3);
                    addRenderableWidget(new Key(i, 19 + (3-inRow)*12 + (i%3)*24,
                        66 + (3-(v.cells()+2)/3)*12 + row*24, 23, 23));
                } else if (i >= v.pack() && v.pack() >= 0) {
                    int j = i - v.pack();
                    addRenderableWidget(new Key(i, 109 + (j%9)*20, 61 + (j/9)*20 + (j>=27 ? 6 : 0), 19, 19));
                } else if (i == v.cells()) {
                    addRenderableWidget(new Key(i, 106, 153, 185, 23));
                } else addRenderableWidget(new Key(i, 17, 151, 77, 23));
            } else if (v.style() == RAID) {
                int row = i / 3, columns = Math.min(3, v.cells()-row*3);
                addRenderableWidget(new Key(i, 148 + (3-columns)*23 + i%3*46,
                    92 + row*42 + (v.cells()<=3 ? 14 : 0), 41, 39));
            } else {
                int step = count >= 5 ? 23 : 28;
                addRenderableWidget(new Key(i, 135, 61 + (116-count*step)/2 + i*step, 159, step-2));
            }
        }
        addRenderableWidget(new Key(-1, 277, 13, 17, 17));
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        hover = null;
        mouseX=mx;mouseY=my;detail=null;
        super.render(g, mx, my, partial);
        boolean held=reading.ready(mx,my);
        if(held && detail!=null)g.renderTooltip(font,font.split(Component.literal(detail),Math.min(224,width-32)),mx,my);
        else if(held && v.style()==HOME && mx>=leftPos+17 && mx<leftPos+129 && my>=topPos+119 && my<topPos+178) {
            String hint=menu.standby()==-2?"Резерв отключён. Отдели свою сеть от чужой.":
                "Подведи свой кабель снизу. Когда батареи разрядятся, ядро поддержит вход, тревогу и свет. Защита после выхода сохранится и без питания.";
            int flow=menu.standby();
            String time=flow>0?" При текущей нагрузке осталось около "+Math.max(1,menu.charge()/flow/20)+" с.":"";
            g.renderTooltip(font,font.split(Component.literal(menu.charge()+" из "+v.capacity()+" FE. "+hint+time),202),mx,my);
        }
        if (hover != null && !hover.close) {
            ItemStack item = hover.item();
            if (!item.isEmpty()) {
                var lines = new ArrayList<>(getTooltipFromItem(minecraft, item));
                var l = hover.line;
                if (v.style() == RAID) lines.add(Component.literal("ЛКМ · взять одну вещь").withStyle(ChatFormatting.GOLD));
                else if (l.enabled() && l.single()) lines.add(Component.literal(
                    (hover.pack || hover.shortcut ? "Вложить" : "Забрать") + " · ЛКМ всё / ПКМ 1").withStyle(ChatFormatting.GOLD));
                else lines.add(Component.literal(l.text()).withStyle(ChatFormatting.GRAY));
                g.renderTooltip(font, lines, item.getTooltipImage(), item, mx, my);
            } else if (held && v.style()==GRID && hover.line.mark()==EYE) {
                g.renderTooltip(font,font.split(Component.literal("Посмотреть, сколько вещей могут унести за один рейд. Содержимое сейфа не изменится."),190),mx,my);
            } else if (held && hover.clipped) g.renderTooltip(font, font.split(hover.getMessage(),228), mx, my);
        }
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        Dials.back(g,caseArt,x,y,imageWidth,imageHeight);
        icon(g, switch(v.style()) {
            case HOME, SETUP -> SCOPE; case FAULT -> REPAIR; case GRID, BIND -> LOCK;
            case RAID -> PICK; case BREACH -> LOCK; default -> KEY;
        }, x+23, y+16, PAPER);
        String title = switch (v.series()) {
            case STANDARD -> v.title();
            case DESPICABLE -> v.style() == HOME ? "Банано-ядро" :
                v.style() == GRID && v.cells()>0 ? "Сейф «Не трогать!»" : v.title();
            case PHINEAS -> v.style() == HOME ? "Ядро-инатор" :
                v.style() == GRID && v.cells()>0 ? "Сейф-инатор" : v.title();
        };
        block(g,title,x+48,y+11,147,19,PAPER,false);
        String brand=switch(v.series()){
            case STANDARD -> "НИИ Мороз";
            case DESPICABLE -> "Бюро Грю";
            case PHINEAS -> "Инаторы";
        };
        Dials.line(g,font,brand,x+205,y+17,53,accent,true);
        brass.bulb(g,x+265,y+20,accent==HOT?Dials.RED:v.style()==GRID?Dials.AMBER:Dials.GREEN);
        icon(g, INFO, x+20, y+190, accent);
        block(g,v.note(),x+43,y+184,247,27,v.note().endsWith("!")?HOT:MUTED,false);
        if (v.style() == GRID) storage(g, x, y);
        else {
            if (v.style() == HOME) dashboard(g, x, y);
            else drawing(g, x, y);
            if (v.style() == RAID) timer(g, x, y);
            else {
                int mid = x+214;
                String summary = v.summary();
                if (v.style()==SETUP && v.lines().getFirst().text().contains("×") && !summary.contains("сейчас"))
                    summary = "Размер убежища";
                block(g,summary,mid-78,y+37,156,20,accent,true);
                g.fill(x+137, y+57, x+292, y+58, 0xff59605c);
            }
        }
    }

    private void dashboard(GuiGraphics g, int x, int y) {
        g.blit(panorama, x+17, y+38, 0f, 0f, 112, 65, 112, 65);
        g.fill(x+17, y+91, x+129, y+103, 0xc60c1318);
        g.drawCenteredString(font, "Щит после выхода", x+73, y+93, PAPER);
        g.fill(x+17, y+103, x+129, y+179, INK);
        icon(g, USER, x+20, y+107, accent);
        String owner = v.occupied() < 0 && v.lines().size() < 4 ? "Гостевой доступ" : inventory.player.getGameProfile().getName();
        boolean longName=font.width(owner)>92;
        Dials.line(g,font,owner,x+35,y+109,91,PAPER,false);
        if(longName && mouseX>=x+35 && mouseX<x+129 && mouseY>=y+107 && mouseY<y+119)detail=owner;
        int stateColor=menu.standby()==0 && menu.charge()>0?GREEN:accent;
        String supply=menu.standby()>0?"Резерв −"+menu.standby()+" FE/т":menu.standby()==-2?"Чужая сеть":
            menu.standby()<0?"Кабель снизу":menu.charge()==0?"Резерв пуст":"Резерв готов";
        icon(g, CHECK, x+20, y+121, stateColor);
        block(g,supply,x+35,y+119,93,18,stateColor,false);
        icon(g, LOCK, x+20, y+135, accent);
        String state = v.occupied() < 0 ? (v.lines().size()<4 ? "Доступ к ядру" : "Без сейфа") : "Сейф  " + v.occupied() + " / " + v.slots();
        Dials.line(g,font,state,x+35,y+137,91,MUTED,false);
        brass.gauge(g,x+20,y+151,0,reserve.read(Dials.ratio(menu.charge(),v.capacity())));
        Dials.line(g,font,menu.charge()+" FE",x+47,y+152,78,PAPER,true);
        Dials.line(g,font,"из "+v.capacity()+" FE",x+47,y+164,78,accent,true);
    }
    private void drawing(GuiGraphics g, int x, int y) {
        g.blit(GRID_PAPER, x+17, y+38, 0f, 0f, 112, 106, 112, 106);
        int cx = x+73;
        g.fill(x+17, y+144, x+129, y+179, INK);
        if (v.style() == SETUP) {
            int span = 2*v.radius()+1, h = 2*v.height()+1;
            int half = Math.min(46, 27+v.radius()*2);
            int up = Math.clamp(Math.round(half*h*.69f/span), 8, 28);
            int cy = y+86;
            for (int dx : new int[]{-half,0,half}) {
                int z = dx == 0 ? -half/2 : 0;
                g.fill(cx+dx, cy-up+z, cx+dx+1, cy+up+z, 0xff8cabb0);
            }
            rhombus(g, cx, cy-up, half, 0xffabcfd7);
            rhombus(g, cx, cy+up, half, accent);
            model(g, cx, cy, 2.1f);
            g.drawCenteredString(font, span + " × " + h + " × " + span, cx, y+149, PAPER);
            Dials.line(g,font,"Радиус · "+v.radius(),x+19,y+163,108,accent,true);
        } else if(v.style()==FAULT){
            model(g,cx,y+80,4.1f);
            brass.slip(g,x+21,y+116,104,26);
            g.renderFakeItem(Part.REPAIR_KIT.stack(),x+26,y+121);
            int amount=kits();
            Dials.rows(g,font,amount==0?"Нужен ремкомплект":"В одной ячейке · "+amount,x+45,y+119,75,19,0xff653219,true);
            brass.bulb(g,x+31,y+153,Dials.RED);
            Dials.line(g,font,"РЕМОНТ",x+44,y+149,74,HOT,true);
            Dials.line(g,font,"Защита сохранена",x+19,y+163,108,PAPER,true);
            if(mouseX>=x+21 && mouseX<x+125 && mouseY>=y+116 && mouseY<y+142)
                detail="Собери нужное число обычных ремкомплектов в одной ячейке рюкзака. Нажми «Починить».";
        } else {
            model(g, cx, y+89, 5.35f);
            String top = switch(v.style()) {
                case FAULT -> "НЕИСПРАВНО"; case RAID -> "ВСКРЫТО"; case BREACH -> "ПОД ЗАМКОМ";
                case BIND -> "СЕЙФ"; default -> "УПРАВЛЕНИЕ";
            };
            g.drawCenteredString(font, top, cx, y+149, accent);
            String brand = switch (v.series()) { case STANDARD -> "Экспедиция";
                case DESPICABLE -> "КБ «Банан»"; case PHINEAS -> "Цех инаторов"; };
            g.drawCenteredString(font, brand, cx, y+163, MUTED);
        }
    }
    private void model(GuiGraphics g, int cx, int cy, float scale) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 150f*(1-scale));
        g.pose().scale(scale, scale, scale);
        g.renderItem(v.model(), -8, -8);
        g.pose().popPose();
    }
    private void rhombus(GuiGraphics g, int cx, int cy, int half, int c) {
        for (int j=0; j<half; j+=2) {
            int z = (half-j)/2;
            for (int dx : new int[]{j,-j-1}) {
                g.fill(cx+dx, cy-z, cx+dx+2, cy-z+1, c);
                g.fill(cx+dx, cy+z, cx+dx+2, cy+z+1, c);
            }
        }
    }
    private void storage(GuiGraphics g, int x, int y) {
        g.fill(x+17, y+38, x+94, y+179, INK);
        g.fill(x+102, y+38, x+295, y+179, INK);
        g.drawCenteredString(font, v.cells() == 0 ? "ЗАКРЫТО" : "СЕЙФ", x+55, y+46, accent);
        block(g,v.summary(),x+109,y+40,163,19,PAPER,false);
        if (v.cells() != 0) {
            int occupied = (int)v.lines().stream().limit(v.cells()).filter(l -> !l.icon().isEmpty()).count();
            boolean appraisal=v.pack()>v.cells()+1;
            g.drawCenteredString(font, occupied + " / " + v.cells(), x+55, y+(appraisal?140:145), PAPER);
            if(!appraisal)brass.bar(g,x+22,y+160,68,10,occupied,v.cells(),accent);
        } else {
            brass.wheel(g,x+55,y+94);
            for(int q:new int[]{74,106}){
                g.fill(x+19,y+q,x+24,y+q+10,brass.edge);
                g.fill(x+20,y+q+1,x+21,y+q+9,0xff756754);
            }
            icon(g, LOCK, x+49, y+126, accent);
        }
        if (v.pack() < 0) {
            for (int i=0; i<36; i++) {
                int k = (i+9)%36;
                int xx = x+109 + i%9*20, yy = y+61 + i/9*20 + (i>=27 ? 6 : 0);
                slot(g, xx, yy, 19, 19, false, false);
                var stack = inventory.getItem(k);
                if (!stack.isEmpty()) {
                    g.renderItem(stack, xx+2, yy+2);
                    g.renderItemDecorations(font, stack, xx+2, yy+2);
                }
            }
            icon(g, LOCK, x+112, y+158, accent);
            g.drawString(font, "Вклад закрыт", x+132, y+160, MUTED, false);
        } else {
            icon(g, ADD, x+274, y+44, GREEN);
        }
    }
    private void timer(GuiGraphics g, int x, int y) {
        int seconds = (ticks+19)/20;
        icon(g, TIME, x+145, y+44, HOT);
        g.drawString(font, "До закрытия", x+163, y+46, PAPER, false);
        String timer = String.format(Locale.ROOT, "%02d:%02d", seconds/60, seconds%60);
        brass.counter(g,font,timer,x+232,y+42,54,true);
        brass.bar(g,x+144,y+59,143,9,ticks,v.ticks(),HOT);
        block(g,v.summary(),x+145,y+68,141,21,PAPER,true);
    }
    private static void icon(GuiGraphics g, Panel.Mark mark, int x, int y, int color) {
        g.setColor((color>>16 & 255)/255f, (color>>8 & 255)/255f, (color & 255)/255f, 1);
        g.blit(ICONS, x, y, mark.ordinal()*12f, 0f, 12, 12, 192, 12);
        g.setColor(1,1,1,1);
    }
    private void slot(GuiGraphics g, int x, int y, int w, int h, boolean focus, boolean chosen) {
        brass.slot(g,x,y,w,h,focus?2:chosen?1:0);
    }
    private void choose(int i, boolean one) {
        if (i < 0) { onClose(); return; }
        if (sent || minecraft.gameMode == null) return;
        if (!(one ? v.lines().get(i).single() : v.lines().get(i).enabled())) return;
        sent = true;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.code(i, one));
    }
    private final class Key extends Button {
        private final Panel.Line line;
        private final boolean cell, close, pack, shortcut;
        private final int index;
        private boolean clipped;
        Key(int i, int x, int y, int width, int height) {
            super(leftPos+x, topPos+y, width, height,
                Component.literal(i < 0 ? "Закрыть" : v.lines().get(i).text()), b -> choose(i, false), DEFAULT_NARRATION);
            index = i; close = i < 0;
            line = close ? null : v.lines().get(i);
            pack = !close && v.pack() >= 0 && i >= v.pack();
            cell = !close && (i < v.cells() || pack);
            shortcut = !close && v.style() == GRID && v.pack() >= 0 && i == v.cells();
            active = close || line.enabled() || line.single();
        }
        private int inventorySlot() { return (index - v.pack() + 9) % 36; }
        private ItemStack item() {
            return pack ? inventory.getItem(inventorySlot()) : shortcut ? inventory.getSelected() :
                close ? ItemStack.EMPTY : line.icon();
        }
        @Override public boolean mouseClicked(double x, double y, int button) {
            if (button == 1 && isMouseOver(x,y) && !close && line.single()) {
                playDownSound(minecraft.getSoundManager());
                choose(index, true);
                return true;
            }
            return super.mouseClicked(x,y,button);
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float t) {
            boolean focus = isHoveredOrFocused();
            int x = getX(), y = getY(), mid = y + height/2;
            if (isHovered()) hover = this;
            if (cell) {
                boolean selected = pack && inventorySlot() == inventory.selected;
                slot(g, x, y, width, height, active && focus, selected);
                var stack = item();
                if (!stack.isEmpty()) {
                    int xx=x+(width-16+1)/2, yy=y+(height-16+1)/2;
                    g.renderItem(stack, xx, yy);
                    g.renderItemDecorations(font, stack, xx, yy);
                    if (pack && !active) {
                        g.fill(x+1, y+1, x+4, y+3, HOT);
                    }
                } else if (!pack) {
                    g.fill(x+width/2-2, mid, x+width/2+2, mid+1, 0xff555955);
                }
                return;
            }
            boolean danger = close || line.mark() == REVOKE;
            boolean checked = !close && !active && line.mark()==CHECK;
            int travel=brass.key(g,x,y,width,height,active,focus,checked,danger);
            if (close) { icon(g, REVOKE, x+3, y+2+travel, PAPER); return; }
            int color = (active || line.mark() == CHECK) ? PAPER : MUTED;
            if (shortcut && !item().isEmpty()) {
                g.renderItem(item(), x+6, mid-8);
                g.renderItemDecorations(font, item(), x+6, mid-8);
            } else icon(g, line.mark(), x+7, mid-7+travel, active ? danger ? HOT : accent :
                line.mark() == CHECK ? GREEN : MUTED);
            int offset=shortcut?29:23;
            String label=v.style()==FAULT && line.mark()==REPAIR?"Починить · "+line.text():line.text();
            clipped=font.width(label)>width-offset-6;
            Dials.rows(g,font,label,x+offset,y+travel,width-offset-6,height-2,color,false);
        }
    }
}
