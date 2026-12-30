package fw.aware;

import northatlas.*;
import static northatlas.Season.*;
import static northatlas.SeasonPlan.*;
import static fw.aware.SkillBook.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.network.PacketDistributor;

/** A native spread in the existing folio. Values and confirmation tokens come only from the server. */
final class SeasonPage {
    final SkillBook b;
    int[] a=new int[LEN],levels=new int[SeasonRates.SIZE];
    int section=0,mode=0,selected=-1,offset=0,details=0,waitFor=-1,deadline,hoverX,hoverY;
    int lastNonce,notice,oldFree;
    boolean entered=false,waiting=false;
    long opened,turn,toast;
    final List<Integer> groups=new ArrayList<>();
    static final int PAPER=0xffffedc5, GOLD=0xffffd477, MUTE=0xffb3c9df,INK=0xff3d2318, LABEL=0xff75502f, TEAL=0xff165148, MINT=0xff76edd4, BRASS=0xffb98a4a;
    static final int[] ART={40,8,147,97,90,144,14,158,9,91,38,142};
    static final String[] LEFT={"Начало пути","Знакомства","Сюжетные задания","Поручения","Исследование мира","Первая победа","Повторная победа","Личные достижения","Боевые испытания","Ремесло","Лаки-блоки","Тайны мира"};
    static final String[] GUIDES={
        "Начните с трёх очков. Выполняйте задания, исследуйте мир и побеждайте боссов. Заработанные очки можно тратить сразу.",
        "Знакомьтесь с жителями. За первую встречу с каждым из них вы получите одно очко.",
        "Сдавайте задания жителям. Очки выдаются один раз и дополняют предметные награды.",
        "Выполняйте просьбы жителей. Каждое поручение приносит одно очко.",
        "Подойдите к цели по поверхности на 26 блоков или ближе. За каждое место вы получите 1 очко.",
        "За первую победу над каждым боссом вам начислят четыре очка. У каждого участника свой зачёт.",
        "Вторая победа над каждым боссом даёт ещё одно очко. Затем остаются обычные награды.",
        "Личные достижения засчитываются по одному. За каждый рубеж вы получите очко.",
        "Побеждайте враждебных мобов сами. Игроки, призванные существа и мобы из спавнеров не считаются.",
        "Выполните пять разных задач. Каждая даёт одно очко, повторять один рецепт нет смысла.",
        "Открывайте лаки-блоки. На каждом из трёх рубежей вам гарантировано одно очко.",
        "Две тайны скрыты в подземельях. Лично доберитесь до тайника после открытия прохода."};
    SeasonPage(SkillBook owner){b=owner;}
    boolean shown(){return mode!=0;}
    void sync(int[] state,int[] paid){
        if(state.length!=LEN)return;
        a=state;
        FieldCompass.seen(a[SITES_MASK]);
        if(paid.length==levels.length)levels=paid;
        else for(int i=0;i<levels.length;i++)levels[i]=b.rank(i);
        if(!entered&&a[OPEN]!=0){
            entered=true;show(2);selected=a[OPEN]==2?ALL:-1;
        }
        if(waiting&&a[NONCE]==0&&a[COOL]>0){
            waiting=false;selected=-1;notice=a[FREE]-oldFree;toast=time();offset=details=0;b.sound("learn");
        }else if(waiting&&(a[NONCE]==0||a[ALLOWED]!=0))waiting=false;
        if(a[NONCE]!=0&&a[CHOICE]==waitFor){waitFor=-1;details=0;}
        if(mode==2)populate();
    }
    void populate(){
        groups.clear();groups.add(ALL);
        for(int group:BRANCHES)if(invested(levels,group)>0){
            groups.add(group);
            if(group==3)for(int j=SCHOOL;j<SCHOOL+6;j++)if(invested(levels,j)>0)groups.add(j);
        }
        for(var book:Chapters.books)if(invested(levels,book.id())>0)groups.add(book.id());
        offset=Math.clamp(offset,0,Math.max(0,groups.size()-10));
    }
    void show(int target){
        mode=target;opened=time();turn=opened;details=offset=0;selected=-1;waitFor=-1;waiting=false;
        if(mode==2)populate();
    }
    int blocked(int i){return SeasonPlan.blocked(levels,i);}
    String why(int i){return switch(blocked(i)){
        case 2->"Уже выбраны две специализации";
        case 3->"Уже выбрана легендарная";
        case 4->"Сначала изучите основу книги";
        default->"Сначала выполните условия";
    };}
    void send(int what,boolean confirm){
        PacketDistributor.sendToServer(new Loadout.Request(b.s.getMenu().containerId,what,confirm?-13:-12,confirm?a[NONCE]:0));
    }
    void close(){
        if(mode==2)send(-1,false);
        show(0);b.sound("click");b.hovered=time();
    }
    boolean hit(int x,int y,int l,int t,int w,int h){return x>=l&&x<l+w&&y>=t&&y<t+h;}
    boolean hover(int l,int t,int w,int h){return hit(hoverX,hoverY,l,t,w,h);}
    int rowY(int row){return 249+row*(94+b.extra()/6);}
    int scopeY(int row){return 305+row*(94+b.extra()/5);}
    int rowX(int col){return 44+col*536;}
    void click(int x,int y){
        int extra=b.extra();
        if(y<80){close();return;}
        if(hit(x,y,744,837+extra,353,69)){
            if(mode==2)send(-1,false);
            show(mode==1?2:1);b.sound("click");return;
        }
        if(mode==1){
            if(hit(x,y,354,833+extra,342,81)||section==12&&hit(x,y,1171,835+extra,470,79)){
                turn=time();section=section==12?0:12;b.sound("click");return;
            }
            if(section==4)for(int j=0;j<SITES.length;j++){
                if(hit(x,y,1171,siteTop(j),470,54)){
                    if((a[SITES_MASK]&(1<<j))!=0)return;
                    if(!FieldCompass.choose(j)){mapError=true;return;}
                    mapError=false;b.sound("click");
                    if(FieldCompass.selected()==j&&FieldCompass.held())
                        PacketDistributor.sendToServer(new Loadout.Request(b.s.getMenu().containerId,j,-14,0));
                    return;
                }
            }
            for(int i=0;i<12;i++)if(hit(x,y,rowX(i%2),rowY(i/2),514,83)){
                if(i!=section){turn=time();section=i;b.sound("click");}return;
            }
        }else{
            if(groups.size()>10&&hit(x,y,569,773+extra,128,51)){wheel(1,1,x<633?1:-1);return;}
            for(int j=0;j<10&&j+offset<groups.size();j++)if(hit(x,y,rowX(j%2),scopeY(j/2),514,83)){
                selected=groups.get(offset+j);waiting=false;waitFor=selected;
                send(selected,false);turn=time();details=0;b.sound("click");return;
            }
            if(hit(x,y,1171,835+extra,470,79)&&selected>=0&&!waiting){
                if(a[NONCE]==0||a[CHOICE]!=selected){send(selected,false);return;}
                if(a[ALLOWED]==0){waiting=true;oldFree=a[FREE];send(selected,true);b.sound("click");}
            }
        }
    }
    List<Integer> lost(){
        List<Integer> list=new ArrayList<>();var reset=SeasonPlan.plan(levels,selected,null);
        if(reset!=null)for(int i=0;i<levels.length;i++)if(reset.after()[i]<levels[i])list.add(i);
        return list;
    }
    void wheel(int x,int y,double d){
        if(mode!=2||d==0)return;
        int direction=d>0?-1:1;
        if(x>1140)details=Math.clamp(details+direction,0,Math.max(0,lost().size()-6));
        else offset=Math.clamp(offset+direction*2,0,Math.max(0,groups.size()-10));
    }
    void txt(GuiGraphics g,String text,int x,int y,float z,int c,int width){b.text(g,text,x,y,z,c,width,false);}
    void mid(GuiGraphics g,String text,int x,int y,float z,int c,int width){b.text(g,text,x,y,z,c,width,true);}
    int lines(GuiGraphics g,String value,int x,int y,float z,int c,int width,int step){
        String line="";
        for(String word:value.split(" ")){
            String next=line.isEmpty()?word:line+" "+word;
            if(!line.isEmpty()&&b.font.width(next)*z>width){txt(g,line,x,y,z,c,width);line=word;y+=step;}
            else line=next;
        }
        if(!line.isEmpty())txt(g,line,x,y,z,c,width);
        return y+step;
    }
    void gem(GuiGraphics g,int x,int y,int r,int c){
        for(int i=-r+1;i<r;i+=2){int w=r-Math.abs(i);g.fill(x-w,y+i,x+w,y+i+2,c);}
    }
    void frame(GuiGraphics g,int x,int y,int w,int h,int edge,int color){
        g.fill(x+5,y,x+w-5,y+h,edge);g.fill(x,y+5,x+w,y+h-5,edge);
        g.fill(x+6,y+2,x+w-6,y+h-2,color);g.fill(x+2,y+6,x+w-2,y+h-6,color);
    }
    void rule(GuiGraphics g,int y){
        g.fill(1178,y,1392,y+2,BRASS);g.fill(1419,y,1634,y+2,BRASS);gem(g,1405,y,9,0xff9a5d2b);gem(g,1405,y,4,PAPER);
    }
    void progress(GuiGraphics g){
        int earned=a[EARNED],left=TOTAL-earned;
        txt(g,"Заработано",48,110,3.35f,PAPER,590);
        b.text(g,earned+" / "+TOTAL,1009,109,3.4f,GOLD,174,true);
        int x=53,y=171,w=1035,fill=w*Math.min(earned,TOTAL)/TOTAL;
        g.fill(x,y-5,x+w,y+6,0xff3d5270);
        g.fill(x,y-3,x+w,y+4,0xff111c31);
        g.fill(x,y-3,x+fill,y+4,0xffeaaa4d);
        g.fill(x,y-3,x+fill,y,0xffffda8a);
        gem(g,x,y,8,GOLD);gem(g,x+w,y,8,left==0?GOLD:0xff899bb0);
        gem(g,x+fill,y,13,0xff69401b);gem(g,x+fill,y,10,GOLD);gem(g,x+fill,y,5,PAPER);
        txt(g,"Источники очков",49,203,2.65f,PAPER,540);
        String remaining=left==0?"Все очки получены":"Осталось получить  "+left;
        txt(g,remaining,1091-Math.min(397,Math.round(b.font.width(remaining)*2.12f)),207,2.12f,MUTE,397);
    }
    void sources(GuiGraphics g){
        progress(g);
        for(int i=0;i<12;i++){
            int x=rowX(i%2),y=rowY(i/2),count=a[12+i];boolean sel=i==section,done=count==MAX[i],over=hover(x,y,514,83);
            frame(g,x,y,514,83,sel?GOLD:over?0xff9cb9d1:0xff435a78,sel?0xff154449:over?0xff293a56:0xff19273f);
            if(i==10){
                var id=textures.computeIfAbsent("season-lucky",key->net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("luckygroundwork","textures/block/lucky_block.png"));
                g.blit(id,x+18,y+17,49,49,0f,0f,32,32,32,32);
            }else icon(g,ART[i],x+43,y+41,61);
            txt(g,LEFT[i],x+86,y+20,2.48f,sel?PAPER:0xfff0e2c6,290);
            mid(g,count+" / "+MAX[i],x+447,y+30,2.45f,done?MINT:GOLD,113);
            g.fill(x+86,y+56,x+371,y+62,0xff10192c);
            if(count>0)g.fill(x+86,y+56,x+86+285*count/MAX[i],y+62,done?MINT:0xffd69a44);
        }
    }
    void footer(GuiGraphics g){
        int y=837+b.extra();
        String[] names={"Свободно","Вложено"};
        int[] nums={a[FREE],a[SPENT]};
        for(int i=0;i<names.length;i++){
            int x=48+330*i;
            if(i>0)g.fill(x-14,y+3,x-12,y+65,0xff937952);
            boolean budget=mode==1&&i==1;
            if(budget&&hover(354,y-4,342,81))g.fill(x-7,y-4,x+312,y+72,0x35487e9e);
            txt(g,names[i]+(budget?"  ›":""),x,y+3,2.2f,budget?GOLD:MUTE,181);
            txt(g,""+nums[i],x,y+34,3.15f,i==0?GOLD:PAPER,180);
        }
        frame(g,744,y,353,69,BRASS,hover(744,y,353,69)?0xff25675c:0xff18463f);
        if(mode==1)tex(g,"item/lesser_oblivion",756,y+6,56,56);
        mid(g,mode==1?"Свитки забвения":"К источникам очков",mode==1?944:920,y+24,2.42f,PAPER,mode==1?254:320);
    }
    static String targetTitle(int id){
        var v=Chapters.owner(id);
        return v==null?SeasonPlan.title(id):v.name();
    }
    void title(GuiGraphics g,String text){
        mid(g,text,1406,133,3f,INK,458);rule(g,184);
    }
    void check(GuiGraphics g,int y,String label,String val,boolean ok){
        gem(g,1193,y+10,10,ok?TEAL:0xffa77e4f);gem(g,1193,y+10,5,ok?0xff64e9bb:0xfff4d9a5);
        int width=Math.min(180,(int)(b.font.width(val)*2.1f));
        txt(g,label,1217,y,2.22f,INK,400-width-10);
        if(!val.isEmpty())b.text(g,val,1631-width/2,y,2.1f,ok?TEAL:LABEL,width+1,true);
    }
    void costs(GuiGraphics g){
        title(g,"Стоимость веток");
        mid(g,"Вложено  /  Все ранги",1406,208,2.26f,LABEL,448);
        for(int j=0;j<BRANCHES.length;j++){
            int id=BRANCHES[j],y=247+40*j;
            int own=invested(levels,id);
            check(g,y,targetTitle(id),own+" / "+total(id),own>0);
        }
        rule(g,570);
        mid(g,"Из них в школах магии",1406,592,2.2f,LABEL,439);
        for(int j=0;j<6;j++){
            int id=SCHOOL+j,v=invested(levels,id);
            check(g,630+j*32,targetTitle(id),v+" / "+total(id),v>0);
        }
        int y=835+b.extra();
        frame(g,1171,y,470,76,0xff784823,hover(1171,y,470,76)?0xff256756:0xff15453d);
        mid(g,"‹  Мой прогресс",1406,y+26,2.4f,PAPER,413);
    }
    boolean mapError;
    int siteTop(int j){return 310+j*(56+b.extra()/8);}
    void exploration(GuiGraphics g){
        lines(g,GUIDES[4],1179,207,2.14f,LABEL,454,28);
        int active=FieldCompass.selected();
        for(int j=0;j<SITES.length;j++){
            int y=siteTop(j);
            boolean done=(a[SITES_MASK]&(1<<j))!=0,guide=active==j,hot=!done&&hover(1171,y,470,54);
            int main=guide?PAPER:done?TEAL:INK;
            int sub=guide?0xffa4efda:done?TEAL:LABEL;
            if(guide||hot)frame(g,1171,y,470,54,guide?0xff986027:BRASS,guide?0xff174941:0xffedcd92);
            else g.fill(1179,y+54,1636,y+55,0x66af8045);
            gem(g,1193,y+26,10,guide?GOLD:done?TEAL:0xffa77e4f);
            gem(g,1193,y+26,5,done?MINT:guide?PAPER:0xfffae1ac);
            txt(g,SITES[j].name(),1215,y+5,2.13f,main,309);
            txt(g,done?"Посещено":FieldCompass.heading(SITES[j]),1215,y+30,1.81f,sub,309);
            mid(g,done?"+1":guide?"Снять":"Вести ›",1584,y+17,2.07f,guide?GOLD:TEAL,99);
        }
        int y=766+b.extra();
        String hint=a[16]==MAX[4]?"Вы посетили все восемь мест.":mapError?"Не удалось поставить цель в книге.":
            active<0?FieldCompass.held()?"Нажмите «Вести», чтобы открыть Полевой атлас.":"Полевой атлас создаётся из книги и компаса.":
            FieldCompass.busy()?"Сначала остановите свой маршрут в книге.":"Возьмите Полевой атлас и нажмите ПКМ. Идите за красной стрелкой.";
        lines(g,hint,1179,y,1.93f,mapError?0xff92381b:TEAL,456,24);
        rule(g,833+b.extra());
        mid(g,"Посещено   "+a[16]+" / "+MAX[4],1406,861+b.extra(),2.73f,TEAL,436);
    }
    void checklist(GuiGraphics g,int i){
        if(i==12){costs(g);return;}
        title(g,LEFT[i]);
        if(i==4){exploration(g);return;}
        int y=lines(g,GUIDES[i],1179,213,2.26f,LABEL,454,29)+26;
        switch(i){
            case 0->{
                String[] labels={"Стартовые очки","За выполненные цели","Свободно","Вложено"};
                int[] v={3,a[EARNED]-3-a[CARRY],a[FREE],a[SPENT]};
                for(int j=0;j<labels.length;j++)check(g,y+43*j,labels[j],""+v[j],v[j]>0);
                if(a[CARRY]>0){check(g,y+172,"Перенесено",""+a[CARRY],true);y+=43;}
                rule(g,y+183);
                check(g,y+212,"Специализации",count(levels,false)+" / 2",count(levels,false)>0);
                check(g,y+255,"Из них легендарных",count(levels,true)+" / 1",count(levels,true)>0);
                lines(g,"Нажмите «Вложено», чтобы сравнить стоимость веток.",1179,y+306,2.04f,LABEL,454,26);
            }
            case 1->{for(int j=0;j<6;j++)check(g,y+55*j,Season.npc(j),"+1",(a[SEEN]&(1<<j))!=0);}
            case 2,3->{
                int[] list=i==2?STORY:SIDE;
                for(int j=0;j<list.length;j++){
                    int q=list[j],t=y+j*57;
                    check(g,t,Season.quest(q),"+"+QUEST[q],(a[QUESTS]&(1<<q))!=0);
                    txt(g,Season.giver(q),1217,t+26,1.95f,LABEL,375);
                }
            }
            case 5,6->{
                for(int j=0;j<4;j++)check(g,y+j*56,BOSS[j],i==5?"+4":"+1",(a[i==5?FIRST:SECOND]&(1<<j))!=0);
                rule(g,y+232);
                tex(g,"item/greater_oblivion",1180,y+262,78,78);
                lines(g,a[PENDING]>0?"Для свитка нужна свободная ячейка.":a[FIRST]==15?"Великий свиток получен.":"Великий свиток за победу над всеми четырьмя.",1274,y+263,2.17f,TEAL,355,29);
            }
            case 7->{for(int j=0;j<HONORS.length;j++)check(g,y+51*j,"Достижений  "+HONORS[j],Math.min(a[ACH],HONORS[j])+" / "+HONORS[j],a[ACH]>=HONORS[j]);}
            case 8,9->{
                String[] labels=i==8?new String[]{"Враги","Враги","Враги","Виды врагов","Враги в подземельях"}:new String[]{"Разные зелья","Железная броня","Добыть алмаз","Разная еда","Механизм Create"};
                int[] value=i==8?new int[]{a[KILLS],a[KILLS],a[KILLS],a[TYPES],a[DEEP]}:new int[]{a[BREWS],Integer.bitCount(a[ARMOR]),(a[CRAFT]>>2)&1,a[FOODS],(a[CRAFT]>>4)&1};
                int[] goal=i==8?new int[]{15,50,100,10,25}:new int[]{5,4,1,5,1};
                for(int j=0;j<5;j++)check(g,y+j*55,labels[j],Math.min(value[j],goal[j])+" / "+goal[j],(a[i==8?BATTLE:CRAFT]&(1<<j))!=0);
                rule(g,y+280);
                lines(g,i==8?"За повторы на одном месте действует ограничение.":"Соберите деталь Create, установите её и запустите вращение рядом с собой.",1179,y+308,2.15f,LABEL,456,28);
            }
            case 10->{for(int j=0;j<3;j++)check(g,y+58*j,"Открыто блоков",Math.min(a[BLOCKS],LUCKY[j])+" / "+LUCKY[j],a[BLOCKS]>=LUCKY[j]);}
            case 11->{
                check(g,y,"Белый лес","+1",(a[HIDDEN]&1)!=0);
                lines(g,"Загляните в тайную комнату воспоминаний.",1217,y+37,2.15f,LABEL,407,28);
                check(g,y+146,"Оранжерея","+1",(a[HIDDEN]&2)!=0);
                lines(g,"Ищите у дренажа, когда пар перестанет закрывать путь.",1217,y+183,2.15f,LABEL,407,28);
            }
        }
        rule(g,833+b.extra());mid(g,"Получено   "+a[12+i]+" / "+MAX[i],1406,861+b.extra(),2.73f,TEAL,436);
    }

