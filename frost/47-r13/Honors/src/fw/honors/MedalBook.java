package fw.honors;

import fw.honors.Honors.Snapshot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import static fw.honors.MedalArt.*;
import static fw.honors.ClientSigns.*;

public final class MedalBook {
    private static final int PAPER=0xFFF2DFB6, EDGE=0xFFBD945F, INK=0xFF422F26, SEPIA=0xFF725134,
        DARK=0xFF18283F, BRASS=0xFFD4A45E, GOLD=0xFFFFD682, SNOW=0xFFFFF3D0, TEAL=0xFF156859,
        PETROL=0xFF204D57, MINT=0xFF92DED0, OXIDE=0xFF833C3B;
    private static final String[] PAGES={"Личные","Походы","Белый лес"};
    private static final String[] MODES={"Все","В работе","Получены"};
    private static final ResourceLocation[] STAMPS={
        iconId("minecraft:compass"),iconId("minecraft:snowball"),iconId("minecraft:iron_sword"),
        iconId("another_furniture:spruce_chair"),iconId("create:cogwheel"),iconId("minecraft:iron_pickaxe")};
    private static ResourceLocation iconId(String name){return ResourceLocation.parse(name);}
    private static final String[] BRIEF={
        "Открой атлас","Метки на карте","Встреть всех НПС","Пройди 5 км","На лодке 1 км",
        "Градусник на панели","Меховой комплект","Мех вместе с бронёй","Минута в метели","Найди крышу в бурю",
        "Победи 25 монстров","Блокируй 50 урона","Стрела с 25 м","10 побед с TaCZ","Победи при 2 сердцах",
        "3 предмета мебели","Собери кухню","4 разных блюда","Поймай 10 рыб","Приручи животное",
        "Водяное колесо","Спрессуй лист","Получи латунь","Паровой двигатель","Собери поезд",
        "32 железные руды","4 инструмента","5 алмазных руд","Зачаруй 3 вещи","Свари зелье"
    };
    private final MedalArt art=new MedalArt();
    private final List<Goal> visible=new ArrayList<>(5);
    private int group,mode;
    private boolean ranks;
    private Goal detail;
    private int x,y,w,h,side,hero,nav,rx,rw,rows,foot,head,filter;
    private int mx,my,focused=-1;
    private boolean keys;
    private int lastX=-1,lastY=-1;

    private static int split(int x,int w,int index){return x+30+(w-42)*index/3;}
    public static int headerAt(int x,int y,int w,double mx,double my){
        if(my<y+3||my>=y+19)return -1;
        for(int i=0;i<3;i++)if(mx>=split(x,w,i)&&mx<split(x,w,i+1))return i;
        return -1;
    }
    public static void header(GuiGraphics g,Font f,int x,int y,int w,int selected,int mx,int my) {
        int hover=headerAt(x,y,w,mx,my);
        g.fill(x+30,y+3,x+w-12,y+19,0xff1D253C);
        for(int i=0;i<3;i++){
            int left=split(x,w,i),right=split(x,w,i+1);
            boolean on=i==selected;
            g.fill(left+1,y+3,right-1,y+19,on?0xff204F5C:hover==i?0xff625242:0xff453628);
            if(on)g.fill(left+1,y+18,right-1,y+19,GOLD);
            g.drawCenteredString(f,PAGES[i],(left+right)/2,y+7,on?GOLD:hover==i?SNOW:0xffDED2BE);
        }
    }

