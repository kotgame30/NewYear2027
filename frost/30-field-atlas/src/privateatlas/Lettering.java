package privateatlas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static privateatlas.Stationery.*;

/** The same marks on the same paper in every chapter. The screen owns layout and input. */
final class Lettering {
    static int chapter(FolioScreen ui){
        return switch(ui.pane){
            case JOURNAL,GROUP,PIN,WRITE -> 2;
            case PLAN,PLANS,NOTE -> 1;
            case ROUTES,ROUTE,PATH,COURSE,STAMP -> 3;
            case COPIES,CUT,HIDE,OBSERVATIONS,DEST,REVIEW,PROOF -> 4;
            case ERASE,BURN -> 4;
            default -> ui.below?1:0;
        };
    }
    static int ink(FolioScreen ui){return BookArt.DYE[chapter(ui)];}

    static boolean control(FolioScreen ui,String id,String name,int symbol,int x,int y,int w,int h,int style,boolean enabled){
        var g=ui.g;var f=Minecraft.getInstance().font;
        boolean hot=enabled&&ui.over(x,y,w,h);
        int middle=x+w/2,baseline=y+(h-8)/2;
        int accent=ink(ui),ink=enabled?INK:0xff7c7058,symbolColor=enabled?accent:ink;
        boolean book=id.equals("book"),close=id.equals("exit");
        if(name.isEmpty()&&symbol>=0){
            if(id.startsWith("kind")){
                int col=TYPES[symbol];
                if(style==1||hot){
                    circle(g,middle,baseline+4,8,style==1?0xff795331:0xffcfb176);
                    circle(g,middle,baseline+4,7,style==1?col:0xfff9e9c2);
                    if(style==1)col=WHITE;
                }else g.fill(middle-4,baseline+11,middle+4,baseline+12,0x64000000|(col&0xffffff));
                icon(g,symbol,middle-4,baseline,col);
                return true;
            }
            if(id.equals("back")){
                if(hot)circle(g,middle,baseline+4,7,0xffdaba84);
                icon(g,symbol,middle-4,baseline,accent);return true;
            }
            int kind=!enabled?6:close?4:style!=0?2:0;
            BookArt.stud(g,middle,baseline+4,kind+(hot?1:0));
            icon(g,symbol,middle-4,baseline,!enabled?0xff79684e:close||style!=0?WHITE:0xff452e1e);
            return true;
        }
        boolean secondary=ui.inPanel&&style==0;
        boolean strong=enabled&&style!=0&&!book;
        boolean tag=book||(!strong&&!ui.inPanel);
        int pad=book?18:secondary?7:5;
        int extent=w-pad-(symbol>=0?13:0);
        String label=fit(f,name,extent);
        if(symbol>=0&&!label.equals(name)&&f.width(name)<=w-pad){symbol=-1;label=name;}
        int total=f.width(label)+(symbol>=0?13:0);
        int start=middle-total/2;
        if(tag){
            BookArt.ticket(g,x,y,w,h,hot,book&&w>54);
            ink=enabled?0xff472917:0xff77674d;
            symbolColor=enabled?RED:ink;
        }else if(strong){
            BookArt.ribbon(g,style==2?5:chapter(ui),x,y,w,h,hot,total);
            ink=WHITE;symbolColor=0xffffd68c;
        }else if(secondary){
            if(hot)cut(g,x,y+1,w,h-2,0x98e7c68c);
            if(symbol>=0&&symbol<=5)symbolColor=TYPES[symbol];
            if(id.equals("delete")||id.equals("burn"))ink=symbolColor=RED;
            if(w==ui.inner){
                start=x+3;
                if(enabled&&x+w-start-total>=10){
                    int a=x+w-5,b=y+h/2;
                    for(int i=0;i<4;i++)g.fill(a-i,b-i,a+1-i,b+1-i,hot?accent:RULE);
                    for(int i=1;i<4;i++)g.fill(a-i,b+i,a+1-i,b+1+i,hot?accent:RULE);
                }
            }else{
                g.fill(x+3,y+h-2,x+w-3,y+h-1,hot?accent:RULE);
            }
        }else{
            g.fill(x+2,y+h-2,x+w-2,y+h-1,RULE);
        }
        if(symbol>=0)icon(g,symbol,start,baseline,symbolColor);
        text(g,f,label,start+(symbol>=0?13:0),baseline,ink);
        return label.equals(name);
    }

    static void slip(FolioScreen ui,String title,int sym){
        var g=ui.g;var f=Minecraft.getInstance().font;
        int a=ui.px,b=ui.top,w=ui.pw-3,h=ui.body;
        // A separate leaf with a buff edge, a sewn seam and an enamel heading.
        for(int i=1;i<=5;i++)g.fill(a-i,b+1,a-i+1,b+h,((6-i)*16<<24)|0x361a0e);
        paper(g,a,b,w,h,false);
        g.fill(a,b,a+1,b+h,0xff87613b);
        g.fill(a+1,b,a+3,b+h,0xffffedc4);
        g.fill(a+4,b,a+5,b+h,0x50996b39);
        int accent=ink(ui);
        for(int i=7;i<h-8;i+=24){
            g.fill(a+1,b+i,a+4,b+i+1,0xff805338);
            g.fill(a+1,b+i+1,a+4,b+i+2,0xffffe8b3);
        }
        int ty=ui.py;
        int mid=a+15;
        g.fill(mid-7,b,mid+8,ty+13,accent);
        for(int i=0;i<=7;i++){
            int y=ty+13+Math.abs(i)/2;
            g.fill(mid-i,ty+12,mid+1-i,y+1,accent);
            g.fill(mid+i,ty+12,mid+1+i,y+1,accent);
        }
        g.fill(mid-6,ty,mid+7,ty+1,GOLD);
        icon(g,sym,mid-4,ty+4,WHITE);
        text(g,f,fit(f,title,ui.pw-55),a+27,ty+5,accent);
        int start=a+9,end=a+w-7;
        g.fill(start,ty+19,end,ty+20,0xffb7a078);
        g.fill(start,ty+20,end,ty+21,0x70fff9d6);
        for(int i=0;i<3;i++)g.fill(start+i*2,ty+18,start+i*2+1,ty+20,accent);
    }
    static void end(FolioScreen ui,int limit){
        if(ui.maxScroll!=0)return;
        int h=Math.min(ui.inner,198)*56/198;
        if(limit-ui.iy>=h+12)BookArt.engraving(ui.g,chapter(ui),ui.left(),limit-5,ui.inner);
    }
    private Lettering(){}
}