    static String duration(int seconds){
        if(seconds<60)return seconds+" с";
        return seconds<3600?seconds/60+" мин "+seconds%60+" с":seconds/3600+" ч "+(seconds/60%60)+" мин";
    }
    void scrolls(GuiGraphics g){
        txt(g,"Свитки забвения",49,115,3.55f,GOLD,580);
        String status=a[LOCK]>0?"В бою":a[COOL]>0?"До сброса  "+duration(a[COOL]):"Сброс доступен";
        mid(g,status,876,122,2.4f,a[LOCK]>0||a[COOL]>0?GOLD:MINT,428);
        for(int i=0;i<2;i++){
            int x=rowX(i);
            tex(g,i==0?"item/lesser_oblivion":"item/greater_oblivion",x,181,96,96);
            txt(g,i==0?"Малый свиток":"Великий свиток",x+114,186,2.6f,PAPER,378);
            String sale=i==0?"Ворон · 8 монет":"Ворон · 24 монеты";
            txt(g,a[MINOR+i]==1?"В инвентаре":sale,x+114,230,2.15f,a[MINOR+i]==1?MINT:MUTE,382);
        }
        g.fill(48,283,1095,285,0x88af9266);
        for(int j=0;j<10&&offset+j<groups.size();j++){
            int group=groups.get(j+offset);int x=rowX(j%2),y=scopeY(j/2);
            boolean full=group==ALL,sel=group==selected,over=hover(x,y,514,83);
            frame(g,x,y,514,83,sel?GOLD:over?MUTE:0xff4b6583,sel?0xff174b4b:over?0xff30445c:0xff19273f);
            if(full)tex(g,"item/greater_oblivion",x+15,y+10,64,64);
            else if(group==3)icon(g,41,x+47,y+41,64);
            else{
                int id=group>=SCHOOL?40+(group-SCHOOL)*6:group>=140?group:switch(group){
                    case 0->0;case 1->9;case 2->28;case 3->40;case 4->76;case 6->91;case 7->106;default->159;};
                icon(g,id,x+47,y+41,64);
            }
            txt(g,targetTitle(group),x+95,y+17,2.49f,PAPER,320);
            txt(g,full?"Полный сброс":group>=SCHOOL?"Школа":group>=140?"Специализация":"Ветка",x+95,y+48,1.93f,MUTE,332);
            mid(g,""+invested(levels,group),x+460,y+30,2.75f,GOLD,79);
        }
        if(groups.size()>10){
            txt(g,"Листайте колёсиком",49,787+b.extra(),2.05f,MUTE,330);
            mid(g,(offset+1)+"–"+Math.min(groups.size(),offset+10)+" / "+groups.size(),466,788+b.extra(),2.07f,PAPER,178);
            mid(g,"‹     ›",632,782+b.extra(),3.27f,GOLD,128);
        }
    }
    void preview(GuiGraphics g){
        var reset=SeasonPlan.plan(levels,selected,null);int delta=b.extra();
        if(reset==null){
            boolean recent=time()-toast<4200;
            title(g,recent?"Очки возвращены":selected==ALL?"Нет изученных навыков":"Как вернуть очки");
            if(recent)mid(g,"Свободно   "+a[FREE],1405,223,2.95f,TEAL,435);
            int y=recent?285:213;
            y=lines(g,"Малый свиток сбрасывает одну ветку, школу или специализацию. Великий сбрасывает все навыки.",1179,y,2.28f,INK,454,31)+26;
            y=lines(g,"Зависимые ранги тоже вернут очки. Прочитанные книги останутся у вас.",1179,y,2.28f,INK,454,31)+26;
            rule(g,y);y+=27;
            y=lines(g,"Используйте вне боя. Перерыв между сбросами — 12 реальных часов для обоих свитков.",1179,y,2.16f,LABEL,454,29)+26;
            lines(g,"За победу над всеми четырьмя боссами вы получите один великий свиток.",1179,y,2.16f,TEAL,454,29);
            return;
        }
        title(g,targetTitle(selected));
        boolean verified=a[CHOICE]==selected&&a[NONCE]!=0;
        int refund=verified?a[REFUND]:reset.refund();
        mid(g,"Возврат   +"+refund,1406,213,3.26f,TEAL,440);
        check(g,279,"Навыков затронуто",""+reset.nodes(),true);
        check(g,321,"Из них зависимых",""+reset.dependent(),false);
        check(g,363,"Ячеек освободится",verified?""+a[BINDINGS]:"…",false);
        rule(g,408);
        var list=lost();details=Math.clamp(details,0,Math.max(0,list.size()-6));
        for(int j=0;j<6&&details+j<list.size();j++){
            int i=list.get(details+j),y=429+j*42;
            icon(g,i,1198,y+13,36);
            txt(g,SeasonRates.get(i).name(),1226,y+4,2.09f,match(SeasonRates.get(i),selected)?INK:0xff904322,312);
            mid(g,levels[i]+" → "+reset.after()[i],1591,y+4,2.07f,LABEL,94);
        }
        if(list.size()>6)mid(g,(details+1)+"–"+(details+6)+" / "+list.size()+"  ·  Листайте колёсиком",1405,687,1.9f,LABEL,434);
        rule(g,726+delta);
        int reason=verified?a[ALLOWED]:7;
        String note=switch(reason){
            case 1->"Требуется режим выживания.";
            case 2->"Закончите бой и подождите 15 секунд.";
            case 3->"До следующего сброса "+duration(a[COOL]);
            case 4->"Нужен "+(selected==ALL?"великий":"малый")+" свиток забвения.";
            case 5->"Сначала заберите вещи из сумки алхимика.";
            case 6->"Вложений для возврата нет.";
            case 7->"Обновите расчёт.";
            default->"Будет потрачен "+(selected==ALL?"великий":"малый")+" свиток. Книги сохранятся.";
        };
        lines(g,note,1179,750+delta,2.21f,reason==0?TEAL:0xff913c28,453,29);
        int y=835+delta;
        boolean armed=reason==0||reason==7;
        frame(g,1171,y,470,79,0xff784823,armed?hover(1171,y,470,79)?0xff256756:0xff15453d:0xff43394a);
        mid(g,waiting?"Проверка…":reason==7?"Обновить расчёт":reason>0?"Сброс недоступен":"Забыть и вернуть "+refund,1406,y+27,2.5f,armed?PAPER:0xffdfd0c0,421);
    }
    void draw(GuiGraphics g,int x,int y,long now){
        hoverX=x;hoverY=y;int h=941+b.extra();
        g.fill(0,0,W,h,0xff111b31);b.panelMap(g,0);white();
        g.fillGradient(0,80,1140,h,0xc80b1629,0xc918223b);
        g.fill(0,0,W,80,0xff20243a);g.fill(0,76,W,80,0xffcd9854);g.fill(0,73,W,75,0xffffd383);
        mid(g,"Сезонный путь",869,25,3.18f,GOLD,550);
        mid(g,"‹  К навыкам",1478,26,2.65f,hover(1210,0,462,77)?MINT:PAPER,330);
        gem(g,66,39,14,GOLD);gem(g,66,39,7,0xff28334b);
        b.paper(g,"paper");
        g.pose().pushPose();g.pose().translate(0,9*(1-ease((now-opened)/210.0)),0);
        if(mode==1)sources(g);else scrolls(g);
        footer(g);g.pose().popPose();
        g.pose().pushPose();g.pose().translate(0,9*(1-ease((now-turn)/185.0)),0);
        if(mode==1)checklist(g,section);else preview(g);
        g.pose().popPose();white();
    }
}