    private static boolean inside(double mx,double my,int x,int y,int w,int h){
        return mx>=x&&my>=y&&mx<x+w&&my<y+h;
    }
    private boolean over(int x,int y,int w,int h){return inside(mx,my,x,y,w,h);}
    private static void text(GuiGraphics g,Font f,String label,int x,int y,int width,int color,boolean center){
        if(width<2)return;
        int len=f.width(label);
        float scale=Math.min(1f,(float)width/Math.max(1,len));
        if(scale<.78f) {
            scale=.78f;
            label=f.plainSubstrByWidth(label,Math.max(1,(int)(width/scale)-f.width("…")))+"…";
        }
        int dx=center?Math.max(0,(width-(int)(f.width(label)*scale))/2):0;
        if(scale==1) g.drawString(f,label,x+dx,y,color,false);
        else{
            g.pose().pushPose();g.pose().translate(x+dx,y+1,0);g.pose().scale(scale,scale,1);
            g.drawString(f,label,0,0,color,false);g.pose().popPose();
        }
    }
    private static void right(GuiGraphics g,Font f,String text,int right,int y,int color){
        g.drawString(f,text,right-f.width(text),y,color,false);
    }
    private static void iconAt(GuiGraphics g,ResourceLocation id,int cx,int cy,int size){
        var stack=icon(id);
        if(size==16){g.renderItem(stack,cx-8,cy-8);return;}
        g.pose().pushPose();g.pose().translate(cx-size/2,cy-size/2,0);
        g.pose().scale(size/16f,size/16f,1);g.renderItem(stack,0,0);
        g.pose().popPose();
    }

    public void render(GuiGraphics g,Font f,int x,int y,int w,int h,int mx,int my){
        this.x=x;this.y=y;this.w=w;this.h=h;this.mx=mx;this.my=my;
        if(mx!=lastX||my!=lastY)keys=false;
        lastX=mx;lastY=my;
        side=Math.clamp(w*34/100,91,137);
        hero=Math.min(h-6*18-4,Math.min(110,h*40/100));
        nav=y+hero+4;
        rx=x+side+(w<304?5:9);rw=x+w-rx;
        head=h>=210?23:20;
        foot=y+h-(h>=210?15:13);
        rows=y+head+3;
        filter=Math.min(78,Math.max(57,rw*30/100));
        Snapshot data=snapshot();
        drawProfile(g,f,data);
        if(data==EMPTY){
            text(g,f,"Открываю записи…",rx,y+h/2,rw,SEPIA,true);
            return;
        }
        if(ranks)drawRanks(g,f,data);
        else if(detail!=null)drawDetail(g,f,data);
        else drawGoals(g,f,data);
    }

    private int navY(int i){return nav+(y+h-nav)*i/Goal.GROUP.length;}
    private int rowY(int i){return rows+(foot-rows)*i/Goal.EACH;}
    private int navAt(double ax,double ay){
        for(int i=0;i<Goal.GROUP.length;i++)if(inside(ax,ay,x,navY(i),side,navY(i+1)-navY(i)))return i;
        return -1;
    }
    private int rowAt(double ax,double ay){
        for(int i=0;i<visible.size();i++)if(inside(ax,ay,rx,rowY(i),rw,rowY(i+1)-rowY(i)))return i;
        return -1;
    }
    private void drawProfile(GuiGraphics g,Font f,Snapshot data){
        int total=data.count(-1),rank=rank(total);
        boolean hover=over(x,y,side,hero);
        frame(g,x,y,side,hero,DARK,hover||ranks?GOLD:BRASS,0xFF634422);
        int sh=hero-30;
        art.scene(g,x+2,y+2,side-4,sh,rank);
        int start=y+sh+2;
        g.fill(x+2,start,x+side-2,start+1,BRASS);
        String label=Goal.RANK[rank];
        text(g,f,label,x+5,start+4,side-10,GOLD,true);
        String n=total+" / "+Goal.ALL.length;
        int mid=x+side/2,ny=start+15;
        g.drawString(f,n,mid-f.width(n)/2,ny,SNOW,false);
        int size=(side-f.width(n))/2-12;
        if(size>=8) {
            bar(g,x+7,ny+3,size,total,Goal.ALL.length,0xff385065,0xff60C0B4);
            bar(g,x+side-7-size,ny+3,size,total,Goal.ALL.length,0xff385065,0xff60C0B4);
        }
        for(int i=0;i<Goal.GROUP.length;i++){
            int a=navY(i),b=navY(i+1)-(i==Goal.GROUP.length-1?0:2),cy=(a+b)/2;
            boolean selected=i==group&&!ranks,hot=over(x,a,side,b-a);
            int nDone=data.count(i);
            g.fill(x+1,a,x+side-1,b,selected?PETROL:hot?0xffF9EACA:0xffE9CCA0);
            g.fill(x,a+1,x+1,b-1,selected?DARK:EDGE);
            g.fill(x+side-1,a+1,x+side,b-1,selected?DARK:EDGE);
            g.fill(x+1,b-1,x+side-1,b,selected?DARK:0xffD1A973);
            if(selected)g.fill(x+1,a,x+4,b,GOLD);
            int sz=side>105&&b-a>=18?16:12;
            int ix=x+(sz==16?14:11);
            iconAt(g,STAMPS[i],ix,cy,sz);
            int left=ix+sz/2+3;
            String value=nDone+"/"+Goal.EACH;
            text(g,f,Goal.GROUP[i],left,cy-4,x+side-left-f.width(value)-9,selected?SNOW:INK,false);
            right(g,f,value,x+side-5,cy-4,selected?MINT:nDone==Goal.EACH?TEAL:SEPIA);
        }
    }

