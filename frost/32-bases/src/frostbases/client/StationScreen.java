package frostbases.client;

import frostbases.*;
import static frostbases.StationMenu.*;
import static frostbases.PowerType.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Stamped metal plate, paper service ticket and latching keys.  Fits the 320x240 GUI. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class StationScreen extends AbstractContainerScreen<StationMenu> {
    static final int PAPER=0xffffedc4, BLACK=0xff13191e, BRASS=0xffcd9254, GOOD=0xffb3efb1, HAZARD=0xffff915e;
    private final int shell,edge;
    private boolean built;
    private int age;
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){
        e.register(FrostBases.STATION.get(),StationScreen::new);
    }
    StationScreen(StationMenu m,Inventory inv,Component c) {
        super(m,inv,c);imageWidth=282;imageHeight=206;
        shell=switch(m.series){case STANDARD->0xff394a55;case DESPICABLE->0xff40556f;case PHINEAS->0xff483958;};
        edge=switch(m.series){case STANDARD->0xff8a9e9f;case DESPICABLE->0xffffc945;case PHINEAS->0xffd0b694;};
    }
    @Override public void init() {
        super.init();build();
    }
    void build(){
        clearWidgets();
        built=menu.panel.getBoolean("owner");
        if(!built)return;
        key(SWITCH,13,141,72);key(MODE,86,141,109);key(CHANNEL,196,141,73);
        if(menu.type.detector() || menu.type==PATROL)key(TEST,13,165,73);
        if(menu.type==PATROL)key(RESET,87,165,76);
        key(PERMIT,menu.type==PATROL?164:87,165,menu.type==PATROL?105:182);
    }
    void key(int id,int x,int y,int width){addRenderableWidget(new Lever(id,x,y,width));}
    @Override protected void containerTick(){
        super.containerTick();age++;
        if(built!=menu.panel.getBoolean("owner"))build();
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){}
    private String caption(int id) {
        var t=menu.panel;
        return switch(id){
            case SWITCH -> t.getBoolean("on")?"Выключить":"Включить";
            case CHANNEL -> "Линия  ›";
            case MODE -> t.getString("mode")+" ›";
            case RESET -> "Принять";
            case TEST -> menu.type==PATROL?"Учения":"Зона";
            case PERMIT -> t.getInt("guest")>0?"Отозвать · "+t.getInt("guest")+"с":t.getString("near").isBlank()?"Нет гостя":"Допуск · "+t.getString("near");
            default -> "";
        };
    }
    private void push(int action){
        if(minecraft!=null && minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
    }
    private String tip(){
        return Component.translatable("power.frostbases.use."+menu.type.id()).getString();
    }
    private void ink(GuiGraphics g,String text,int x,int y,int width,int color){
        String s=font.width(text)<=width?text:font.plainSubstrByWidth(text,Math.max(1,width-7))+"…";
        g.drawString(font,s,x,y,color,false);
    }
    @Override protected void renderBg(GuiGraphics g,float delta,int mx,int my){
        g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
        g.fill(2,2,imageWidth+3,imageHeight+4,0x77000000);
        g.fill(2,0,imageWidth-2,imageHeight,BLACK);g.fill(0,2,imageWidth,imageHeight-2,BLACK);
        g.fill(2,2,imageWidth-2,imageHeight-2,edge);g.fill(4,4,imageWidth-4,imageHeight-4,shell);
        g.fill(9,8,imageWidth-9,28,BLACK);g.fill(11,10,imageWidth-11,26,0xff29353a);
        for(int x:new int[]{7,imageWidth-11})for(int y:new int[]{7,imageHeight-11}){
            g.fill(x,y,x+4,y+4,BLACK);g.fill(x,y,x+3,y+3,0xffc7b9a2);g.fill(x,y+1,x+3,y+2,0xff6a6862);
        }
        var t=menu.panel;
        ink(g,title.getString(),17,14,192,PAPER);
        ink(g,t.getInt("cost")+" FE/т",222,14,48,BRASS);
        g.fill(13,33,269,64,BLACK);
        ink(g,t.getString("zone"),21,38,119,PAPER);
        ink(g,t.getString("status"),146,38,118,t.getBoolean("warn")?HAZARD:GOOD);
        int amount=t.getInt("nodes"),total=t.getInt("total");
        for(int i=0;i<8;i++)g.fill(21+i*10,52,29+i*10,58,i<amount?GOOD:i<total?HAZARD:0xff485050);
        ink(g,amount+" / "+total+"  датчиков на линии",111,51,149,0xffb0c6be);
        g.fill(16,71,271,137,0x77000000);g.fill(14,69,267,135,0xffdac7a1);
        for(int y=81;y<133;y+=12)g.fill(16,y,266,y+1,0xffc4b393);
        if(menu.type==PATROL){
            for(int i=0;i<5;i++){
                var text=t.getString("row"+i);
                if(i==0 && text.isEmpty())text="Журнал пуст. Проверьте датчик.";
                ink(g,text,23,72+i*12,232,BLACK);
            }
        } else {
            int y=75;
            for(var part:font.split(Component.literal(tip()),230)){
                g.drawString(font,part,23,y,BLACK,false);y+=12;
                if(y>102)break;
            }
            ink(g,"Редстоун · смена линии",23,111,230,0xff5d3b2b);
            ink(g,"Бирка с именем · название зоны",23,123,230,0xff5d3b2b);
        }
        if(!built)ink(g,"Гостевой доступ  /  только показания",20,151,240,PAPER);
        ink(g,built?"Ближний гость · только этот прибор":"Настройки у установщика",17,191,248,0xffced7cf);
        g.pose().popPose();
    }
    private final class Lever extends Button {
        final int id;
        Lever(int action,int x,int y,int w){
            super(leftPos+x,topPos+y,w,21,Component.literal(caption(action)),b->push(action),DEFAULT_NARRATION);
            id=action;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY(),w=getWidth();
            active=id!=PERMIT || !menu.panel.getString("near").isBlank() || menu.panel.getInt("guest")>0;
            boolean hot=active && isHoveredOrFocused();
            int col=hot?PAPER:active?edge:0xff626566;
            g.fill(x,y,x+w,y+21,BLACK);g.fill(x+1,y+1,x+w-1,y+18,col);
            g.fill(x+2,y+2,x+w-2,y+17,hot?0xff795033:0xff2b353a);
            g.fill(x+3,y+18,x+w-3,y+20,0xff544436);
            String s=caption(id);
            if(!getMessage().getString().equals(s))setMessage(Component.literal(s));
            ink(g,s,x+Math.max(4,(w-font.width(s))/2),y+6,w-8,active?PAPER:0xff839295);
        }
    }
}
