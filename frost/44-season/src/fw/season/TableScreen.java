package fw.season;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The same sheet survives all clock updates. Card, minutes and controls have disjoint clips. */
final class TableScreen extends Screen {
    private static final int PAPER=0xfff1e6cb, PINE=0xff13363a, TEAL=0xff2e625e, DARK=0xff152e32,
        INK=0xff2b3532, GOLD=0xffefb354, DIM=0xffb5ccbd, RUST=0xffa43e2c;
    private static final int ROW=24;
    // A transfer can close the hall and display the terrain-loading screen after the
    // initial packet. The next normal clock sync may open the sheet in that case.
    // Esc or the close button, by contrast, must keep it closed until a forced update.
    private static UUID dismissed;
    private TableWire.Hand hand;
    private long clock,clicked;
    private int x,y,w,h,body,top,tab,focus=-1,page,cols,rows,split;
    private boolean wide, unread;
    private final Panel brief=new Panel(), card=new Panel(), minutes=new Panel();
    private TableScreen(TableWire.Hand initial){
        super(Component.literal("Игровой стол"));
        hand=initial;
        clock=System.nanoTime();
    }
    static void accept(TableWire.Hand next){
        var client=Minecraft.getInstance();
        if(next.phase()==TableWire.CLOSE){
            if(next.token().equals(dismissed))dismissed=null;
            if(client.screen instanceof TableScreen s && s.hand.token().equals(next.token()))client.setScreen(null);
            return;
        }
        if(next.force())dismissed=null;
        if(client.player==null || !client.player.isAlive())return;
        if(client.screen instanceof TableScreen s){
            if(!next.force()&&!next.token().equals(s.hand.token()))return;
            boolean restart=(!next.hall()&&!s.hand.token().equals(next.token())) || s.hand.phase()!=next.phase();
            if(!next.log().isBlank()&&!s.hand.log().equals(next.log())&&(s.tab!=2||s.minutes.offset>0||restart))s.unread=true;
            if(!next.options().equals(s.hand.options())){s.focus=-1;s.page=0;}
            s.hand=next;
            s.clock=System.nanoTime();
            if(restart){
                s.tab=s.page=0;s.focus=-1;
                s.brief.offset=s.card.offset=s.minutes.offset=0;
            }
            s.layout();
        }else if((next.force() || !next.hall() && !next.token().equals(dismissed)) &&
            (client.screen==null || client.screen instanceof FolioScreen))
            client.setScreen(new TableScreen(next));
    }
    @Override public void onClose(){
        dismissed=hand.token();
        super.onClose();
    }
    private final class Panel {
        int left,right,offset,visible;
        String old="";
        int wrap;
        final List<FormattedCharSequence> lines=new ArrayList<>();
        void prepare(String content,int a,int b){
            left=a;right=b;
            int width=b-a-22;
            visible=Math.max(1,(top-body-13)/11);
            if(width!=wrap || !content.equals(old)){
                // Keep the passage under the reader's eyes if the notebook is updated above it.
                boolean keep=this==minutes && width==wrap && offset>0 && !old.isEmpty() && content.endsWith("\n"+old);
                int before=lines.size();
                lines.clear();
                wrap=width;old=content;
                for(String part:content.split("\n",-1)){
                    if(part.isEmpty())lines.add(FormattedCharSequence.EMPTY);
                    else lines.addAll(font.split(Component.literal(part),Math.max(30,width)));
                }
                if(keep)offset+=lines.size()-before;
            }
            scroll(0);
        }
        void scroll(int n){offset=Math.clamp(offset+n,0,Math.max(0,lines.size()-visible));}
        void draw(GuiGraphics g,boolean personal){
            g.fill(left,body,right,top-2,personal?0xffead5b0:PAPER);
            g.fill(left,body,left+2,top-2,personal?RUST:TEAL);
            g.enableScissor(left+3,body,right-6,top-2);
            for(int i=0;i<visible && offset+i<lines.size();i++)
                g.drawString(font,lines.get(i+offset),left+8,body+6+i*11,INK,false);
            g.disableScissor();
            if(lines.size()>visible){
                int bar=top-body-12;
                int thumb=Math.max(7,bar*visible/lines.size());
                int at=body+4+(bar-thumb)*offset/(lines.size()-visible);
                g.fill(right-5,body+4,right-3,body+4+bar,0xffd0c096);
                g.fill(right-6,at,right-2,at+thumb,personal?RUST:TEAL);
            }
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){layout();}
    private int count(){return hand.options().size();}
    private int size(){return cols*rows;}
    private int pages(){return Math.max(1,(count()+size()-1)/size());}
    private int tabs(){return hand.log().isBlank()?2:3;}
    private void layout(){
        w=Math.min(592,width-14);
        h=Math.min(362,height-12);
        x=(width-w)/2;
        y=(height-h)/2;
        wide=w>=444;
        cols=count()<2?1:2;
        // A shared prefix plus a long name can wrap past the second line. In that case
        // use the entire row, so two names cannot collapse to the same visible prefix.
        if(cols==2)for(var candidate:hand.options()){
            if(font.split(Component.literal(candidate.label()),Math.max(30,span()-12)).size()>2){
                cols=1;
                break;
            }
        }
        rows=Math.max(1,Math.min(h>=278?4:3,(count()+cols-1)/cols));
        page=Math.clamp(page,0,pages()-1);
        tab=Math.min(tab,tabs()-1);
        if(focus>=count())focus=-1;
        if(focus>=0)page=focus/size();
        body=y+50;
        top=y+h-22-(count()==0?0:rows*ROW)-3;
        split=x+(w*54)/100;
        brief.prepare(hand.publicText(),x+9,wide?split-1:x+w-9);
        card.prepare(hand.privateText().isBlank()?"Личных действий сейчас нет.":hand.privateText(),wide?split+2:x+9,x+w-9);
        minutes.prepare(hand.log(),x+9,x+w-9);
    }
    private int cellX(int i){return x+9+(w-16)/cols*(i%cols);}
    private int cellY(int i){return top+2+i/cols*ROW;}
    private int span(){return (w-16)/cols-2;}
    private boolean within(double a,double b,int x,int y,int dx,int dy){
        return a>=x && b>=y && a<x+dx && b<y+dy;
    }
    private void text(GuiGraphics g,String value,int a,int b,int cap,int color){
        if(font.width(value)>cap)value=font.plainSubstrByWidth(value,Math.max(12,cap-8))+"…";
        g.drawString(font,value,a,b,color,false);
    }
    private void wrapped(GuiGraphics g,String value,int a,int b,int cap,int color){
        if(font.width(value)<=cap){g.drawString(font,value,a,b+7,color,false);return;}
        var lines=font.split(Component.literal(value),cap);
        for(int i=0;i<Math.min(2,lines.size());i++)g.drawString(font,lines.get(i),a,b+2+10*i,color,false);
    }
    private void changePage(int n){page=Math.floorMod(page+n,pages());focus=-1;}
    private int tabLeft(int n){
        if(!wide)return x+9+(w-18)*n/tabs();
        return switch(n){case 0->x+9;case 1->split+2;case 2->x+w-108;default->x+w-9;};
    }
    private int atTab(double a,double b){
        for(int i=0;i<tabs();i++)if(within(a,b,tabLeft(i),y+31,tabLeft(i+1)-tabLeft(i)-2,18))return i;
        return -1;
    }
    private int hit(double a,double b){
        for(int i=0;i<size()&&page*size()+i<count();i++)
            if(within(a,b,cellX(i),cellY(i),span(),ROW-2))return page*size()+i;
        return -1;
    }
    private String time(){
        long remaining=Math.max(0,(hand.waitSeconds()>0?hand.waitSeconds():hand.seconds())-
            (System.nanoTime()-clock)/1_000_000_000L);
        if(hand.hall() && hand.seconds()==0)return "6 мест";
        return (hand.waitSeconds()>0?"Пауза  ":"")+remaining/60+":"+(remaining%60<10?"0":"")+remaining%60;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        super.render(g,mx,my,delta);
        int right=x+w,end=y+h;
        g.fill(x+3,y+4,right+5,end+5,0x6a081519);
        g.fill(x-1,y-1,right+1,end+1,0xff90734f);
        g.fill(x,y,right,end,PINE);
        g.fill(x+5,y+4,right-5,y+27,DARK);
        for(int i=0;i<3;i++)g.fill(x+10+3*i,y+18-i*3,x+12+3*i,y+21,GOLD);
        text(g,hand.heading(),x+25,y+11,w-150,PAPER);
        String time=time();
        g.drawString(font,time,right-36-font.width(time),y+11,GOLD,false);
        g.drawString(font,"×",right-20,y+11,within(mx,my,right-28,y+3,23,23)?GOLD:PAPER,false);
        for(int i=0;i<tabs();i++){
            int left=tabLeft(i);
            boolean on=i==tab;
            if(tab==2&&minutes.offset==0)unread=false;
            String name=switch(i){case 0->"Повестка";case 1->hand.hall()?"Согласие":"Моя карточка";default->unread?"Протокол +":"Протокол";};
            g.fill(left,y+31,tabLeft(i+1)-2,y+49,on?TEAL:DARK);
            g.fill(left,y+47,tabLeft(i+1)-2,y+49,on||i==2&&unread?GOLD:TEAL);
            text(g,name,left+6,y+36,tabLeft(i+1)-left-10,on||atTab(mx,my)==i?PAPER:DIM);
        }
        if(tab==2)minutes.draw(g,false);
        else {
            if(wide||tab==0)brief.draw(g,false);
            if(wide||tab==1)card.draw(g,true);
        }
        int hover=hit(mx,my);
        for(int i=0;i<size() && page*size()+i<count();i++){
            int n=page*size()+i;
            boolean on=hover==n || focus==n;
            String label=hand.options().get(n).label();
            int a=cellX(i),b=cellY(i);
            g.fill(a,b,a+span(),b+ROW-2,on?GOLD:label.startsWith("✓")?0xffe6ce93:0xffd7e4ca);
            g.fill(a,b,a+3,b+ROW-2,on?RUST:TEAL);
            wrapped(g,label,a+8,b,span()-12,INK);
        }
        String foot=hand.waitSeconds()>0?"Ждём возвращения игрока":hand.physical()?"Esc  к постам   •   ПКМ  проверка":
            "Esc  в зал     /frost table  к столу";
        if(hand.hall())foot="Esc  закрыть    •    /frost table";
        text(g,foot,x+10,end-14,w-(pages()>1?117:24),DIM);
        if(pages()>1)g.drawString(font,"◀    "+(page+1)+" / "+pages()+"    ▶",right-91,end-14,GOLD,false);
    }
    private void choose(int n){
        if(n<0||n>=count()||hand.waitSeconds()>0)return;
        long now=System.nanoTime();
        if(clicked!=0&&now-clicked<160_000_000L)return;
        clicked=now;
        PacketDistributor.sendToServer(new TableWire.Move(hand.token(),hand.phase(),hand.revision(),hand.options().get(n).key()));
    }
    @Override public boolean mouseClicked(double a,double b,int button){
        if(button!=0)return false;
        if(within(a,b,x+w-28,y+3,23,23)){onClose();return true;}
        int section=atTab(a,b);
        if(section>=0){tab=section;return true;}
        if(pages()>1&&within(a,b,x+w-103,y+h-22,97,22)){changePage(a<x+w-55?-1:1);return true;}
        int n=hit(a,b);
        if(n>=0){focus=n;choose(n);return true;}
        return false;
    }
    private Panel panel(int section){return section==2?minutes:section==1?card:brief;}
    @Override public boolean mouseScrolled(double a,double b,double across,double up){
        if(pages()>1&&b>=top)changePage(up>0?-1:1);
        else {
            if(wide&&tab!=2)tab=a>=split?1:0;
            panel(tab).scroll(up>0?-2:2);
        }
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT){tab=Math.floorMod(tab+(key==GLFW.GLFW_KEY_LEFT?-1:1),tabs());return true;}
        if(key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN){panel(tab).scroll(key==GLFW.GLFW_KEY_UP?-2:2);return true;}
        if(key==GLFW.GLFW_KEY_PAGE_UP||key==GLFW.GLFW_KEY_PAGE_DOWN){changePage(key==GLFW.GLFW_KEY_PAGE_UP?-1:1);return true;}
        if(key==GLFW.GLFW_KEY_TAB&&count()>0){
            if(focus<0)focus=hasShiftDown()?Math.min(count(),(page+1)*size())-1:page*size();
            else focus=Math.floorMod(focus+(hasShiftDown()?-1:1),count());
            page=focus/size();return true;
        }
        if((key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER)&&focus>=0){choose(focus);return true;}
        return super.keyPressed(key,scan,mods);
    }
}
