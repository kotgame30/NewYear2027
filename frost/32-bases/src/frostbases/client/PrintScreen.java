package frostbases.client;

import frostbases.PrintMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** One loose contact print. The loupe can only crop the 64x36 image that
 * came with this sheet. No world reference, packet or camera control. */
final class PrintScreen extends AbstractContainerScreen<PrintMenu> {
    private static final int INK=0xff363738, GREEN=0xff1a514d, RUST=0xff9a3626;
    private static final ResourceLocation PAPER=Dials.graphic("contact");
    private ResourceLocation picture;
    private int age;
    private boolean magnify;

    PrintScreen(PrintMenu m,Inventory inv,Component c){
        super(m,inv,c);imageWidth=278;imageHeight=199;
    }
    @Override protected void init(){
        super.init();
        if(picture==null && menu.image.length==64*36*2){
            var surface=new DynamicTexture(64,36,false);
            StationScreen.upload(surface,menu.image,64,36);
            picture=minecraft.getTextureManager().register("frostbases_contact_print",surface);
        }
    }
    @Override public void removed(){
        if(picture!=null)minecraft.getTextureManager().release(picture);
        picture=null;
        super.removed();
    }
    @Override protected void containerTick(){super.containerTick();age++;}
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){}
    private boolean inside(double x,double y){
        return x>=leftPos+11 && x<leftPos+267 && y>=topPos+11 && y<topPos+155;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0 && inside(x,y)){magnify=!magnify;return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==32){magnify=!magnify;return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override protected void renderBg(GuiGraphics g,float delta,int mouseX,int mouseY){
        g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
        Dials.back(g,PAPER,0,0,imageWidth,imageHeight);
        int remain=Math.max(0,menu.seconds-age/20);
        boolean zoom=magnify && remain>0;
        if(picture!=null && remain>0){
            int x=inside(mouseX,mouseY)?Mth.clamp((mouseX-leftPos-11)/4-16,0,32):16;
            int y=inside(mouseX,mouseY)?Mth.clamp((mouseY-topPos-11)/4-9,0,18):9;
            g.blit(picture,11,11,256,144,zoom?x:0f,zoom?y:0f,zoom?32:64,zoom?18:36,64,36);
            if(zoom){
                // Small contact strip locates the crop inside the original frame.
                g.fill(224,126,262,151,0xce192524);
                g.fill(227,129,259,147,0xff526860);
                g.renderOutline(227+x/2,129+y/2,16,9,0xffffd590);
            }
        }
        g.drawString(font,"ПОЛЕВОЙ ОТПЕЧАТОК",21,168,GREEN,false);
        Dials.line(g,font,remain<=0?"Снимок утрачен":zoom?"Щелчок · весь кадр":"Щелчок · лупа",21,182,131,INK,false);
        String time=remain/60+":"+(remain%60<10?"0":"")+remain%60;
        String label=remain>0?"Выцветет через":"Выцвел";
        g.drawString(font,label,212-font.width(label)/2,170,RUST,false);
        if(remain>0)g.drawString(font,time,212-font.width(time)/2,181,RUST,false);
        g.pose().popPose();
    }
}
