package fw.trials;

import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import static fw.trials.Journal.*;

/** One client-only page shared by the atlas and /dungeons. Its lifetime and
 * snapshots belong to the screen, never a global cache of player progress. */
public final class ExpeditionPane {
    private static WeakReference<ExpeditionPane> receiver=new WeakReference<>(null);
    private static final Dungeon[] sites=Dungeon.values();
    private static final int PAPER=0xffffe6af, INK=0xff412e29, SOFT=0xff765335;
    private static final int NAVY=0xff202638, GOLD=0xffffd681, TEAL=0xff1a665f;
    private static final int[] CLOTH={0xff773643,0xff284961,0xff235653};
    private static final ResourceLocation[] STAMPS=Arrays.stream(sites).map(d->
        ResourceLocation.fromNamespaceAndPath("frosttrials","textures/gui/"+d.key+".png")).toArray(ResourceLocation[]::new);
    private static final ResourceLocation FOLIO=ResourceLocation.fromNamespaceAndPath("frosttrials","textures/item/sealed_folio.png");
    private static final String[] SHORT={"Театр под снегом","Синий дозор","Оранжерея"};
    private View view;
    private int selected=0,x,y,col,step;
    private long received,requested=-10000;
    private String tooltip,compact;

    static void accept(View v){
        var client=Minecraft.getInstance();
        if(client.player==null||client.level==null)return;
        if(v.open()){
            var screen=new Standalone();
            screen.pane.update(v);
            client.setScreen(screen);
        }else{
            var pane=receiver.get();
            if(pane!=null)pane.update(v);
        }
    }
    private void update(View v){
        if(view==null){
            for(int i=0;i<sites.length;i++)if(v.pages().get(i).has(HERE))selected=i;
        }
        view=v;
        received=Util.getMillis();
        requested=received;
    }
    public void open(){
        receiver=new WeakReference<>(this);
        long now=Util.getMillis();
        if(now-requested<1250)return;
        requested=now;
        if(Minecraft.getInstance().getConnection()!=null)PacketDistributor.sendToServer(Request.ONE);
    }
    public boolean click(double a,double b,int button){
        if(button!=0||a<x||a>=x+col||b<y||step<=0||b>=y+step*3)return false;
        selected=(int)((b-y)/step);return true;
    }
    public boolean key(int key){
        return switch(key){
            case 262,264 -> {selected=(selected+1)%3;yield true;}
            case 263,265 -> {selected=(selected+2)%3;yield true;}
            default -> false;
        };
    }
    private static void text(GuiGraphics g,Font f,String s,int x,int y,int max,int color){
        if(max<=0)return;
        String t=f.width(s)<=max?s:f.plainSubstrByWidth(s,Math.max(1,max-f.width("…")))+"…";
        g.drawString(f,t,x,y,color,false);
    }
    private static void center(GuiGraphics g,Font f,String s,int x,int y,int w,int color){
        text(g,f,s,x+Math.max(0,(w-f.width(s))/2),y,w,color);
    }
    private static void seal(GuiGraphics g,int x,int y,int color){
        g.fill(x-1,y-2,x+2,y+3,color);g.fill(x-2,y-1,x+3,y+2,color);
        g.fill(x,y,x+1,y+1,0xffffedb9);
    }
    private static void frame(GuiGraphics g,int a,int b,int w,int h,int edge,int fill){
        g.fill(a+1,b,a+w-1,b+h,edge);g.fill(a,b+1,a+w,b+h-1,edge);
        g.fill(a+1,b+1,a+w-1,b+h-1,fill);
    }
    private int remaining(Page p){
        return Math.max(0,p.seconds()-(int)Math.max(0,Util.getMillis()-received)/1000);
    }
    private String status(Page p){
        int remain=remaining(p);
        if(remain>0)return String.format(Locale.ROOT,"%02d:%02d",remain/60,remain%60);
        return switch(p.state()){
            case OFFLINE->"Вне игры";
            case OPEN->"Открыт";
            case WAITING->"Ждёт выхода";
            case PREPARING->"Подготовка";
            default->"Проверка";
        };
    }
    private static final String[][] MARKS={
        {"XX.....XX","XXXXXXXXX","X.XXXXX.X","XXXX.XXXX","..XXXXX..","...XXX...","....X....","..XXXXX.."},
        {"....X....","...XXX...","X..XXX..X",".XXXXXXX.","..XXXXX..","..XXXXX..",".XX...XX.","X.......X"},
        {".XXXXXXX.","XX.....XX","X.......X","XXXXXXXXX","X..XXX..X","X...X...X","X.......X","XXXXXXXXX"}
    };
    private static void mark(GuiGraphics g,int i,int x,int y,int c){
        for(int v=0;v<8;v++)for(int u=0;u<9;u++)
            if(MARKS[i][v].charAt(u)=='X')g.fill(x+u,y+v,x+u+1,y+v+1,c);
    }
    private String rowTip(int i,Page p){
        var d=sites[i];
        return switch(p.state()){
            case OPEN -> "После победы — "+d.minutes+" мин отдыха. Вернутся стража и босс.";
            case OFFLINE -> "Доступно на сервере кампании.";
            case WAITING -> p.has(HERE)?"Ты ещё внутри. Выйди за границу. Появится отметка «Ты снаружи».":
                "Внутри ещё есть игроки. Подожди снаружи.";
            case PREPARING -> "Стража возвращается. Подождите снаружи.";
            default -> "Осталось "+status(p)+". Обновление только без игроков внутри.";
        };
    }
    private String tactic(Page p){
        if(p.state()!=OPEN)return rowTip(selected,p);
        if(p.cycle()>1)return switch(selected){
            case 0 -> "Ритм света и порядок масок сменились. Сверься с афишей.";
            case 1 -> "Заново настрой насос и ворот. На льду смотри за огнями.";
            default -> "Изменились ход пара и поворот зеркал. Проверь обе рамы.";
        };
        return switch(selected){
            case 0 -> "Разрежь нити или ударь Сороку, когда она опустится.";
            case 1 -> "Встань перед фонарём и увернись в конце рывка Рыси.";
            default -> "Подставь зеркало под удар. Осколки откроют фланг.";
        };
    }
    private void tile(GuiGraphics g,Font f,int i,Page p,int mx,int my){
        int a=x,b=y+i*step,h=step-4;
        boolean active=i==selected,hot=mx>=a&&mx<a+col&&my>=b&&my<b+h;
        int hue=CLOTH[i];
        int ink=active?PAPER:INK;
        frame(g,a,b,col,h,active?NAVY:hot?hue:0xffae8651,active?hue:hot?0xffffeac1:0xffe6c997);
        g.fill(a+2,b+1,a+4,b+h-1,active?0xffefb963:hue);
        int cy=b+h/2;
        int size=h>=54&&col>=140?40:20;
        int tx=a+size+14,len=col-size-19;
        int at=a+8;
        frame(g,at-2,cy-size/2-2,size+4,size+4,active?0xffcba572:0xff92603a,NAVY);
        g.blit(STAMPS[i],at,cy-size/2,size,size,0,0,20,20,20,20);
        text(g,f,sites[i].boss,tx,cy-(h>=49?16:10),len,ink);
        if(h>=49)text(g,f,"Заход "+p.cycle(),tx,cy-3,len,active?0xfff0cc99:SOFT);
        int sy=cy+(h>=49?10:3);
        int tint=active?(p.state()==OPEN?0xffa4efcf:GOLD):p.state()==OPEN?TEAL:0xff894024;
        seal(g,tx+2,sy+3,tint);
        String s=status(p);
        if(f.width(s)>len-8&&p.state()==WAITING)s="Занято";
        if(f.width(s)>len-8&&p.state()==PREPARING)s="Сборка";
        text(g,f,s,tx+8,sy,len-8,tint);
        if(p.state()==COOLDOWN){
            int span=col-8;
            g.fill(a+5,b+h-3,a+5+span,b+h-2,active?0xff171d29:0xffc9a778);
            g.fill(a+5,b+h-3,a+5+span-(int)(span*Math.min(1,remaining(p)/(sites[i].minutes*60.0))),b+h-2,active?GOLD:hue);
        }
        if(hot&&active)tooltip=rowTip(i,p);
    }
    private void detail(GuiGraphics g,Font f,int a,int b,int w,int h,int mx,int my){
        var p=view.pages().get(selected);
        var d=sites[selected];
        int hue=CLOTH[selected];
        boolean small=h<172;
        String place=f.width(d.title)<=w-14?d.title:SHORT[selected];
        int band=small?20:25;
        frame(g,a,b,w,band,NAVY,hue);
        center(g,f,place,a+4,b+(band-8)/2,w-8,PAPER);
        g.fill(a+3,b+band-2,a+w-3,b+band-1,0xffc08a51);
        int r=b+band+(small?5:9), delta=small?12:16;
        boolean open=p.state()==OPEN;
        String number="Заход "+p.cycle();
        text(g,f,number,a+2,r,w/2,INK);
        String wins="Победы · "+p.clears();
        text(g,f,wins,a+w-2-f.width(wins),r,w-4,TEAL);
        String stage=open?p.next():switch(p.state()){
            case WAITING -> p.has(HERE)?"Выйди за пределы":"Внутри есть игроки";
            case PREPARING -> "Обновление";
            case OFFLINE -> "Вне кампании";
            default -> "Отдых · "+status(p);
        };
        text(g,f,stage,a+2,r+delta,w-4,open?hue:0xff963f2f);
        if(mx>=a&&mx<a+w&&my>=b&&my<r+delta*2)tooltip=rowTip(selected,p);
        r+=2*delta;
        g.fill(a+1,r,a+w-1,r+1,0xffb98e58);
        r+=small?5:9;
        String first=p.state()==OFFLINE?"Архив походов":p.has(MINE)?"Твой трофей":p.has(WON)?"Трофей выдан":"Трофей доступен";
        String point=p.has(EARNED)?"+1 очко получено":p.clears()>0?"Очко ожидает":"Первая победа · +1";
        String reward=p.has(EXTRA)?"Бонус тайника":p.clears()>0?"Обычная добыча":"Личный набор";
        String[] lines={first,point,reward};
        String[] tips={
            "Трофей один на мир. В первой группе его получает игрок с наибольшим вкладом.",
            "За первую победу над каждым боссом — одно очко в раздел «Навыки».",
            "За вклад в бой — припасы и "+switch(selected){
                case 0 -> "зелье лечения.";
                case 1 -> "зелье скорости.";
                default -> "зелье ночного зрения.";
            }
        };
        for(int i=0;i<3;i++){
            int y0=r+i*delta;
            boolean hot=mx>=a&&mx<a+w&&my>=y0-2&&my<y0+delta-2;
            if(hot){
                g.fill(a,y0-2,a+w,y0+10,0x33b27c3f);tooltip=tips[i];
                compact=switch(i){
                    case 0 -> "Первое место по вкладу в бой.";
                    case 1 -> "Очко за первую личную победу.";
                    default -> "Помоги группе, чтобы получить долю.";
                };
            }
            mark(g,i,a+2,y0,i==0?0xffa45b20:i==1?TEAL:hue);
            text(g,f,lines[i],a+16,y0,w-17,INK);
        }
        int by=b+h-(small?24:34);
        frame(g,a,by,w,b+h-by,0xffb18450,0xffe6c593);
        g.blit(FOLIO,a+4,by+(b+h-by-16)/2,0,0,16,16,16,16);
        String note=!p.path().isEmpty()?p.path():p.has(Journal.FOLIO)?"Книга найдена":"Тайная запись";
        boolean tall=!small;
        if(tall)text(g,f,!p.path().isEmpty()?"Изучено":"Фолиант",a+24,by+6,w-27,SOFT);
        text(g,f,note,a+24,by+(tall?19:8),w-27,!p.path().isEmpty()?TEAL:INK);
        if(mx>=a&&mx<a+w&&my>=by&&my<=b+h)tooltip=!p.path().isEmpty()?
            p.path()+". Запись открыта. Ранги изучаются отдельно.":
            "Книгу можно передать. ПКМ — осмотреть. Shift + ПКМ — изучить.";
        if(mx>=a&&mx<a+w&&my>=by&&my<=b+h)compact=!p.path().isEmpty()?"Запись уже изучена":"Изучить · Shift + ПКМ";
        int info=r+3*delta+1,rows=Math.max(0,(by-3-info)/10);
        if(rows>0){
            String message=tooltip!=null?tooltip:tactic(p);
            var paragraphs=f.split(Component.literal(message),w-10);
            if(paragraphs.size()>rows){
                if(compact==null)compact=p.state()==OPEN?
                    (p.cycle()>1?switch(selected){
                        case 0 -> "На афише новый порядок масок.";
                        case 1 -> "На льду новый путь огней.";
                        default -> "Проверь углы обоих зеркал.";
                    }:"После победы отдых "+d.minutes+" мин."):
                    (p.has(HERE)?"Для обновления выйди из данжа.":"Дождись открытия снаружи.");
                tooltip=null;
                paragraphs=f.split(Component.literal(compact),w-10);
            }else tooltip=null;
            g.fill(a+1,info,a+2,by-4,0xffbd945f);
            int top=info+Math.max(1,(by-info-paragraphs.size()*10)/2);
            for(int i=0;i<Math.min(rows,paragraphs.size());i++)
                g.drawString(f,paragraphs.get(i),a+7,top+10*i,SOFT,false);
        }else tooltip=null;
    }
    public void render(GuiGraphics g,Font f,int a,int b,int w,int h,int mx,int my){
        if(Util.getMillis()-requested>=3000)open();
        tooltip=null;compact=null;
        if(view==null){
            center(g,f,Util.getMillis()-requested<1800?"Запрашиваю журнал…":"Журнал доступен в мире кампании",a,b+h/2-4,w,SOFT);
            return;
        }
        int end=b+h;
        col=w*42/100;
        x=a;y=b+17;step=(h-31)/3;
        int right=a+col+10;
        int total=view.pages().stream().mapToInt(p->p.clears()>0?1:0).sum();
        text(g,f,"Подземелья",a+2,b+1,w/2,INK);
        String tally="Пройдено "+total+" / 3";
        text(g,f,tally,a+w-f.width(tally)-2,b+1,w/2,TEAL);
        g.fill(a+1,b+12,a+w-1,b+13,0xffac7c42);
        for(int i=0;i<3;i++)tile(g,f,i,view.pages().get(i),mx,my);
        detail(g,f,right,y,a+w-right,step*3-4,mx,my);
        g.fill(a+1,end-13,a+w-1,end-12,0xffb5864e);
        String footer=view.waiting()>0||view.casePending()?
            "Освободи место для наград"+(view.waiting()>0?" · "+view.waiting():""):
            "Выбери босса · Наведи курсор на награду";
        center(g,f,footer,a,end-8,w,view.waiting()>0||view.casePending()?0xff923727:SOFT);
    }
    private static final class Standalone extends Screen {
        final ExpeditionPane pane=new ExpeditionPane();
        Standalone(){super(Component.literal("Журнал походов"));}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            super.render(g,mx,my,partial);
            int w=Math.min(width-16,430),h=Math.min(height-12,294),l=(width-w)/2,t=(height-h)/2;
            g.fill(0,0,width,height,0x7812101e);
            frame(g,l-1,t-1,w+2,h+2,0xff111523,0xff3a3343);
            frame(g,l+3,t+3,w-6,h-6,0xffbe9259,NAVY);
            frame(g,l+5,t+22,w-10,h-27,0xffbe945b,0xffefd7a9);
            seal(g,l+14,t+12,GOLD);
            text(g,font,"Журнал походов",l+23,t+9,w-88,PAPER);
            text(g,font,"Esc",l+w-29,t+9,28,GOLD);
            pane.render(g,font,l+12,t+29,w-24,h-41,mx,my);
        }
        @Override public boolean mouseClicked(double x,double y,int button){
            return pane.click(x,y,button)||super.mouseClicked(x,y,button);
        }
        @Override public boolean keyPressed(int key,int scan,int mods){
            return pane.key(key)||super.keyPressed(key,scan,mods);
        }
    }
}
