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
    private final int accent,shell;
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
    }
    @Override protected void init(){
        super.init();
        contact=addRenderableWidget(Button.builder(Component.literal("Замкнуть контакт"),b->push())
            .bounds(leftPos+57,topPos+150,166,26).build());
    }
    private void push(){
        if(menu.waitTicks()==0 && minecraft.gameMode!=null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,menu.key());
    }
    @Override protected void containerTick(){
        super.containerTick();if(contact!=null)contact.active=menu.waitTicks()==0;
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int x=leftPos,y=topPos;
        g.blit(panel,x,y,0f,0f,280,218,280,218);
        g.fill(x+17,y+15,x+263,y+201,shell);
        g.fill(x+24,y+22,x+256,y+194,INK);
        g.drawCenteredString(font,"ОБХОД КОНТУРА",x+140,y+31,accent);
        g.drawString(font,"Импульсы",x+32,y+50,PAPER,false);
        for(int i=0;i<3;i++){
            int px=x+94+i*16;g.fill(px,y+48,px+12,y+59,i<menu.stage()?GREEN:0xff405057);
            g.fill(px+2,y+50,px+10,y+57,i<menu.stage()?0xff719f72:0xff26343b);
        }
        g.drawString(font,"Ошибки "+menu.errors()+"/2",x+155,y+50,menu.errors()>0?RED:PAPER,false);
        g.drawString(font,menu.seconds()+" с",x+221,y+50,PAPER,false);
        g.fill(x+32,y+72,x+248,y+128,0xff293a3e);
        for(int i=0;i<=10;i++)g.fill(x+40+i*20,y+79,x+41+i*20,y+119,0xff405354);
        int a=x+40+2*Math.max(0,menu.target()-menu.width()),b=x+40+2*Math.min(100,menu.target()+menu.width());
        g.fill(a,y+84,b,y+116,0xff42744d);g.fill(a,y+84,b,y+86,GREEN);g.fill(a,y+114,b,y+116,GREEN);
        int needle=x+40+2*menu.cursor();
        g.fill(needle-1,y+78,needle+2,y+122,menu.waitTicks()>0?0xff87979b:PAPER);
        g.drawCenteredString(font,menu.waitTicks()>0?"Синхронизация…":"Нажми, когда игла войдёт в зелёную зону",x+140,y+136,PAPER);
        g.drawCenteredString(font,"Три контакта · две ошибки сорвут обход",x+140,y+182,accent);
    }
}
