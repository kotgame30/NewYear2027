package frostbases.client;

import frostbases.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** A separate oscilloscope-style timing challenge, not the door's relay grid. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class SabotageScreen extends AbstractContainerScreen<SabotageMenu> {
    private static final int INK=0xff121b20,PAPER=0xffffedc4,GREEN=0xffb3efb1,RED=0xffff915e;
    private final Dials brass;
    private final int accent,trace;
    private final ResourceLocation panel;
    private Button contact;
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){
        e.register(FrostBases.SABOTAGE.get(),SabotageScreen::new);
    }
    private SabotageScreen(SabotageMenu menu,Inventory inv,Component title){
        super(menu,inv,title);imageWidth=280;imageHeight=218;
        brass=Dials.of(menu.series);
        panel=brass.art("probe");
        accent=brass.highlight;
        trace=switch(menu.series){case STANDARD->0xff83cbbf;case DESPICABLE->0xffb3d4fa;case PHINEAS->0xffd0a6ef;};
    }
    @Override protected void init(){
        super.init();
        contact=addRenderableWidget(new ProbeKey());
    }
    private void push(){
        if(menu.waitTicks()==0 && minecraft.gameMode!=null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,menu.key());
    }
    @Override protected void containerTick(){
        super.containerTick();if(contact!=null)contact.active=menu.waitTicks()==0;
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    private void label(GuiGraphics g,String s,int x,int y,int w,int color){
        Dials.line(g,font,s,x,y,w,color,true);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int x=leftPos,y=topPos;
        Dials.back(g,panel,x,y,imageWidth,imageHeight);
        label(g,"ОБХОД КОНТУРА",x+56,y+29,168,accent);
        label(g,"Контакт "+menu.stage()+"/3",x+29,y+47,65,PAPER);
        for(int i=0;i<3;i++)brass.bulb(g,x+100+13*i,y+50,i<menu.stage()?Dials.GREEN:Dials.OFF);
        label(g,"Ошибки "+menu.errors()+"/2",x+138,y+47,60,menu.errors()>0?RED:PAPER);
        brass.counter(g,font,Integer.toString(menu.seconds()),x+205,y+43,29,menu.seconds()<=5);
        label(g,"с",x+234,y+47,10,PAPER);
        // Both limits and the moving contact use only the last server reading.
        int a=x+40+2*Math.max(0,menu.target()-menu.width()), b=x+40+2*Math.min(100,menu.target()+menu.width());
        int needle=x+40+2*menu.cursor();
        boolean wait=menu.waitTicks()>0;
        g.fill(a,y+81,b+1,y+119,0x8544854e);
        for(int q=a+4;q<b-2;q+=5)g.fill(q,y+87,q+1,y+112,0x9945834e);
        for(int q:new int[]{a,b}){
            g.fill(q,y+81,q+1,y+119,GREEN);
            int k=q==a?0:4;
            g.fill(q-k,y+81,q-k+5,y+84,GREEN);
            g.fill(q-k,y+116,q-k+5,y+119,GREEN);
        }
        int ink=wait?0xff94a6aa:trace;
        g.fill(x+40,y+99,needle,y+100,ink);
        g.fill(needle-3,y+76,needle+4,y+124,wait?0x20454c4f:0x28ffffdc);
        g.fill(needle-1,y+76,needle+2,y+124,wait?ink:0xfffff8c7);
        for(int i=0;i<4;i++){
            g.fill(needle-4+i,y+76+i,needle+5-i,y+77+i,ink);
            g.fill(needle-4+i,y+123-i,needle+5-i,y+124-i,ink);
        }
        label(g,wait?"Дождись хода иглы":"Нажми, пока игла между метками",x+28,y+136,224,PAPER);
        label(g,menu.errors()>0?"Ещё одна ошибка сорвёт обход":"Замкни три контакта за отведённое время",x+28,y+182,224,menu.errors()>0?RED:accent);
    }
    private final class ProbeKey extends Button {
        ProbeKey(){super(leftPos+57,topPos+150,166,26,Component.literal("Замкнуть контакт"),b->push(),DEFAULT_NARRATION);}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hot=active && isHoveredOrFocused();
            y+=brass.key(g,x,y,w,h,active,hot,false,false);
            for(int q:new int[]{x+8,x+w-14}){
                g.fill(q,y+7,q+6,y+h-7,INK);
                g.fill(q+1,y+8,q+5,y+h-8,active?accent:0xff596666);
                g.fill(q+1,y+8,q+2,y+h-8,0x6fffffff);
            }
            label(g,active?"Замкнуть контакт":"Контакт разомкнут",x+20,y+8,w-40,active?PAPER:0xffaebabc);
        }
    }
}
