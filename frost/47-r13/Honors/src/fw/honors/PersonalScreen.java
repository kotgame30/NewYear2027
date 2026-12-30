package fw.honors;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static fw.honors.MedalArt.*;

/** Stand-alone edition of the same leaf for worlds without the north campaign. */
public final class PersonalScreen extends Screen {
    private static final int NAVY=0xff19233B,GOLD=0xffF8CC7A,BRONZE=0xff8D623D;
    private final MedalBook page=new MedalBook();
    private int x,y,w,h;
    public PersonalScreen(){super(Component.literal("Атлас Северных земель · Достижения"));}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        w=Math.min(440,width-20);h=Math.min(306,height-15);
        x=(width-w)/2;y=(height-h)/2;
    }
    private boolean closeAt(double mx,double my){return mx>=x+w-24&&mx<x+w-4&&my>=y+3&&my<y+20;}
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        super.render(g,mx,my,dt);
        g.fill(0,0,width,height,0x530C1020);
        g.fill(x+2,y+4,x+w+2,y+h+4,0x660D101B);
        frame(g,x,y,w,h,NAVY,0xff3D3541,0xff15172A);
        frame(g,x+4,y+20,w-8,h-24,0xffF2DCB0,0xffD1A672,BRONZE);
        for(int i=0;i<2;i++)for(int j=0;j<2;j++){
            int left=i==0?x:x+w-1,top=j==0?y:y+h-1,dx=1-2*i,dy=1-2*j;
            g.fill(left,top,left+dx*13,top+dy*3,BRONZE);
            g.fill(left,top,left+dx*3,top+dy*13,BRONZE);
            g.fill(left+dx,top+dy,left+dx*12,top+dy*2,GOLD);
            g.fill(left+dx,top+dy,left+dx*2,top+dy*12,GOLD);
        }
        g.fill(x+10,y+11,x+23,y+12,GOLD);
        g.fill(x+16,y+5,x+17,y+18,GOLD);
        diamond(g,x+16,y+11,4,GOLD);diamond(g,x+16,y+11,2,0xff287277);
        String label="Атлас Северных земель";
        g.drawString(font,label,x+29,y+7,0xffFFEDCB,true);
        String tab="Достижения";
        int tw=font.width(tab)+22;
        g.fill(x+w-tw-26,y+3,x+w-26,y+19,0xff204F5C);
        g.fill(x+w-tw-26,y+18,x+w-26,y+19,GOLD);
        g.drawString(font,tab,x+w-tw-15,y+7,GOLD,true);
        g.drawCenteredString(font,"×",x+w-15,y+7,closeAt(mx,my)?0xffffffff:GOLD);
        page.render(g,font,x+14,y+31,w-28,h-42,mx,my);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0&&closeAt(mx,my)){onClose();return true;}
        return page.click(mx,my,button)||super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        return page.scroll(mx,my,dy)||super.mouseScrolled(mx,my,dx,dy);
    }
    @Override public boolean keyPressed(int key,int scancode,int modifiers){
        if(page.key(key))return true;
        if(minecraft.options.keyInventory.matches(key,scancode)){onClose();return true;}
        return super.keyPressed(key,scancode,modifiers);
    }
}