    private void label(GuiGraphics g,Font f,String name,String button){
        int fy=y+head/2-4,fx=rx+rw-filter;
        g.fill(rx,y+head-1,rx+rw,y+head,EDGE);
        diamond(g,rx+4,fy+4,3,OXIDE);
        text(g,f,name,rx+12,fy,rw-filter-15,INK,false);
        boolean hot=over(fx,y,filter,head);
        frame(g,fx,y+1,filter,head-3,hot?0xff356B6E:PETROL,hot?GOLD:BRASS,DARK);
        text(g,f,button,fx+4,fy,filter-8,SNOW,true);
    }
    private void footer(GuiGraphics g,Font f,String msg){
        g.fill(rx,foot,rx+rw,foot+1,EDGE);
        text(g,f,msg,rx,foot+4,rw,SEPIA,true);
    }
    private void refresh(Snapshot data){
        visible.clear();
        for(Goal goal:Goal.ALL)if(goal.group==group&&(mode==0||data.done(goal)==(mode==2)))visible.add(goal);
        if(focused>=visible.size())focused=visible.size()-1;
    }
    private void drawGoals(GuiGraphics g,Font f,Snapshot data){
        label(g,f,Goal.GROUP[group]+"  "+data.count(group)+"/"+Goal.EACH,MODES[mode]);
        refresh(data);
        int hot=keys?focused:rowAt(mx,my);
        for(int i=0;i<visible.size();i++){
            Goal goal=visible.get(i);
            int a=rowY(i),b=rowY(i+1)-2,cy=(a+b)/2;
            boolean won=data.done(goal),multi=goal.max>1,highlight=i==hot;
            int value=data.value(goal);
            int outline=highlight?OXIDE:won?0xff508471:EDGE;
            int fill=highlight?0xffFFF1C9:won?0xffD1E2BE:0xffF7E7C3;
            g.fill(rx+1,a,rx+rw-1,b,outline);g.fill(rx,a+1,rx+rw,b-1,outline);
            g.fill(rx+1,a+1,rx+rw-1,b-1,fill);
            g.fill(rx+2,a+1,rx+rw-2,a+2,won?0xffF0F5D6:0xffFFF5D9);
            g.fill(rx+1,a+1,rx+3,b-1,highlight?OXIDE:won?TEAL:0xffD8B175);
            int sz=Math.min(26,b-a-5),cx=rx+6+sz/2;
            frame(g,cx-sz/2,cy-sz/2,sz,sz,won?PETROL:0xffEDD3A3,won?BRASS:0xffFFF0C8,won?TEAL:0xffB48A52);
            iconAt(g,goal.symbol(data.ordinary()),cx,cy,16);
            int start=cx+sz/2+5,space=rx+rw-start-6;
            int textY=cy-(b-a>=34?10:9);
            String stat=value+"/"+goal.max;
            int c=won?TEAL:INK;
            int badge=won||!multi?14:f.width(stat)+4;
            int badgeX=rx+rw-11;
            text(g,f,goal.heading(data.ordinary()),start,textY,space-badge,c,false);
            if(won)check(g,badgeX,textY+4,TEAL);
            else if(!multi)lock(g,badgeX,textY+4,0xff987442,fill);
            else right(g,f,stat,rx+rw-6,textY,value==0?SEPIA:TEAL);
            String line=goal.subtitle(data.ordinary());
            if(f.width(line)>space*1.14&&line.equals(goal.shortText))line=BRIEF[goal.ordinal()];
            text(g,f,line,start,textY+(b-a>=34?12:10),space,won?0xff3D5947:SEPIA,false);
            if(multi&&!won)bar(g,start,b-4,space,value,goal.max,0xffDAC196,TEAL);
        }
        if(visible.isEmpty()){
            int cy=(foot+rows)/2;
            iconAt(g,STAMPS[group],rx+rw/2,cy-19,24);
            text(g,f,mode==1?"Все цели выполнены":"Пока нет полученных",rx+4,cy+3,rw-8,TEAL,true);
            text(g,f,"Нажми F, чтобы сменить фильтр",rx+4,cy+17,rw-8,SEPIA,true);
        }
        String hint=over(x,y,side,hero)?"Открыть список званий":over(rx+rw-filter,y,filter,head)?"F • Сменить фильтр целей":
            rw<195?"ЛКМ • Условие   F • Фильтр":"ЛКМ • Подробнее     F • Фильтр     ← → • Раздел";
        var me=net.minecraft.client.Minecraft.getInstance().player;
        if(me!=null&&me.isCreative()&&!over(x,y,side,hero)&&!over(rx+rw-filter,y,filter,head))hint="Цели открываются в выживании";
        footer(g,f,hint);
    }
    private void drawDetail(GuiGraphics g,Font f,Snapshot data){
        var goal=detail;
        boolean done=data.done(goal);
        label(g,f,Goal.GROUP[goal.group],"‹ Назад");
        int a=rows,b=foot-2;
        frame(g,rx,a,rw,b-a,0xffFAEBC7,0xffFFF4D5,EDGE);
        int pad=rw>195?10:6,d=rx+pad,space=rw-pad*2;
        int bh=h>=210?44:34,sz=bh-8,cy=a+bh/2+2;
        frame(g,d,cy-sz/2,sz,sz,done?PETROL:0xffEAD0A0,BRASS,done?TEAL:SEPIA);
        iconAt(g,goal.symbol(data.ordinary()),d+sz/2,cy,sz>=32?24:16);
        int left=d+sz+6;
        text(g,f,goal.heading(data.ordinary()),left,cy-10,d+space-left,INK,false);
        if(done){
            check(g,left+4,cy+6,TEAL);
            text(g,f,"Получено",left+14,cy+2,d+space-left-14,TEAL,false);
        } else text(g,f,goal.max>1?goal.count(data.value(goal)):"В работе",left,cy+2,d+space-left,SEPIA,false);
        int line=a+bh+4;
        bar(g,d,line,space,data.value(goal),goal.max,0xffD8B988,TEAL);
        String[] parts=goal.parts();
        if(goal==Goal.SOUP&&space<182)parts=Goal.SMALL_DISHES;
        int hover=-1;
        int sub=parts==null?0:(parts.length+1)/2;
        int stride=Math.clamp((b-line-58)/Math.max(1,sub),12,19);
        int bottom=b-5-sub*stride;
        if(parts!=null){
            g.fill(d,bottom-3,d+space,bottom-2,EDGE);
            for(int i=0;i<parts.length;i++){
                int dx=d+i%2*(space/2),dy=bottom+i/2*stride+(stride-8)/2;
                if(over(dx,bottom+i/2*stride,space/2,stride)){
                    hover=i;
                    g.fill(dx,dy-1,dx+space/2-2,dy+9,0xffEDCF99);
                }
                boolean met=(data.bits(goal)&(1<<i))!=0;
                if(met)check(g,dx+5,dy+4,TEAL);
                else {
                    diamond(g,dx+5,dy+4,3,EDGE);
                    diamond(g,dx+5,dy+4,1,0xffFAEBC7);
                }
                text(g,f,parts[i],dx+13,dy,space/2-14,met?TEAL:SEPIA,false);
            }
        }
        int ty=line+(h>=210?11:7);
        float scale=1;
        var copy=Component.literal(goal.condition(data.ordinary()));
        while(scale>.76f && f.wordWrapHeight(copy,(int)(space/scale))*scale>bottom-ty-4)scale-=.05f;
        g.pose().pushPose();g.pose().translate(d,ty,0);g.pose().scale(scale,scale,1);
        g.drawWordWrap(f,copy,0,0,(int)(space/scale),INK);
        g.pose().popPose();
        footer(g,f,"ПКМ или Esc • Назад к целям");
        if(hover>=0)g.renderTooltip(f,icon(goal.partIcon(hover)),mx,my);
    }
    private void drawRanks(GuiGraphics g,Font f,Snapshot data){
        int total=data.count(-1),r=rank(total);
        label(g,f,"Звания","‹ Назад");
        int n=Goal.RANK.length;
        for(int i=0;i<n;i++){
            int a=rows+(foot-rows)*i/n,b=rows+(foot-rows)*(i+1)/n-2;
            int cy=(a+b)/2;
            boolean here=i==r,earned=i<=r;
            g.fill(rx+1,a,rx+rw-1,b,here?PETROL:earned?0xffD1E2BE:0xffF4E3BD);
            g.fill(rx,a+1,rx+2,b-1,here?GOLD:earned?TEAL:EDGE);
            g.fill(rx+1,b-1,rx+rw-1,b,here?DARK:earned?TEAL:EDGE);
            int color=here?GOLD:earned?TEAL:SEPIA;
            if(earned) {
                diamond(g,rx+13,cy,6,here?BRASS:TEAL);
                check(g,rx+13,cy,SNOW);
            }else lock(g,rx+13,cy,0xff997446,PAPER);
            String req=(i*5)+" / "+Goal.ALL.length;
            text(g,f,Goal.RANK[i],rx+25,cy-4,rw-36-f.width(req),here?SNOW:INK,false);
            right(g,f,req,rx+rw-6,cy-4,color);
        }
        footer(g,f,r==n-1?"Все звания получены":"До нового звания осталось "+((r+1)*5-total));
    }

