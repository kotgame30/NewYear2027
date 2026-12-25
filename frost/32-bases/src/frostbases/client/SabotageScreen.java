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
    private final int accent,shell,bezel,trace;
    private final ResourceLocation panel;
    private Button contact;
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){
        e.register(FrostBases.SABOTAGE.get(),SabotageScreen::new);
    }
    private SabotageScreen(SabotageMenu menu,Inventory inv,Component title){
        super(menu,inv,title);imageWidth=280;imageHeight=218;
        panel=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"textures/gui/access/"+menu.series.getSerializedName()+".png");
        accent=switch(menu.series){case STANDARD->0xffe6bb77;case DESPICABLE->0xffffd347;case PHINEAS->0xffd5a5ed;};
        shell=switch(menu.series){case STANDARD->0xff394a55;case DESPICABLE->0xff40556f;case PHINEAS->0xff483958;};
        bezel=switch(menu.series){case STANDARD->0xff8fabae;case DESPICABLE->0xffe6c45f;case PHINEAS->0xffc7b5d3;};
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
    /** A shallow beveled plate, pixel aligned for the smallest GUI scales. */
    private static void plate(GuiGraphics g,int x,int y,int w,int h,int rim,int face) {
        g.fill(x+1,y,x+w-1,y+h,INK);g.fill(x,y+1,x+w,y+h-1,INK);
        g.fill(x+1,y+1,x+w-1,y+h-1,rim);
        g.fill(x+2,y+2,x+w-2,y+h-2,face);
        g.fill(x+2,y+2,x+w-2,y+3,0x33ffffff);
        g.fill(x+2,y+h-4,x+w-2,y+h-2,0x55000000);
    }
    private void label(GuiGraphics g,String s,int x,int y,int w,int color){
        float scale=Math.min(1,(float)w/Math.max(1,font.width(s)));
        g.pose().pushPose();g.pose().translate(x+(w-font.width(s)*scale)/2,y+(1-scale)*4,0);
        g.pose().scale(scale,scale,1);g.drawString(font,s,0,0,color,false);g.pose().popPose();
    }
    private void frame(GuiGraphics g,int x,int y){
        // Same readable instrument in all three series, with mechanically
        // different bezel hardware, not just a changed colour.
        g.fill(x+17,y+15,x+263,y+201,shell);
        g.fill(x+24,y+22,x+256,y+194,INK);
        switch(menu.series){
            case STANDARD -> {
                for(int q:new int[]{21,251})for(int r:new int[]{20,192}){
                    g.fill(x+q-2,y+r-2,x+q+3,y+r+3,INK);
                    g.fill(x+q-1,y+r-1,x+q+2,y+r+2,bezel);
                    g.fill(x+q,y+r-1,x+q+1,y+r+2,shell);
                }
                g.fill(x+28,y+25,x+252,y+26,bezel);
            }
            case DESPICABLE -> {
                for(int q:new int[]{19,254})for(int r=42;r<188;r+=7){
                    g.fill(x+q,y+r,x+q+5,y+r+4,INK);
                    g.fill(x+q,y+r,x+q+4,y+r+1,bezel);
                }
                g.fill(x+21,y+18,x+36,y+22,bezel);
                g.fill(x+244,y+18,x+259,y+22,bezel);
            }
            case PHINEAS -> {
                for(int r=30;r<194;r+=12){
                    g.fill(x+20,y+r,x+23,y+r+5,0xffcb8759);
                    g.fill(x+257,y+r,x+260,y+r+5,0xffcb8759);
                }
                g.fill(x+19,y+26,x+24,y+192,trace);
                g.fill(x+256,y+26,x+261,y+192,trace);
                for(int q:new int[]{25,248})g.fill(x+q,y+20,x+q+7,y+24,bezel);
            }
        }
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int x=leftPos,y=topPos;
        g.blit(panel,x,y,0f,0f,280,218,280,218);
        frame(g,x,y);
        label(g,"ОБХОД КОНТУРА",x+30,y+31,220,accent);
        // Individual status lamps show completed contacts. The numeral also
        // conveys progress without colour perception.
        label(g,"Успех "+menu.stage()+"/3",x+31,y+47,67,PAPER);
        for(int i=0;i<3;i++){
            int px=x+102+i*14;
            plate(g,px,y+45,12,12,bezel,i<menu.stage()?0xff37704c:0xff293a3e);
            if(i<menu.stage()){
                g.fill(px+3,y+50,px+5,y+53,GREEN);
                g.fill(px+5,y+52,px+7,y+54,GREEN);
                g.fill(px+7,y+48,px+9,y+52,GREEN);
            }
        }
        g.drawString(font,"Ошибки "+menu.errors()+"/2",x+155,y+47,menu.errors()>0?RED:PAPER,false);
        label(g,menu.seconds()+" с",x+222,y+47,26,menu.seconds()<=5?RED:PAPER);
        g.fill(x+32,y+61,x+248,y+64,0xff33454b);
        g.fill(x+32,y+61,x+32+216*Math.min(18,Math.max(0,menu.seconds()))/18,y+64,menu.seconds()<=5?RED:accent);
        // Recessed gauge, scale and markers. Read only server-synchronised
        // values; no animation or prediction of the timing challenge.
        plate(g,x+30,y+70,220,59,bezel,0xff142b30);
        g.fill(x+34,y+75,x+246,y+125,0xff1a3638);
        for(int j=81;j<=117;j+=9)g.fill(x+40,y+j,x+241,y+j+1,0xff265052);
        for(int i=0;i<=10;i++){
            int px=x+40+i*20;
            g.fill(px,y+78,px+1,y+124,i%5==0?trace:0xff36595a);
            if(i%5==0)g.fill(px-1,y+78,px+2,y+83,trace);
        }
        int a=x+40+2*Math.max(0,menu.target()-menu.width()),b=x+40+2*Math.min(100,menu.target()+menu.width());
        g.fill(a,y+83,b,y+116,0xff315f3d);
        g.fill(a,y+83,b,y+85,GREEN);g.fill(a,y+114,b,y+116,GREEN);
        g.fill(a,y+83,a+1,y+116,GREEN);g.fill(b-1,y+83,b,y+116,GREEN);
        for(int q=a+4;q<b-2;q+=5)g.fill(q,y+88,q+1,y+111,0xff44744a);
        int needle=x+40+2*menu.cursor();
        int needleColor=menu.waitTicks()>0?0xff87979b:PAPER;
        g.fill(needle-1,y+76,needle+2,y+123,needleColor);
        g.fill(needle-3,y+76,needle+4,y+79,needleColor);
        g.fill(needle-3,y+121,needle+4,y+124,needleColor);
        label(g,menu.waitTicks()>0?"Синхронизация…":"Замкни контакт, когда игла в зоне",x+28,y+136,224,PAPER);
        label(g,"Три импульса · две ошибки сорвут обход",x+28,y+182,224,accent);
    }
    private final class ProbeKey extends Button {
        ProbeKey(){super(leftPos+57,topPos+150,166,26,Component.literal("Замкнуть контакт"),b->push(),DEFAULT_NARRATION);}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hot=active && isHoveredOrFocused();
            int edge=active?(hot?PAPER:accent):0xff596666;
            plate(g,x,y,w,h,edge,active?(hot?shell:0xff283a44):0xff253034);
            // Brass contact tabs have a visibly disabled state, not just text.
            for(int q:new int[]{x+8,x+w-14}){
                g.fill(q,y+7,q+6,y+h-7,INK);
                g.fill(q+1,y+8,q+5,y+h-8,active?accent:0xff596666);
            }
            label(g,active?"Замкнуть контакт":"Синхронизация…",x+20,y+9,w-40,active?PAPER:0xff9aa3a3);
        }
    }
}
