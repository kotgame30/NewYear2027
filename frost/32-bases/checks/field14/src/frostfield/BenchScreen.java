package frostfield;

import com.mojang.blaze3d.platform.InputConstants;
import frostbases.EquipmentSeries;
import frostbases.client.Handbook;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import static frostfield.Exercises.Path;
import static frostfield.Stops.*;

/** The switchboard is intentionally a pause screen. Nothing shoots at a
 * player reading a card or choosing a route. No global keyboard hooks. */
public final class BenchScreen extends Screen {
    private static final int INK=0xff16292d,DARK=0xff0f2022,TINT=0xff274045,TEAL=0xff367469,
        TEXT=0xfff9f0d7,PAPER=0xffe6debf,ORD=0xffb3c9c3,GOLD=0xffffc65a,RIM=0xffaf804b,
        RED=0xff874232,BLUE=0xff495d72;
    private static final int[] COLOURS={0,0xff376957,0xff865020,0xff6a4679};
    private static final String[] NAMES={"","НИИ «Мороз»","Грю","Фуфелшмертц"};
    private record Hit(int x,int y,int w,int h,String id,Runnable action){
        boolean has(double u,double v){return u>=x && v>=y && u<x+w && v<y+h;}
    }
    private final List<Hit> hits=new ArrayList<>();
    private GuiGraphics g;
    private int mx,my,w,h,l,t,body,x,usable,foot,scaleW,scaleH;
    private float scale=1;
    private Stop selected;
    private Path route;
    private int style;
    private boolean guest,armour;
    private String tip="";
    public BenchScreen(){this(lookup(VISIT,Exercises.read().key()),Exercises.read().series());}
    BenchScreen(Stop row,int series){
        super(Component.literal("Полигон · Попробовать в деле"));
        var live=Exercises.read();
        selected=row==null?lookup(VISIT,"alarm"):row;
        if(Exercises.EMERGENCY)selected=lookup(VISIT,"seal");
        style=Math.clamp(series,1,3);
        boolean same=live.active() && selected.key().equals(live.key());
        route=same?live.route():Path.LOOK;
        guest=same?live.guest():Exercises.proposed(selected.key());
        armour=same && live.armour();
    }
    @Override public boolean isPauseScreen(){return true;}
    @Override protected void init(){
        TestField.entered();
        scale=Math.min(1,Math.min(width/438f,height/304f));
        scaleW=(int)Math.floor(width/scale);scaleH=(int)Math.floor(height/scale);
        w=Math.min(scaleW-6,575);h=Math.min(scaleH-6,355);
        l=(scaleW-w)/2;t=(scaleH-h)/2;
        body=t+65;foot=t+h-42;
        x=l+Math.min(149,w/4)+9;usable=l+w-9-x;
    }
    private void rect(int a,int b,int c,int d,int hue){g.fill(a,b,a+c,b+d,hue);}
    private void txt(int a,int b,String value,int color){g.drawString(font,value,a,b,color,false);}
    private void mid(int a,int b,int width,String s,int color){
        FieldFace.line(g,font,a+3,b,width-6,s,color,true);
    }
    private void action(int a,int b,int width,int height,String id,String name,int fill,String hint,Runnable fn){
        var hit=new Hit(a,b,width,height,id,fn);
        hits.add(hit);
        boolean hot=hit.has(mx,my);
        if(fill==PAPER)FieldFace.paper(g,a,b,width,height,false,hot);
        else FieldFace.cap(g,a,b,width,height,fill,hot || fill==GOLD);
        int color=hot || fill==GOLD || fill==PAPER?INK:TEXT;
        mid(a,b+(height-8)/2,width,name,color);
        if(hot && font.width(name)>width-3)tip=name+(hint==null?"":" · "+hint);
        else if(hot && hint!=null && !hint.isBlank())tip=hint;
    }
    private void pick(Stop s){
        var live=Exercises.read();
        selected=s;route=Path.LOOK;
        guest=live.active() && (Exercises.linked(live.key(),s.key()) || s.key().equals(live.key()) && !Exercises.gun(s.key()) && !Exercises.first(s.key()))
            ?live.guest():Exercises.proposed(s.key());
        armour=false;
        if(s.key().equals("alarm"))style=2;
    }
    private boolean anotherView(){
        var v=Exercises.read();
        return v.active() && style==v.series() && guest==v.guest() && Exercises.linked(v.key(),selected.key());
    }
    private void launch(boolean repeat){launch(repeat,false);}
    private void launch(boolean repeat,boolean reset){
        if(!FieldTravel.available(minecraft))return;
        onClose();
        if(!repeat && !reset && anotherView())Exercises.moveAlong(selected,style,guest);
        else Exercises.select(selected,style,guest,route,armour,repeat);
    }
    private int views(int top){
        var rows=choices().stream().filter(s->Exercises.linked(s.key(),selected.key())).toList();
        if(rows.isEmpty())return top;
        int n=(usable+2)/rows.size();
        for(int i=0;i<rows.size();i++){
            var row=rows.get(i);
            String where=switch(row.key()){
                case "fill"->"К затвору"; case "side"->"К двери";
                case "fan"->"К рычагу"; case "chamber"->"К камере";
                case "ductrun"->"К трубе"; case "fog"->"К дыму";
                case "handle"->"К динамо"; case "press"->"К прессу";
                case "gate"->"К затвору"; case "hidden"->"К тайнику";
                case "joinery"->"К обшивке"; case "locks"->"К замку";
                case "doorbell"->"К звонку"; case "solder"->"К паяльнику";
                default->"К резаку";
            };
            var v=Exercises.read();
            boolean same=v.active() && Exercises.linked(v.key(),row.key()) && v.guest()==guest && v.series()==style;
            action(x+n*i,top,n-2,18,"view"+row.key(),where,TEAL,
                same?"Сменить точку обзора. Оборудование продолжит работать, а предметы останутся при тебе.":
                v.active() && v.key().equals(row.key()) && v.guest()==guest && v.series()==style?"Вернуться к текущей схеме.":"Открыть схему «"+row.title()+"».",()->{
                    if(v.active() && v.key().equals(row.key()) && v.guest()==guest && v.series()==style){onClose();return;}
                    selected=row;route=Path.LOOK;armour=false;launch(false);
                });
        }
        return top+21;
    }
    private void route(Path v){
        route=v;
        guest=switch(v){
            case WALK,PILLARS,WET,PASS,BRIDGE->true;
            default->false;
        };
    }
    private void open(int page,Stop row){minecraft.setScreen(new FieldScreen(page,row));}
    private Stop device(){
        String key=selected.key();
        if(Exercises.gun(key))return lookup(CATALOGUE,key.substring(4));
        String primary=switch(key){
            case "base"->"core";case "secure"->"vault";case "alarm","near_horn"->"horn";
            case "fan"->"duct";case "chamber"->"grille";case "fill","side"->"sluice";
            case "screen"->"viewer";case "press"->"inlet";case "handle"->"crank";case "joinery"->"lock";
            default->"";
        };
        if(!primary.isEmpty())return lookup(CATALOGUE,primary);
        for(var r:ALL)if(r.exhibit() && selected.equals(example(r)))return r;
        return null;
    }
    private void nav(){
        int a=l+7,b=t+6;
        rect(a,b,24,16,GOLD);mid(a,b+4,24,"15",INK);
        txt(a+31,b+4,"ПОЛИГОН",TEXT);
        var live=Exercises.read();
        var intro=live.active()?"Сейчас · "+lookup(VISIT,live.key()).title():"Осмотр моделей";
        mid(l+91,b+4,w-188,intro,ORD);
        action(l+w-86,b,56,16,"tools","Помощь",TINT,"Полёт, отдых и управление полигоном",()->open(TOOLS,null));
        action(l+w-28,b,20,16,"exit","×",RED,"Закрыть F6",this::onClose);
        int n=(w-14)/4;
        String[] tabs={"Попробовать в деле","Сравнить модели","Фонотека","Сценки"};
        for(int i=0;i<4;i++){
            int id=i;
            action(a+i*n,t+25,n-2,18,"tab"+i,tabs[i],i==0?TEAL:TINT,"",()->{
                if(id==1)open(CATALOGUE,device());
                if(id==2)open(AUDIO,null);
                if(id==3)minecraft.setScreen(new BoothScreen());
            });
        }
        rect(a,t+41,n-2,2,GOLD);
        String[] fast={"Тревога","Турели","Вентиляция","Все схемы"};
        for(int i=0;i<4;i++){
            int action=i;
            action(a+i*n,t+45,n-2,17,"quick"+i,fast[i],i==0?0xff864730:BLUE,"",()->{
                if(action==3){open(VISIT,selected);return;}
                pick(lookup(VISIT,action==0?"alarm":action==1?"gun_torchjet":"fan"));
                if(action==1)route(Path.PASS);
            });
        }
    }
    private void sidebar(){
        int a=l+7,c=x-a-5;
        var groups=groups(VISIT);
        int count=groups.size();
        for(int i=0;i<count;i++){
            int top=body+(foot-body)*i/count;
            int bot=body+(foot-body)*(i+1)/count;
            String label=groups.get(i);
            boolean on=label.equals(selected.group());
            var row=ALL.stream().filter(r->r.section()==VISIT && r.group().equals(label)).findFirst().orElseThrow();
            action(a,top,c,bot-top-2,"group"+i,label,on?TEAL:TINT,"",()->pick(row));
            if(on)rect(a,top,3,bot-top-2,GOLD);
        }
    }
    private void next(int d){
        var a=choices();
        pick(a.get(Math.floorMod(a.indexOf(selected)+d,a.size())));
    }
    private List<Stop> choices(){
        return ALL.stream().filter(r->r.section()==VISIT && r.group().equals(selected.group())).toList();
    }
    private void laneShortcuts(int b){
        int n=(usable+2)/3;
        for(int i=0;i<3;i++){
            int choice=i;
            var id=i==0?"gun_torchjet":i==1?"gun_railgun":"gun_lancer";
            var title=i==0?"Тамбур":i==1?"Мост":"Заслон";
            var note=i==0?"Вход за углом. От огня можно укрыться за косяком или зайти в воду.":
                i==1?"Дальний выстрел. Пустим мишень по оси моста. Можно пройти самому за опорами.":
                      "Обычная турель. Мишень пересечёт сектор перед рычагом.";
            action(x+n*i,b,n-2,17,"lane"+i,title,selected.key().equals(id)?TEAL:BLUE,note,()->{
                boolean was=armour;
                pick(lookup(VISIT,id));armour=was;
                route(choice==0?Path.PASS:choice==1?Path.RUN_BRIDGE:Path.CROSS);
            });
        }
    }
    private void titleCard(){
        int b=body;var choices=choices();
        int at=choices.indexOf(selected);
        rect(x,b,usable,22,PAPER);
        var icon=device();
        if(icon!=null)g.renderItem(FieldScreen.icon(icon,style),x+4,b+3);
        var name=selected.title();
        FieldFace.line(g,font,x+23,b+7,usable-97,name,INK,false);
        int end=x+usable;
        mid(end-73,b+7,27,(at+1)+"/"+choices.size(),INK);
        action(end-45,b,21,22,"prev","‹",TINT,"Предыдущая схема в разделе",()->next(-1));
        action(end-22,b,22,22,"next","›",TINT,"Следующая схема в разделе",()->next(1));
    }
    private void styleRow(int b){
        int n=usable/3;
        for(int i=1;i<=3;i++){
            int s=i;
            action(x+(i-1)*n,b,n-2,17,"style"+s,NAMES[s],COLOURS[s],
                "Выбери серию и нажми кнопку старта. Параметры опыта сохранятся.",()->style=s);
            if(s==style)rect(x+(i-1)*n,b+15,n-2,2,GOLD);
        }
        b+=19;
        int role=(usable-2)/2;
        action(x,b,role,16,"host","Хозяин",guest?TINT:TEAL,"Открывает настройки и проходит мимо охраны",()->{
            guest=false;if(Exercises.gun(selected.key()))route=Path.BEHIND;
        });
        action(x+role+2,b,usable-role-2,16,"guest","Нарушитель",guest?RED:TINT,
            "У охраны нет причин тебя пропускать. В тире можно погибнуть.",()->{
                guest=true;if(Exercises.gun(selected.key()))route=Path.WALK;
            });
    }
    private boolean voice(){
        var bank=minecraft.getSoundManager();
        var start=bank.getSoundEvent(ResourceLocation.fromNamespaceAndPath("frostbases","local_scene.alarm_start"));
        var reply=bank.getSoundEvent(ResourceLocation.fromNamespaceAndPath("frostbases","local_scene.alarm_reply"));
        return start!=null && start.getWeight()>0 && reply!=null && reply.getWeight()>0;
    }
    private void alarm(int b){
        var live=Exercises.read();
        int n=(usable-2)/2;
        action(x,b,n,17,"beam","Пройти через датчик",TEAL,"Перенестись к началу полосы в выбранной роли",()->{
            selected=lookup(VISIT,"alarm");launch(true);
        });
        action(x+n+2,b,n,17,"call","Вызвать тревогу",RED,"Пост отправит тревогу по настоящей цепи без датчика",()->{
            selected=lookup(VISIT,"near_horn");launch(true);
        });
        b+=19;
        if(live.active() && Exercises.first(live.key())){
            int v=live.guard();
            action(x,b,n,16,"horn",(v&2)!=0?"Отключить рупор":"Включить рупор",TINT,
                "Только рупор. Приёмник на поясе продолжит дежурство.",()->{onClose();Exercises.power(true);});
            action(x+n+2,b,n,16,"battery",(v&1)!=0?"Снять питание":"Подать питание",TINT,
                "Выключатель накопителя всей линии. Нажми снова для возврата.",()->{onClose();Exercises.power(false);});
        }else{
            action(x,b,usable,16,"audio","Прослушать · три сигнала",BLUE,"Записи отдельно от охраны",()->open(AUDIO,lookup(AUDIO,Exercises.skin(style).soundPath(EquipmentSeries.Signal.WATCH_ALARM))));
        }
        String report;
        var opt=minecraft.options;
        if(opt.getSoundSourceVolume(SoundSource.MASTER)<=0 || opt.getSoundSourceVolume(SoundSource.BLOCKS)<=0)report="Выключена общая громкость или звук блоков";
        else if(style==2 && !frostbases.LocalSound.enabled())report="Голоса выключены · звучит штатная сирена";
        else if(style==2 && !voice())report="Запись рупора неполная · звучит штатная сирена";
        else if(!live.active() || !Exercises.first(live.key()))report="Контур включится при входе";
        else{
            int v=live.guard();
            report=(v&1)==0?"Накопитель выключен":(v&4)==0?"Нет связи с постом":(v&64)==0?"Проверь луч и отражатель":
                "Луч "+((v&256)==0?"готов":"сработал")+" · рупор "+((v&16)==0?"выкл.":"вкл.")+" · эфир "+((v&32)==0?"выкл.":"вкл.");
        }
        mid(x,b+19,usable,report,ORD);
    }
    private void gun(int b){
        String id=selected.key();
        if(!Exercises.scored(id)){
            action(x,b,usable,17,"inspection","Осмотреть с тыла",BLUE,"",()->route(Path.BEHIND));
            action(x,b+19,usable,17,"guestRun","Проверить проход",RED,"",()->route(Path.WALK));
            return;
        }
        var paths=new ArrayList<>(List.of(Path.CROSS,Path.ADVANCE,Path.BEHIND,Path.WALK,Path.PILLARS));
        if(id.equals("gun_railgun")){paths.add(Path.RUN_BRIDGE);paths.add(Path.BRIDGE);}
        if(id.equals("gun_torchjet")){paths.add(Path.PASS);paths.add(Path.WET);}
        paths.add(Path.LOOK);
        int n=usable/4;
        for(int i=0;i<paths.size();i++){
            var path=paths.get(i);
            String title=switch(path){
                case LOOK->"Обзор";case CROSS->"Поперёк";case ADVANCE->"К рычагу";
                case WALK->"Сам";case PILLARS->"За опоры";case BEHIND->"Тыл";
                case PASS->"Тамбур";case WET->"Вода";case BRIDGE->"Я на мосту";case RUN_BRIDGE->"Цель · мост";
            };
            String desc=switch(path){
                case LOOK->"Безопасно за стеклом. Выбери «Поперёк» или «К рычагу» для живой цели.";
                case CROSS->"Мишень бежит поперёк сектора. После опыта открой F6 для результата.";
                case ADVANCE->"Мишень идёт прямо к рычагу на открытой линии. Ты смотришь из-за стекла.";
                case WALK->"Ты нарушитель. Доберись до рычага или обойди огневую позицию за стеклом.";
                case PILLARS->"Пройди сам с теми же дистанцией и комплектом. По пути три укрытия.";
                case BEHIND->"Тыл установки. Проверь заряд, отключение аккумулятора и обслуживание.";
                case PASS->"Попробуй уйти за косяк после щелчка клапана.";
                case WET->"Тот же проход, но перед соплом в полу вода. Войди в неё и сравни.";
                case BRIDGE->"Пройди по заснеженному мосту между опорами.";
                case RUN_BRIDGE->"Запусти мишень на мост и наблюдай за огнём с защищённой дорожки.";
            };
            action(x+i%4*n,b+i/4*17,n-2,16,"path"+path,title,route==path?TEAL:TINT,desc,()->route(path));
        }
        action(x,b+34,usable,15,"armour",armour?"Броня · полный железный комплект":"Без брони · сменить снаряжение",
            armour?BLUE:TINT,"Экипировка меняется и у мишени, и у тебя в роли нарушителя",()->armour=!armour);
    }
    private void note(String text,int b,int end){
        var lines=font.split(Component.literal(text),usable-13);
        int limit=Math.max(1,(end-b-4)/10);
        rect(x,b,usable,end-b-1,DARK);
        for(int i=0;i<Math.min(lines.size(),limit);i++)
            g.drawString(font,lines.get(i),x+6,b+4+i*10,i==0 && !tip.isBlank()?GOLD:TEXT,false);
        if(lines.size()>limit && mx>=x && mx<x+usable && my>=b && my<end)
            g.renderComponentTooltip(font,List.of(Component.literal(selected.title()),Component.literal(text)),mx,my);
    }
    private void controls(){
        int y=foot;int a=l+7;int n=(w-14)/4;
        var live=Exercises.read();
        boolean playing=live.active() && selected.key().equals(live.key());
        action(a,y,n-2,20,"start",anotherView()?"Перейти":"Начать",GOLD,anotherView()?"Сменить место и сохранить состояние схемы":"Войти в выбранную схему с выбранными настройками",()->launch(false));
        action(a+n,y,n-2,20,"repeat","Повторить",TEAL,
            "Новый заход с теми же выключателями и комплектом. Бюджет сейфа сохраняется.",()->launch(true));
        action(a+2*n,y,n-2,20,"reset","Сбросить участок",RED,
            "Восстановить местную конструкцию и питание. Остальные площадки и имущество остаются на месте.",()->launch(false,true));
        action(a+3*n,y,n-2,20,"models","К модели",BLUE,"Три исполнения этого устройства в одном ряду",()->{
            var row=device();if(row!=null){onClose();FieldTravel.visit(row,0);}else open(CATALOGUE,null);
        });
        String text=live.score().isBlank() || !playing?
            "F6 · выход     ←  → · выбор схемы     Enter · начать     Колесо · листать":live.score();
        mid(a,y+27,w-14,text,ORD);
    }
    @Override public void render(GuiGraphics gg,int ax,int ay,float ticks){
        g=gg;mx=(int)(ax/scale);my=(int)(ay/scale);hits.clear();tip="";
        g.pose().pushPose();g.pose().scale(scale,scale,1);
        rect(0,0,scaleW,scaleH,0x99061118);rect(l+3,t+4,w,h,0xaa090f11);
        FieldFace.frame(g,l,t,w,h);
        nav();sidebar();titleCard();styleRow(body+25);
        int at=body+64;
        if(Exercises.first(selected.key()) && !selected.key().equals("screen")){alarm(at);at+=50;}
        else if(Exercises.gun(selected.key())){laneShortcuts(at);gun(at+19);at+=70;}
        else{
            at=views(at);
            var row=device();
            if(row!=null){
                action(x,at,usable,18,"book","Руководство · "+row.title(),BLUE,"Читать в полевом справочнике",()->Handbook.open(row.key()));
                at+=21;
            }
        }
        controls();
        String text=tip.isBlank()?selected.note():tip;
        if(tip.isBlank() && Exercises.gun(selected.key()) && (route==Path.RUN_BRIDGE || route==Path.PASS || route==Path.WET))
            text=route==Path.RUN_BRIDGE?"Нажми «Начать». Мишень побежит по мосту. Чтобы пройти за опорами самому, выбери «Я на мосту».":
                route==Path.WET?"Зайди в воду за проёмом. В мокром приямке пламя гаснет.":"Нажми «Начать». Кнопка слева подаст воду в канавку сразу за проёмом. При щелчке клапана отступи за косяк или спустись в воду.";
        note(text,at,foot-2);
        g.pose().popPose();
    }
    @Override public void tick(){if(!FieldTravel.available(minecraft))onClose();}
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0)for(var hit:hits)if(hit.has(x/scale,y/scale)){hit.action.run();return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double down){
        if(down!=0)next(down<0?1:-1);return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(TestField.OPEN.matches(key,scan) || key==InputConstants.KEY_ESCAPE){onClose();return true;}
        if(key==InputConstants.KEY_LEFT || key==InputConstants.KEY_RIGHT){next(key==InputConstants.KEY_RIGHT?1:-1);return true;}
        if(key==InputConstants.KEY_RETURN){launch(false);return true;}
        return super.keyPressed(key,scan,mods);
    }
    public boolean choose(String id){
        if(!Boolean.getBoolean("frostbases.clientCheck"))return false;
        for(var hit:hits)if(hit.id.equals(id)){hit.action.run();return true;}
        return false;
    }
}
