package groundwork;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Shared drawing language for the survey sheet, floor plan and transfer proof. */
final class AtlasSurface {
    static final int NIGHT=0xff121e26, EDGE=0xff29404a, MARK=0xff81a1a1;
    static final int WHITE=0xfff0eee3, MUTED=0xffa4b9b9, GOLD=0xffedc381;
    private static final String[] TOOLS={
        "    X    /   X X   /  X   X  / X     X /X   X   X/ X     X /  X   X  /   X X   /    X    ",
        " XXX     /X   X    /X   X    /X   X    / XXX     /    X    /     X   /      X  /       X ",
        "    X    /   XXX   /  XXXXX  / X  X  X /X   X   X/    X    / XX X XX /  XXXXX  /    X    ",
        "  XXXXXXX/  X     X/XXX     X/X X     X/X X     X/X X     X/X XXXXXXX/X     X  /XXXXXXX  ",
        "        X/      XXX/     XXXX/    XX X /   XX X  /  XX X   / XX X    /XX X     /XXX      ",
        " XXX XXX /X   X   X/X   X   X/X   X   X/X   X   X/X   X   X/X   X   X/ XXX XXX /    X    "
    };
    private static final ResourceLocation FONT=ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_labels");
    private AtlasSurface(){}

    static Component label(String value){
        return Component.literal(value).withStyle(style->style.withFont(FONT));
    }

    static void compass(GuiGraphics g,Font f,int u,int v) {
        for(int i=0;i<32;i++){
            double a=Math.PI*i/16;
            int x=u+(int)Math.round(12*Math.cos(a)),y=v+(int)Math.round(12*Math.sin(a));
            g.fill(x,y,x+1,y+1,0xff607970);
        }
        for(int d=-11;d<=10;d++){
            int arm=(11-Math.abs(d))/4;
            int shade=d<0?0xff994a35:0xff38666a;
            g.fill(u-arm,v+d,u,v+d+1,shade);
            g.fill(u,v+d,u+arm+1,v+d+1,d<0?0xffe6a970:0xff8ba49b);
            if(Math.abs(d)<9)g.fill(u+d,v,u+d+1,v+1,0xff4b615c);
        }
        g.fill(u-1,v-1,u+2,v+2,0xfff8de9c);
        g.drawString(f,"С",u-f.width("С")/2,v-22,0xff623e30,false);
    }

    static void scale(GuiGraphics g,Font f,int right,int baseline,double pixelsPerBlock,int blocks) {
        int length=Math.max(2,(int)Math.round(blocks*pixelsPerBlock));
        String value=blocks+" бл.";
        int u=right-Math.max(length,f.width(value));
        g.drawString(f,value,right-f.width(value),baseline-11,0xff405455,false);
        for(int i=0;i<4;i++){
            int a=u+i*length/4,b=u+(i+1)*length/4;
            g.fill(a,baseline,b,baseline+2,i%2==0?0xff344749:0xffb49e77);
        }
        g.fill(u,baseline-1,u+1,baseline+3,0xff344749);
        g.fill(u+length-1,baseline-1,u+length,baseline+3,0xff344749);
    }

    static void tool(GuiGraphics g,Font font,int x,int y,int w,int h,int index,String name,boolean active,boolean focus) {
        if(focus && active){
            g.fill(x,y+1,x+w,y+h-1,0xff344e57);
            g.fill(x+3,y+h-2,x+w-3,y+h-1,GOLD);
        }
        int ink=active?WHITE:0xff728a90;
        String[] rows=TOOLS[index].split("/");
        int left=x+(w-9)/2,top=y+3;
        for(int row=0;row<rows.length;row++)for(int col=0;col<rows[row].length();col++)
            if(rows[row].charAt(col)=='X')g.fill(left+col,top+row,left+col+1,top+row+1,focus?GOLD:ink);
        var title=label(name);
        g.drawString(font,title,x+(w-font.width(title))/2,y+h-11,ink,false);
    }

    static void corners(GuiGraphics g,int left,int top,int width,int height,int colour) {
        for(int side=0;side<2;side++)for(int edge=0;edge<2;edge++){
            int x=left+side*(width-1),y=top+edge*(height-1);
            g.fill(side==0?x:x-10,y,side==0?x+11:x+1,y+1,colour);
            g.fill(x,edge==0?y:y-10,x+1,edge==0?y+11:y+1,colour);
        }
    }

    private static final int[] FLOOR_INK={0,0xffb8c6b6,0xff385352,0xff78918a,0xff7c9e8d,0xffccd3ba};
    static int floorPixel(int tone,int u,int v) {
        if(tone>=FLOOR_INK.length)tone=1;
        int rgb=FLOOR_INK[tone];
        if(tone==1 || tone>=3){
            int joint=Math.floorMod(u+(v/9%2)*5,10);
            if(v%9==0 || joint==0)rgb=(rgb&0xfefefe)>>>1 | 0x182028;
            else if(v%9==1)rgb|=0x141410;
        }
        return rgb;
    }
}
