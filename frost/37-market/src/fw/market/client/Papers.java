package fw.market.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import fw.market.client.MarketScreen.Part;

/** Desktop illustrations for the public notice board, signature sheet and one-to-one barter. */
final class Papers {
    private static final ResourceLocation WALL=MarketScreen.art("yard_board"),
        MATS=MarketScreen.art("barter_mats"),SLIP=MarketScreen.art("way_contract");
    private static final int CREAM=0xfffff1cf,TAN=0xffffdf93,SAGE=0xffafe7cf,INK=0xff402420;
    private final Font font=Minecraft.getInstance().font;
    final boolean board,exchange;
    final String title,subtitle;
    String hover="";
    Papers(String type,String title,String subtitle){
        board=type.equals("pinboard");exchange=type.equals("barter_mats");
        this.title=title;this.subtitle=subtitle;
    }
    private void rect(GuiGraphics g,int x,int y,int w,int h,int color){
        g.fill(x+1,y,x+w-1,y+h,color);
        g.fill(x,y+1,x+w,y+h-1,color);
    }
    private void centre(GuiGraphics g,String t,int x,int y,int w,int h,int ink){
        int l=Math.max(1,font.width(t));float k=Math.min(1,w/(float)l);
        var pose=g.pose();pose.pushPose();
        pose.translate(x+Math.round((w-k*l)*.5),y+Math.round((h-k*8)*.5),0);
        pose.scale(k,k,1);g.drawString(font,t,0,0,ink,false);
        pose.popPose();
    }
    private void fit(GuiGraphics g,String text,int x,int y,int w,int h,int ink,int mx,int my){
        String visible=font.width(text)>w*1.12f?font.plainSubstrByWidth(text,w-6)+"…":text;
        centre(g,visible,x,y,w,h,ink);
        if(mx>=x&&mx<x+w&&my>=y&&my<y+h&&!visible.equals(text))hover=text;
    }
    void render(GuiGraphics g,int mx,int my,String line,boolean close,boolean changed){
        hover="";
        g.blit(board?WALL:exchange?MATS:SLIP,0,0,400,246,0f,0f,400,246,400,246);
        if(exchange){
            fit(g,title,44,13,166,19,TAN,mx,my);
            fit(g,subtitle,212,13,150,19,CREAM,mx,my);
        }else if(!board){
            fit(g,title,21,14,140,17,CREAM,mx,my);
            fit(g,subtitle,213,14,126,17,INK,mx,my);
        }
        rect(g,369,14,18,18,close?0xff963521:0xff482222);
        centre(g,"×",369,14,18,18,CREAM);
        if(close)hover="Закрыть · Esc";
        if(!line.isBlank()){
            int w=board?320:364;
            if(changed)rect(g,197-w/2,220,w+6,17,0xff703025);
            fit(g,line,200-w/2,220,w,17,changed?CREAM:board?TAN:CREAM,mx,my);
        }
    }
    boolean hit(Part p,int mx,int my){
        return board&&p.button()&&p.w()==70&&p.h()==19&&mx>=p.x()-103&&mx<p.x()+78&&my>=p.y()-42&&my<p.y()+27;
    }
    void note(GuiGraphics g,Part p){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        if(p.key().equals("delta")){
            g.fill(x,y,x+w,y+h,0xffffce77);
            g.fill(x,y,x+2,y+h,0xff983b24);
            return;
        }
        int edge=switch(p.key()){
            case "order" -> 0xffa03629;
            case "personal" -> 0xff2e6d72;
            case "supply" -> 0xffb87524;
            default -> 0xff826449;
        };
        int ink=p.key().equals("personal")?0xffdce7d4:p.key().equals("supply")?0xffffebbd:0xfff0d8ad;
        rect(g,x+3,y+3,w,h,0x97241313);
        g.fill(x,y+1,x+w,y+h,0xffb37b49);g.fill(x+1,y+2,x+w,y+h-1,ink);
        g.fill(x+2,y+2,x+w,y+3,0xffffefcb);g.fill(x+2,y+3,x+4,y+h-2,edge);
        g.fill(x+4,y+h-2,x+w,y+h-1,0xffd5a375);
        if(!p.key().equals("plain")){
            for(int i=10;i<w-9;i+=5)g.fill(x+i,y+35,x+i+2,y+36,0xffc7a375);
        }
        for(int i=0;i<7;i++)g.fill(x+w-7+i,y+i+2,x+w,y+i+3,0xffcf9a62);
        int a=x+w/2;
        rect(g,a-5,y+1,11,8,0xff73443a);rect(g,a-5,y-2,10,9,0xff47211e);
        rect(g,a-4,y-2,8,8,edge);
        g.fill(a-3,y-1,a-1,y+1,0xffffe2a2);
    }
    void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        boolean ink=p.kind().equals("primary")||p.kind().equals("seal");
        boolean nav=board&&y==14;
        int rim=disabled?0xff997454:ink?0xff143c36:0xff77442d;
        int face=disabled?0xffceb289:ink?hot?0xff207465:0xff16574c:hot?0xffffdd9d:0xffeabd7a;
        int glint=ink?0xff79b99d:0xffffebc1;
        if(nav&&!ink&&!hot){
            centre(g,p.text(),x+1,y,w-2,h,CREAM);
            return;
        }
        if(hot)rect(g,x-1,y-1,w+2,h+2,0xffffd66b);
        rect(g,x,y,w,h,rim);g.fill(x+1,y+1,x+w-1,y+h-2,face);
        if(!disabled){
            g.fill(x+2,y+1,x+w-2,y+2,glint);
            if(nav&&ink)g.fill(x+2,y+h-2,x+w-2,y+h-1,TAN);
        }
        centre(g,p.text(),x+2,y,w-4,h,disabled?0xff694e37:ink?CREAM:INK);
    }
}
