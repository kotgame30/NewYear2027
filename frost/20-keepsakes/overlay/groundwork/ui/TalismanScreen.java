package groundwork.ui;

import groundwork.TalismanMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;

/** Private view of the server menu. Item previews are never draggable inventory slots. */
@EventBusSubscriber(modid="luckygroundwork",value=Dist.CLIENT)
public final class TalismanScreen extends AbstractContainerScreen<TalismanMenu> {
    private static final KeyMapping OPEN=new KeyMapping("key.luckygroundwork.talisman",InputConstants.KEY_K,"key.categories.inventory");

    @SubscribeEvent public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }

    @SubscribeEvent public static void keyTick(ClientTickEvent.Post event) {
        var client=Minecraft.getInstance();
        while(OPEN.consumeClick()) {
            if(client.screen!=null || client.player==null || !client.player.isAlive())continue;
            var connection=client.player.connection;
            if(connection.getCommands().getRoot().getChild("talisman")!=null)connection.sendCommand("talisman");
        }
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(OPEN.matches(key,scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }
    private static final int GOLD=0xffffd990, BRASS=0xffac7f47, JADE=0xff74efda;
    private static final int SNOW=0xffecf6f7, MUTED=0xffa4bfca, ERROR=0xffffac91, INK=0xff07131e;
    private static final int MID=152, CARD=136;
    private final SealButton[] buttons=new SealButton[2];
    private long nextClick;

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(TalismanMenu.TYPE.get(),TalismanScreen::new);
    }

    public TalismanScreen(TalismanMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);
        imageWidth=304;
        imageHeight=214;
    }

    private static int column(int i) { return 12+144*i; }

    @Override protected void init() {
        super.init();
        for(int i=0;i<2;i++) buttons[i]=addRenderableWidget(new SealButton(i));
        addRenderableWidget(new Button(leftPos+274,topPos+9,18,18,Component.literal("Закрыть"),
                b->onClose(),message->message.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
                boolean hot=isHoveredOrFocused();
                int x=getX(),y=getY();
                g.fill(x,y,x+18,y+18,hot?GOLD:0xff476372);
                g.fill(x+1,y+1,x+17,y+17,hot?0xff773f35:0xff132835);
                for(int d=0;d<8;d++) {
                    g.fill(x+4+d,y+4+d,x+6+d,y+6+d,SNOW);
                    g.fill(x+11-d,y+4+d,x+13-d,y+6+d,SNOW);
                }
            }
        });
        refresh();
    }

    private void refresh() {
        for(int i=0;i<2;i++) {
            boolean filled=!menu.saved(i).isEmpty();
            boolean disabled=i>=menu.capacity() && !filled;
            boolean unreadable=menu.unreadable(i);
            String label=unreadable?"Нет доступа":disabled?"Отключено":filled?"Забрать":"Запечатать 1 шт.";
            SealButton button=buttons[i];
            if(!label.equals(button.getMessage().getString())) button.setMessage(Component.literal(label));
            button.withdraw=filled;
            button.active=!unreadable && !disabled && (filled || menu.acceptsHand())
                && menu.waitTicks()==0 && Util.getMillis()>=nextClick;
        }
    }

    private void act(int i) {
        SealButton button=buttons[i];
        boolean withdraw=button.withdraw;
        refresh();
        // A state update between drawing and clicking must not reverse the requested action.
        if(!button.active || withdraw!=button.withdraw || minecraft.gameMode==null) return;
        nextClick=Util.getMillis()+300;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,withdraw?i+2:i);
        refresh();
    }

    private final class SealButton extends Button {
        private boolean withdraw;
        SealButton(int i) {
            super(leftPos+column(i)+7,topPos+145,CARD-14,20,Component.empty(),
                b->TalismanScreen.this.act(i),DEFAULT_NARRATION);
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
            int x=getX(),y=getY(),w=getWidth();
            boolean hot=active && isHoveredOrFocused();
            int edge=withdraw?GOLD:JADE;
            int top=withdraw?0xff865427:0xff17625e;
            int bottom=withdraw?0xff58381e:0xff103f44;
            g.fill(x+1,y+2,x+w-1,y+21,INK);
            g.fill(x,y,x+w,y+20,active?edge:0xff41505d);
            g.fillGradient(x+1,y+1,x+w-1,y+19,hot?edge:active?top:0xff26343f,
                hot?(withdraw?0xffe6aa51:0xff48c8bc):active?bottom:0xff192732);
            g.drawString(font,getMessage(),x+(w-font.width(getMessage()))/2,y+6,
                hot?INK:active?SNOW:MUTED,false);
        }
    }

    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        refresh();
        super.render(g,mx,my,dt);
        int x=mx-leftPos,y=my-topPos;
        if(x>=12 && x<292 && y>=48 && y<80 && !menu.hand().isEmpty())
            g.renderTooltip(font,menu.hand(),mx,my);
        for(int i=0;i<2;i++) {
            if(x<column(i) || x>=column(i)+CARD || y<85 || y>=143) continue;
            if(!menu.unreadable(i) && !menu.saved(i).isEmpty())
                g.renderTooltip(font,menu.saved(i),mx,my);
        }
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {}

    @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my) {
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        g.fill(-2,2,imageWidth+2,imageHeight+4,0x8003090e);
        g.fill(0,0,imageWidth,imageHeight,INK);
        g.fillGradient(1,1,303,213,GOLD,BRASS);
        g.fillGradient(3,3,301,211,0xff183846,0xff091724);
        for(int x:new int[]{7,297}) for(int y:new int[]{7,207}) gem(g,x,y,BRASS,GOLD);
        for(int sign:new int[]{-1,1}) {
            int a=MID+sign*64,b=MID+sign*106;
            g.fill(Math.min(a,b),17,Math.max(a,b),18,BRASS);
            gem(g,a,17,BRASS,JADE);
            gem(g,b,17,BRASS,GOLD);
        }
        g.pose().pushPose();
        g.pose().translate(MID,11,0);
        g.pose().scale(1.5f,1.5f,1f);
        g.drawCenteredString(font,"ТАЛИСМАН",0,0,GOLD);
        g.pose().popPose();
        centred(g,"При смерти защищены только вещи под печатью.",MID,32,280,SNOW);
        drawHand(g);
        for(int i=0;i<2;i++) drawSeal(g,i);
        drawStatus(g);
        g.pose().popPose();
    }

    private void drawHand(GuiGraphics g) {
        var hand=menu.hand();
        g.fill(12,48,292,80,0xff426070);
        g.fill(13,49,291,79,0xff102432);
        g.fill(16,52,40,76,INK);
        if(!hand.isEmpty()) g.renderItem(hand,20,56);
        else gem(g,28,64,0xff365462,MUTED);
        g.drawString(font,"В руке · без защиты",47,53,MUTED,false);
        String label=hand.isEmpty()?"Пусто":hand.getHoverName().getString();
        g.drawString(font,fit(label,196),47,66,SNOW,false);
        if(!hand.isEmpty()) {
            String count="×"+hand.getCount();
            g.drawString(font,count,282-font.width(count),60,GOLD,false);
        }
    }

    private void drawSeal(GuiGraphics g,int i) {
        int x=column(i),c=x+CARD/2;
        var stack=menu.saved(i);
        boolean broken=menu.unreadable(i);
        boolean filled=!stack.isEmpty() && !broken;
        boolean sealedOff=i>=menu.capacity() && !filled;
        int accent=broken?ERROR:filled?GOLD:sealedOff?MUTED:JADE;
        g.fill(x,85,x+CARD,172,filled?BRASS:0xff406776);
        g.fillGradient(x+1,86,x+CARD-1,171,filled?0xff42342b:0xff173949,0xff10202c);
        g.drawString(font,i==0?"I":"II",x+8,91,accent,false);
        String state=broken?"Ошибка":filled?"Под печатью":sealedOff?"Закрыто":"Свободно";
        centred(g,state,c,91,100,accent);
        g.fill(c-32,114,c+33,115,filled?BRASS:0xff365462);
        gem(g,c-33,114,0xff365462,accent);
        gem(g,c+33,114,0xff365462,accent);
        g.fill(c-13,102,c+13,127,filled?GOLD:0xff487081);
        g.fill(c-12,103,c+12,126,INK);
        if(filled) g.renderItem(stack,c-8,106);
        else if(broken || sealedOff) centred(g,broken?"!":"–",c,110,16,accent);
        else {
            for(int d=-5;d<=5;d++) {
                int w=5-Math.abs(d);
                g.fill(c-w,114+d,c+w+1,115+d,0xff276160);
            }
            gem(g,c,114,0xff4caba9,JADE);
        }
        String item=broken?"Запись недоступна":filled?stack.getHoverName().getString():
            sealedOff?"Ячейка отключена":"Один предмет";
        centred(g,item,c,132,CARD-12,filled?SNOW:MUTED);
    }

    private void drawStatus(GuiGraphics g) {
        int ticks=menu.waitTicks();
        if(ticks>0) {
            g.fill(12,179,292,184,INK);
            g.fill(13,180,13+278*(100-Math.min(ticks,100))/100,183,JADE);
            for(int i=1;i<5;i++) g.fill(12+56*i,179,13+56*i,184,INK);
            centred(g,"Стойте на месте ещё "+((ticks+19)/20)+" с",MID,192,280,JADE);
            return;
        }
        g.fill(66,181,238,182,0xff426070);
        gem(g,MID,181,BRASS,GOLD);
        String error=switch(menu.reason()) {
            case 1 -> "Эту вещь нельзя запечатать.";
            case 2 -> "Освободите место в инвентаре.";
            case 3 -> "Не удалось получить доступ к записи.";
            default -> "";
        };
        boolean free=false;
        for(int i=0;i<menu.capacity();i++) free|=menu.saved(i).isEmpty() && !menu.unreadable(i);
        String help=!free?"При извлечении защита вещи снимается.":
            menu.hand().isEmpty()?"Возьмите вещь в основную руку.":
            !menu.acceptsHand()?"Эту вещь нельзя запечатать.":"Из стопки под печать уйдёт один предмет.";
        centred(g,error.isEmpty()?help:error,MID,192,280,error.isEmpty()?MUTED:ERROR);
    }

    private void centred(GuiGraphics g,String value,int x,int y,int width,int colour) {
        String text=fit(value,width);
        g.drawString(font,text,x-font.width(text)/2,y,colour,false);
    }

    private String fit(String value,int width) {
        return font.width(value)<=width?value:font.plainSubstrByWidth(value,width-font.width("…"))+"…";
    }

    private static void gem(GuiGraphics g,int x,int y,int edge,int light) {
        g.fill(x-3,y,x+4,y+1,edge);
        g.fill(x,y-3,x+1,y+4,edge);
        g.fill(x-1,y-1,x+2,y+2,edge);
        g.fill(x,y-1,x+1,y+1,light);
    }
}
