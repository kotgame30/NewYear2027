package frostfield;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** The index is produced with the private resource pack. No file browser,
 * local path, language or file name ever reaches the integrated server. */
public final class ReplyShelf extends Screen {
    private static final int PAPER=0xFFEEE5CC, INK=0xFF172E32, TRIM=0xFFC68745, GOLD=0xFFFFC765,
        TEXT=0xFFFFF3D0, TEAL=0xFF287365, DARK=0xFF0F2124, COAT=0xFF2C4748, DIM=0xFFBAD5CC;
    private static final ResourceLocation INDEX=ResourceLocation.fromNamespaceAndPath("frostbases","voice_index/field15.json");
    private record Take(ResourceLocation event,String name,int weight){}
    private record Entry(String key,String label,boolean enabled,int chance,int offset,int cooldown,float gain,boolean manual,boolean first,List<Take> clips){}
    private record Hit(int x,int y,int w,int h,String id,Runnable fn){
        boolean has(double u,double v){return u>=x && u<x+w && v>=y && v<y+h;}
    }
    private final List<Hit> targets=new ArrayList<>();
    private final List<Entry> groups=new ArrayList<>(),all=new ArrayList<>();
    private static final String[] TABS={"У стенда","Все","Грю","Фуфел","НИИ","Архив"};
    private String current="",stand="",preferred="";
    private boolean route;
    private int tab=-1;
    private final Screen parent;
    private int index,page,chosen=-1,age,first,left,top,w,h,mx,my;
    private static final int ROWS=8, COUNT=5;
    private String note="",tip="";
    private SoundInstance sample;
    private float scale=1;
    private GuiGraphics g;
    private Object source;
    public ReplyShelf(){this(new FieldScreen(Stops.AUDIO,null));}
    public ReplyShelf(Screen parent){
        super(Component.literal("Фонотека · Реплики"));
        this.parent=parent;
    }
    private void read(){
        source=minecraft.getResourceManager();
        groups.clear();all.clear();index=page=first=0;chosen=-1;note="";
        var file=minecraft.getResourceManager().getResource(INDEX);
        if(file.isEmpty())return;
        try(var in=file.get().openAsReader()){
            for(var item:JsonParser.parseReader(in).getAsJsonObject().entrySet()){
                if(all.size()>=512)break;
                var a=item.getValue().getAsJsonObject();
                List<Take> takes=new ArrayList<>();
                for(var value:a.getAsJsonArray("takes")){
                    if(takes.size()>=64)break;
                    JsonObject t=value.getAsJsonObject();
                    var key=t.get("event").getAsString();
                    if(!key.matches("voice\\.[a-z_0-9]+"))continue;
                    takes.add(new Take(ResourceLocation.fromNamespaceAndPath("frostbases",key),
                        t.get("name").getAsString(), Math.clamp(t.get("weight").getAsInt(),1,100)));
                }
                all.add(new Entry(item.getKey(),a.get("label").getAsString(),a.get("enabled").getAsBoolean(),
                    Math.round(a.get("chance").getAsFloat()*100),a.get("offset").getAsInt(),
                    a.get("cooldown").getAsInt(),Math.clamp(a.get("gain").getAsFloat(),0f,1f),
                    a.has("manual") && a.get("manual").getAsBoolean(),
                    a.has("first") && a.get("first").getAsBoolean(),List.copyOf(takes)));
            }
            var state=Street.view();
            current=stand=preferred="";route=false;
            if(state!=null && state.current()>=0){
                var bay=Street.ALL.get(state.current());
                route=bay.tour();stand=bay.number();current=bay.key();
                preferred=switch(state.finishes()[bay.id()]){
                    case 2->"despicable/";case 3->"phineas/";default->"standard/";
                };
                if(current.startsWith("compare_"))current=current.substring(8);
                if(current.equals("dummy"))current="ratchet";
            }
            show(tab<0?(current.isEmpty()?1:0):tab);
        }catch(Exception e){groups.clear();all.clear();note="Не удалось прочитать список. Обнови набор и открой фонотеку заново.";}
    }
    private boolean matches(Entry row,int filter){
        return switch(filter){
            case 0 -> !current.isEmpty() && (row.key().contains("/"+current+"/") ||
                current.equals("horn") && row.label().contains("/Охрана/") ||
                route && current.equals("fabricator") && row.key().contains("/crank/rest") ||
                route && current.equals("viewer") && row.key().contains("/generator/boom") ||
                current.equals("works") && (row.key().contains("/patrol/") || row.key().contains("/blower/") || row.key().contains("/generator/dry")));
            case 1 -> true;
            case 5 -> row.manual() && !row.label().contains("/Охрана/");
            default -> row.label().startsWith(TABS[filter]+"/");
        };
    }
    private void show(int category){
        stop();note="";chosen=-1;page=first=index=0;
        groups.clear();tab=category;
        for(var row:all)if(matches(row,category))groups.add(row);
        if(category==0)groups.sort(java.util.Comparator.comparingInt(row->row.key().startsWith(preferred)?0:1));
        if(groups.isEmpty() && category!=1){
            tab=1;groups.addAll(all);
            note=category==0?"У этой установки нет отдельных реплик. Открыта вся фонотека.":"Раздел пуст. Открыта вся фонотека.";
        }
    }
    @Override public boolean isPauseScreen(){return true;}
    @Override protected void init(){
        TestField.entered();
        scale=Math.min(1,Math.min(width/464f,height/295f));
        int sw=(int)(width/scale),sh=(int)(height/scale);
        w=Math.min(sw-8,574);h=Math.min(sh-8,338);left=(sw-w)/2;top=(sh-h)/2;
        read();
    }
    private void stop(){if(sample!=null)minecraft.getSoundManager().stop(sample);sample=null;}
    private void chooseGroup(int i){
        stop();note="";chosen=-1;page=0;index=Math.floorMod(i,groups.size());
        first=index/ROWS*ROWS;
    }
    private void listen(int n){
        stop();note="";var group=groups.get(index);
        if(n<0 || n>=group.clips().size())return;
        chosen=n;page=n/COUNT;
        var cue=group.clips().get(n).event();
        var sounds=minecraft.getSoundManager();
        var weight=sounds.getSoundEvent(cue);
        if(weight==null || weight.getWeight()<=0){note="Игра не видит запись. Обнови набор ресурсов.";return;}
        if(minecraft.options.getSoundSourceVolume(SoundSource.MASTER)<=0){note="Общая громкость выключена.";return;}
        sample=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(cue),1,Math.max(.15f,group.gain()));
        age=0;sounds.play(sample);
    }
    @Override public void tick(){
        if(!FieldTravel.available(minecraft)){minecraft.setScreen(null);return;}
        if(source!=minecraft.getResourceManager()){stop();read();}
        if(sample!=null && ++age>6 && !minecraft.getSoundManager().isActive(sample))stop();
    }
    @Override public void removed(){stop();super.removed();}
    @Override public void onClose(){minecraft.setScreen(parent);}
    private void rect(int a,int b,int x,int y,int color){g.fill(a,b,a+x,b+y,color);}
    private void txt(int a,int b,String s,int color){g.drawString(font,s,a,b,color,false);}
    private void mid(int a,int b,int width,String s,int color){
        FieldFace.line(g,font,a+4,b,width-8,s,color,true);
    }
    private void button(int a,int b,int wide,int high,String key,String text,int color,String desc,Runnable fn){
        var hit=new Hit(a,b,wide,high,key,fn);targets.add(hit);
        boolean hot=hit.has(mx,my);
        if(color==PAPER)FieldFace.paper(g,a,b,wide,high,false,hot);
        else FieldFace.cap(g,a,b,wide,high,color,hot || color==GOLD);
        mid(a,b+(high-8)/2,wide,text,hot || color==PAPER || color==GOLD?INK:TEXT);
        if(hot)tip=desc;
    }
    private void lines(int a,int b,int width,String s,int color){
        int i=0;
        for(var row:font.split(Component.literal(s),width)){
            g.drawString(font,row,a,b+10*i,color,false);
            if(++i==3)break;
        }
    }
    private void turn(int d){
        if(groups.isEmpty())return;
        chooseGroup(Math.floorMod(first/ROWS+d,(groups.size()+ROWS-1)/ROWS)*ROWS);
    }
    private void flip(int d){
        stop();note="";int n=(groups.get(index).clips().size()+COUNT-1)/COUNT;
        if(n>0)page=Math.floorMod(page+d,n);
    }
    private static String time(int ticks){return java.math.BigDecimal.valueOf(ticks*5L,2).stripTrailingZeros().toPlainString().replace('.',',') + " с";}
    private void body(){
        int a=left+8,b=top+53,end=top+h-43,side=w/3+9;
        int cell=(w-14)/TABS.length;
        for(int i=0;i<TABS.length;i++){
            int t=i;
            button(a+i*cell,top+31,cell-2,18,"tab"+t,TABS[t],t==tab?GOLD:COAT,
                t==0?"Реплики ближайшего стенда":t==5?"Дубли для ручного прослушивания":"Показать раздел «"+TABS[t]+"»",()->show(t));
        }
        int x=a+side+5,room=left+w-8-x;
        int dy=(end-b-24)/ROWS;
        for(int i=0;i<ROWS && i+first<groups.size();i++){
            int n=first+i;var item=groups.get(n);String label=item.label();
            String s=label.substring(label.indexOf('/')+1).replace("/"," · ");
            button(a,b+i*dy,side-22,dy-1,"group"+i,s,n==index?TEAL:COAT,
                label.replace("/","  ›  "),()->chooseGroup(n));
            rect(a+side-22,b+i*dy,22,dy-1,item.clips().isEmpty()?DARK:0xFF805734);
            mid(a+side-22,b+i*dy+(dy-8)/2,22,""+item.clips().size(),TEXT);
            if(index==n)rect(a,b+i*dy,2,dy-1,GOLD);
        }
        button(a,end-22,22,19,"prev","‹",COAT,"Предыдущие действия",()->turn(-1));
        mid(a+23,end-16,side-46,(first+1)+"–"+Math.min(groups.size(),first+ROWS)+" из "+groups.size(),DIM);
        button(a+side-22,end-22,22,19,"next","›",COAT,"Следующие действия",()->turn(1));
        var row=groups.get(index);
        FieldFace.paper(g,x,b,room,20,false,false);
        mid(x,b+6,room,row.label().replace("/","  ›  "),INK);
        int n=row.clips().size();
        if(n==0){
            String expl=row.enabled()?"Пока нет дублей. Положи короткие звуки в папку этого действия в разделе «Реплики» и запусти «Обновить реплики.cmd».":"Действие отключено в файле настроек реплик.";
            lines(x+9,b+37,room-18,expl,TEXT);
            lines(x+9,b+80,room-18,row.label().replace("/","  ›  "),GOLD);
            lines(x+9,b+122,room-18,"Обычные звуки механизма по-прежнему работают.",DIM);return;
        }
        String params=row.manual()?(row.label().contains("/Охрана/")?"Обе части тревоги   ·   запуск через луч в 81":"Выбирай запись вручную. Прибор от этого не сработает."):
            row.key().endsWith("/burst")?"Один крик за бой   ·   после второго выстрела":
                    row.chance()==100?"По действию   ·   перерыв "+time(row.cooldown()):
                    (row.first()?"При знакомстве, дальше ":"Шанс ")+row.chance()+"%   ·   "+time(row.cooldown());
                if(tab==0 && !preferred.isEmpty() && !row.manual() && !row.key().startsWith(preferred))
                    params="Другая серия   ·   смени оформление у входа";
        mid(x,b+27,room,params,DIM);
        int step=(end-b-64)/COUNT;
        for(int i=0;i<COUNT && i+page*COUNT<n;i++){
            int k=i+page*COUNT;var take=row.clips().get(k);
            int y=b+41+i*step;
            String name=(sample!=null && chosen==k?"♪  ":"▶  ")+(k+1)+".  "+take.name();
            button(x,y,n==1?room:room-28,step-1,"clip"+i,name,k==chosen?GOLD:PAPER,n==1?situate(row):take.name()+"   ·   Вес "+take.weight(),()->listen(k));
                    if(n==1)continue;
            rect(x+room-28,y,28,step-1,0xFF714B32);
            mid(x+room-28,y+(step-8)/2,28,"×"+take.weight(),TEXT);
        }
        int width=(room-48)/2;
        button(x,end-22,22,19,"left","‹",COAT,"Предыдущие записи",()->flip(-1));
        button(x+24,end-22,width-1,19,"again","Ещё раз",TEAL,"Услышишь тот же дубль без ожидания.",()->listen(chosen<0?page*COUNT:chosen));
        button(x+25+width,end-22,width-2,19,"halt","Стоп",0xFF884332,"Остановить прослушивание",()->{stop();note="";});
        button(x+room-22,end-22,22,19,"right","›",COAT,"Следующие записи",()->flip(1));
    }
    private String situate(Entry row){
        if(row.label().contains("/Охрана/"))return "На 81 выбери роль нарушителя красной кнопкой и пересеки луч. Дождись второго голоса. Нажми «Отбой» у ворот.";
        if(row.manual())return "Эти дубли слушают здесь вручную. Нажми на запись для запуска. Стрелки под ней перелистывают список.";
        String action=row.key().substring(row.key().lastIndexOf('/')+1);
        return switch(action){
            case "burst"->"Останься у ворот 29 или 82 и нажми «Очередь». После второго выстрела услышишь стрелка. Нажми «Укрытие» и сравни.";
            case "need_one","thanks"->"На 87 нажми пустой рукой на выходной лоток паяльника. Дай работнику договорить и нажми «Подать детали». Золото в пятой ячейке.";
            case "rest"->"На 87 удерживай ПКМ на рукояти динамо три секунды и отпусти. Короткого щелчка работнику мало.";
            case "boom"->"На 88 нажми на красную кнопку под колпачком генератора. Это безвредный розыгрыш.";
            case "paper","sheet","again"->"На 88 подожди, пока появится изображение с камеры, и нажми «Снимок». Дай выйти листу. Повтори на последнем листе.";
            case "loaded"->"У экрана 88 выбери камеру синего стеллажа и нажми «Автокадр». В пустой лоток попадёт один лист. Запас бумаги у генератора.";
                case "loading","assembled"->"На 87 подай последний компонент. Загрузка слышна при подаче деталей. Окончание работы видно по готовой плате в лотке.";
                case "dry"->"Попробуй запустить генератор с пустой топкой. У работающей машины добровольная остановка такого ответа не даёт.";
                case "fed"->"Сними турель с охраны. Подойди с тыла и добавь подходящие заряды в правый лоток.";
                case "overheat"->"Дай «Трещотке» пострелять. Слышно, как после нагрева оружие стравливает жар. Один поворот ствола для этого не годится.";
                case "received"->"Заряди инструмент в зажиме и забери его с полным зарядом. Работник иногда провожает готовый инструмент репликой.";
                case "filling"->"Поднеси ведро воды к цистерне, в которой есть место. У полной цистерны вода останется в ведре.";
                case "wet","relief"->"Подай воду к шлюзу и открой его. Первая струя и сброс давления звучат по-разному. Пустая труба не даст всплеска.";
                case "service"->"Вытяжка напоминает о замене, когда в работающей установке изнашивается фильтр.";
                case "anim.cheer"->"Оставь накопитель на зарядке. Работник может отозваться, когда заряд полон.";
                case "changed"->"Открой пульт, выбери другое положение регулятора и подтверди. Повторный выбор того же режима ничего не меняет.";
                case "lost","found"->"Подключи датчик к посту. Если чужак перережет исправную линию, дежурный заметит обрыв. Обычное выключение его не беспокоит.";
            case "pushed","fallen","shut_in","painted","taken","struck","missed"->"Вернись на улицу и зайди на полосу как нарушитель. Реакция зависит от результата ловушки. Для новой попытки нажми «Повтор».";
            default->"Выбери дубль для прослушивания. Число справа показывает его вес при случайном выборе. Белая кнопка у входа переключает голоса на всём полигоне.";
        };
    }
    @Override public void render(GuiGraphics gg,int ax,int ay,float dt){
        g=gg;mx=(int)(ax/scale);my=(int)(ay/scale);tip="";targets.clear();
        rect(0,0,width,height,0x8B081B20);
        gg.pose().pushPose();gg.pose().scale(scale,scale,1);
        FieldFace.frame(g,left,top,w,h);
        FieldFace.speaker(g,left+9,top+6,49,21);
        FieldFace.line(g,font,left+66,top+13,w-193,tab==0 && !stand.isEmpty()?"ФОНОТЕКА   /   СТЕНД "+stand:"ФОНОТЕКА   /   РЕПЛИКИ",TEXT,false);
        button(left+w-120,top+7,83,19,"back",parent instanceof StreetScreen?"К улице":"В фонотеку",TEAL,parent instanceof StreetScreen?"К указателю стендов":"К звукам всех серий",this::onClose);
        button(left+w-35,top+7,27,19,"close","×",COAT,"Вернуться на полигон",()->minecraft.setScreen(null));
        if(groups.isEmpty())lines(left+16,top+70,w-32,"Нужен личный набор с репликами. Запусти «Обновить реплики.cmd», затем включи пакет в настройках ресурсов.",TEXT);
        else body();
        FieldFace.recess(g,left+7,top+h-42,w-14,35);
        String msg=groups.isEmpty()?"Основные сигналы, механизмы и оружие работают без личных записей. Сравнить их можно кнопкой «Звук» у ворот.":
            situate(groups.get(index));
        lines(left+12,top+h-37,w-24,!note.isEmpty()?note:!tip.isEmpty()?tip:msg,!note.isEmpty()?GOLD:DIM);
        gg.pose().popPose();
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0)for(var target:targets)if(target.has(x/scale,y/scale)){target.fn().run();return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double down){
        if(down!=0 && !groups.isEmpty()){
            int d=down<0?1:-1;
            if(x/scale<left+w/3+18)turn(d);else flip(d);
        }
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(TestField.OPEN.matches(key,scan)){minecraft.setScreen(null);return true;}
        if(!groups.isEmpty()){
            if(key==InputConstants.KEY_UP || key==InputConstants.KEY_DOWN){chooseGroup(index+(key==InputConstants.KEY_UP?-1:1));return true;}
            if(key==InputConstants.KEY_LEFT || key==InputConstants.KEY_RIGHT){flip(key==InputConstants.KEY_LEFT?-1:1);return true;}
            if(key==InputConstants.KEY_RETURN){listen(page*COUNT);return true;}
        }
        return super.keyPressed(key,scan,mods);
    }
    public boolean choose(String key){
        if(!Boolean.getBoolean("frostbases.clientCheck"))return false;
        for(var h:targets)if(h.id().equals(key))return mouseClicked((h.x()+h.w()/2.)*scale,(h.y()+h.h()/2.)*scale,0);
        return false;
    }
}
