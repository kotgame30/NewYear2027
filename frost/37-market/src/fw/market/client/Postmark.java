package fw.market.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The postmark on the road, in the billfold, and in JEI refers to the same desk. */
final class Postmark {
    private static final ResourceLocation SIGNS=MarketScreen.art("supply_slips");
    private Postmark(){}
    static void desk(GuiGraphics g,String id,int x,int y,int size){
        int stamp=switch(id){
            case "crow"->0;case "beaver"->1;case "walrus"->2;case "yeti"->3;
            case "sable"->4;case "grinch"->5;default->6;
        };
        g.blit(SIGNS,x,y,size,size,13f,144f*stamp+3,39,39,308,1008);
    }
    static void letter(GuiGraphics g,int x,int y,boolean hot){
        int color=hot?0xffffebbd:0xffe6bb82;
        g.fill(x,y+1,x+15,y+12,0xff381d21);
        g.fill(x,y,x+15,y+11,0xff994426);
        g.fill(x+1,y+1,x+14,y+10,color);
        for(int i=1;i<=6;i++){
            int t=y+1+i*2/3;
            g.fill(x+i,t,x+i+1,t+1,0xff8a5633);g.fill(x+14-i,t,x+15-i,t+1,0xff8a5633);
        }
        g.fill(x+6,y+4,x+9,y+8,0xff9a2229);g.fill(x+5,y+5,x+10,y+7,0xffcf432c);
        g.fill(x+6,y+5,x+8,y+6,0xffffa66d);
    }
}