    public void index(){
        detail=null;ranks=false;focused=-1;keys=false;
    }
    private void section(int i){
        index();group=Math.floorMod(i,Goal.GROUP.length);
    }
    private void cycle(){
        index();mode=(mode+1)%MODES.length;
    }
    public boolean click(double ax,double ay,int button){
        if(button==1&&(ranks||detail!=null)){index();return true;}
        if(button!=0||snapshot()==EMPTY)return false;
        int idx=navAt(ax,ay);
        if(idx>=0){section(idx);return true;}
        if(inside(ax,ay,x,y,side,hero)){
            boolean open=!ranks;
            index();ranks=open;return true;
        }
        if(inside(ax,ay,rx+rw-filter,y,filter,head)){
            if(ranks||detail!=null)index();
            else cycle();
            return true;
        }
        if(detail==null&&!ranks){
            idx=rowAt(ax,ay);
            if(idx>=0){detail=visible.get(idx);return true;}
        }
        return false;
    }
    public boolean scroll(double ax,double ay,double dy){
        if(dy==0||!inside(ax,ay,x,y,w,h))return false;
        section(group+(dy<0?1:-1));return true;
    }
    public boolean key(int key){
        if(key==GLFW.GLFW_KEY_ESCAPE&&(detail!=null||ranks)){
            index();return true;
        }
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT){
            section(group+(key==GLFW.GLFW_KEY_RIGHT?1:-1));return true;
        }
        if(ranks||detail!=null)return false;
        if(key==GLFW.GLFW_KEY_F){cycle();return true;}
        if(key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN){
            refresh(snapshot());
            if(!visible.isEmpty()){
                int d=key==GLFW.GLFW_KEY_DOWN?1:-1;
                focused=(!keys||focused<0)?(d==1?0:visible.size()-1):Math.floorMod(focused+d,visible.size());
                keys=true;
            }
            return true;
        }
        if((key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER)&&keys&&focused>=0&&focused<visible.size()){
            detail=visible.get(focused);
            return true;
        }
        return false;
    }
}
