package frostbases.client;

import frostbases.*;
import static frostbases.StationMenu.*;
import static frostbases.PowerType.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Stamped metal plate, paper service ticket and latching keys.  Fits the 320x240 GUI. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class StationScreen extends AbstractContainerScreen<StationMenu> {
    static final int PAPER=0xffffedc4, BLACK=0xff13191e, BRASS=0xffcd9254, GOOD=0xffb3efb1, HAZARD=0xffff915e;
    private final int shell,edge;
    private boolean built,choosing,routing;
    private int age, frameTick, sequence=-1;
    private net.minecraft.client.renderer.texture.DynamicTexture live;
    private net.minecraft.resources.ResourceLocation image;
    private int pixels;
    private boolean pan,stream,sheet;
    private int keys;
    private boolean controls(){
        return menu.panel.getBoolean("owner") && menu.panel.getBoolean("pivot") && !menu.panel.getBoolean("incoming");
    }
    private void release(){
        if(image!=null)minecraft.getTextureManager().release(image);
        live=null;image=null;sequence=-1;
    }
    @Override public void removed(){release();super.removed();}
    private void receive(){
        var t=menu.panel;
        if(!t.contains("rgb")){release();return;}
        if(sequence==t.getInt("seq"))return;
        int w=t.getInt("width"),h=w*9/16;
        byte[] raw=t.getByteArray("rgb");
        if(w<64 || w>128 || w%16!=0 || raw.length!=w*h*2){release();return;}
        if(live==null || pixels!=w){
            release();pixels=w;
            live=new net.minecraft.client.renderer.texture.DynamicTexture(w,h,false);
            image=minecraft.getTextureManager().register("frostbases_monitor",live);
        }
        sequence=t.getInt("seq");frameTick=age;
        upload(live,raw,w,h);
    }
    static void upload(net.minecraft.client.renderer.texture.DynamicTexture live,byte[] raw,int w,int h){
        var map=live.getPixels();
        int i=0;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int b=((raw[i++]&255)<<8)|(raw[i++]&255);
            int rgb=0xff000000|(b&31)<<19|(b>>5&63)<<10|(b>>11&31)<<3;
            map.setPixelRGBA(x,y,rgb);
        }
        live.upload();
    }
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){
        e.register(FrostBases.STATION.get(),StationScreen::new);
        e.register(FrostBases.PLANT.get(),PlantScreen::new);
        e.register(FrostBases.FITTINGS.get(),FittingScreen::new);
        e.register(FrostBases.RECEIVER.get(),ReceiverScreen::new);
        e.register(FrostBases.SUPPLY.get(),SupplyScreen::new);
        e.register(FrostBases.PRINT_MENU.get(),PrintScreen::new);
    }
    StationScreen(StationMenu m,Inventory inv,Component c) {
        super(m,inv,c);imageWidth=282;imageHeight=206;
        shell=switch(m.series){case STANDARD->0xff394a55;case DESPICABLE->0xff40556f;case PHINEAS->0xff483958;};
        edge=switch(m.series){case STANDARD->0xff8a9e9f;case DESPICABLE->0xffffc945;case PHINEAS->0xffd0b694;};
    }
    @Override public void init() {
        super.init();build();
    }
    // A selector is a local draft. Looking at the possible positions must
    // never reset a real relay, a service clock, somebody's pass or the alarm.
    private static final int LEAVE=76, APPLY=77;
    private int dial,selectedPosition=-1;
    private static final int PLATE=84,SAVE_LABEL=85,QUIT_LABEL=86,ERASE_LABEL=87,PEER=88;
    private boolean naming;
    private int nameChannel;
    private String previousName="",nextName="";
    private final String[] presets=new String[4];
    private boolean canName(){return built && !choosing && !routing && dial==0 && menu.panel.contains("plate");}
    private void labelControls(){
        entry=new net.minecraft.client.gui.components.EditBox(font,leftPos+21,topPos+56,183,18,Component.literal("Название зоны"));
        entry.setMaxLength(18);
        entry.setFilter(s->s.matches("[\\p{L}\\p{N} _.,!+?()/#=—–-]*"));
        entry.setHint(Component.literal("Например, Склад"));
        entry.setValue(nextName);
        entry.setResponder(text->nextName=text);addRenderableWidget(entry);setFocused(entry);
        key(ERASE_LABEL,207,55,54);
        for(int i=0;i<4;i++)if(!presets[i].isBlank())key(PEER+i,20+(i%2)*122,99+(i/2)*22,120);
        key(QUIT_LABEL,13,176,99);key(SAVE_LABEL,113,176,156);
    }
    private void labelCard(GuiGraphics g){
        ink(g,"ТАБЛИЧКА  /  Линия "+(nameChannel+1),17,14,230,PAPER);
        g.fill(13,34,269,170,PAPER);
        ink(g,"Название зоны",21,42,148,BLACK);
        ink(g,nextName.length()+" / 18",211,42,48,0xff78452a);
        String other=menu.type.camera()?"С датчиков":menu.type.detector()?"С камер":"";
        if(!presets[0].isBlank()){
            ink(g,other+" на этой линии",21,85,236,0xff6a3923);
        }else if(other.isEmpty()){
            ink(g,"Название видно на приборе.",21,91,236,BLACK);
            ink(g,"Оставь строку пустой для имени линии.",21,107,236,BLACK);
        }else{
            ink(g,"На линии пока нет подписанной пары.",21,94,236,BLACK);
            ink(g,"Дай имя здесь и выбери его на втором",21,111,236,BLACK);
            ink(g,"приборе.",21,122,236,BLACK);
        }
        g.fill(20,146,262,147,0x55477977);
        ink(g,other.isEmpty()?"Права и номер линии сохранятся.":"Одна зона свяжет камеру и датчик.",21,154,236,0xff6b3627);
    }
    private boolean nameAction(int id){
        if(!canName())return false;
        if(!naming){
            if(id!=PLATE)return false;
            previousName=nextName=menu.panel.getString("plate");
            nameChannel=menu.panel.getInt("dialLine");
            for(int i=0;i<4;i++)presets[i]=menu.panel.getString("match"+i);
            naming=true;build();return true;
        }
        if(id==ERASE_LABEL || id>=PEER && id<PEER+4){
            entry.setValue(id==ERASE_LABEL?"":presets[id-PEER]);setFocused(entry);
            return true;
        }
        if(id==SAVE_LABEL && !nextName.strip().equals(previousName))
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new StationMenu.Plate(
                menu.containerId,nameChannel,previousName,nextName.strip()));
        naming=false;entry=null;build();return true;
    }
    private static final int WRITE=81,POST=82,CLOSE_NOTE=83;
    private boolean composing;
    private String draftText="";
    private int revision;
    private net.minecraft.client.gui.components.EditBox entry;
    private boolean readyToPost(){
        var t=menu.panel;
        return composing && t.getBoolean("blank") && t.getInt("wait")==0 &&
            !draftText.isBlank() && (t.getBoolean("mine") || t.getInt("posted")<t.getInt("limit"));
    }
    private void noteControls(){
        key(CATEGORY,13,152,79);key(SIGN,93,152,120);key(PERIOD,214,152,55);
        if(composing){
            entry=new net.minecraft.client.gui.components.EditBox(font,leftPos+23,topPos+106,233,17,Component.literal("Текст записки"));
            entry.setMaxLength(48);
            entry.setFilter(s->s.matches("[\\p{L}\\p{N} _.,!+?()/#=—–-]*"));
            entry.setHint(Component.literal("Записка для проходящих мимо"));
            entry.setValue(draftText);
            entry.setResponder(text->draftText=text);addRenderableWidget(entry);setFocused(entry);
            key(POST,13,175,166);key(CLOSE_NOTE,180,175,89);
            return;
        }
        key(WRITE,13,175,86);key(PIN,100,175,83);key(REMOVE,184,175,85);
    }
    private void draft(GuiGraphics g){
        var t=menu.panel;
        g.fill(12,31,270,131,0xff3d2c24);
        g.fill(15,34,267,128,PAPER);
        g.fill(21,38,27,45,0xffad442e);
        g.fill(22,39,25,42,0xffe98a58);
        String who=t.getString("author");
        ink(g,t.getString("head")+" · "+(who.isBlank()?"Без подписи":who),32,38,166,0xff783b24);
        ink(g,t.getInt("minutes")+" мин",210,38,50,0xff783b24);
        for(int i=0;i<3;i++)g.fill(23,65+i*12,258,66+i*12,0xffd0b782);
        int y=55;
        for(var line:font.split(Component.literal(draftText),234)){
            g.drawString(font,line,23,y,BLACK,false);
            if((y+=12)>83)break;
        }
        ink(g,"Текст",23,95,148,0xff783b24);
        ink(g,draftText.length()+" / 48",206,95,52,0xff783b24);
        String help=!t.getBoolean("blank")?"Нужен чистый лист в рюкзаке":t.getInt("wait")>0?"Снова через "+t.getInt("wait")+" с":
            t.getBoolean("mine")?"Заменит твою записку · 1 лист":t.getInt("posted")>=t.getInt("limit")?"На доске пока нет места":"Один лист · видно у этой доски";
        ink(g,help,20,136,246,PAPER);
    }
    private int current(){
        return menu.panel.getInt(dial==SettingDial.LINE?"dialLine":dial==SettingDial.SECONDS?"dialTime":"function");
    }
    private boolean jammed(){
        return menu.type==SLUICE && menu.panel.getBoolean("flood");
    }
    private boolean select(int action){
        if(dial!=0){
            if(action==LEAVE){dial=0;build();return true;}
            if(action>=dial && action<dial+SettingDial.size(menu.type,dial)){
                selectedPosition=action-dial;return true;
            }
            return false;
        }
        if(!built || choosing || routing || jammed())return false;
        int which=switch(action){
            case MODE -> SettingDial.FUNCTION;
            case CHANNEL -> SettingDial.LINE;
            case DELAY -> SettingDial.SECONDS;
            default -> 0;
        };
        if(which==0 || SettingDial.size(menu.type,which)<2)return false;
        dial=which;selectedPosition=current();build();return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(naming){
            if(key==256){push(QUIT_LABEL);return true;}
            if(key==257 || key==335){push(SAVE_LABEL);return true;}
            if(entry!=null && entry.isFocused()){entry.keyPressed(key,scan,mods);return true;}
        }
        if(key==256 && composing){push(CLOSE_NOTE);return true;}
        if(composing && entry!=null && entry.isFocused()){
            if(key==257 || key==335){if(readyToPost())push(POST);return true;}
            entry.keyPressed(key,scan,mods);return true;
        }
        if(key==256 && dial!=0){select(LEAVE);return true;}
        return super.keyPressed(key,scan,mods);
    }
    private static boolean position(int action){
        return action>=SettingDial.FUNCTION && action<SettingDial.END;
    }
    private void positions(){
        int count=SettingDial.size(menu.type,dial);
        boolean twin=count>=5;
        int y=count>8?31:38;
        for(int i=0;i<count;i++){
            int side=twin?i%2:0,row=twin?i/2:i;
            key(dial+i,13+side*129,y+row*(count>8?21:22),twin?127:256);
        }
        key(LEAVE,13,181,96);key(APPLY,111,181,158);
    }
    private void dialPlate(GuiGraphics g){
        int count=SettingDial.size(menu.type,dial);
        boolean packed=count>8;
        int y=packed?158:129;
        String subject=dial==SettingDial.LINE?"ЛИНИЯ":dial==SettingDial.SECONDS?
            (menu.type==ESCAPE?"ВЕТКА":"ВРЕМЯ"):"РЕЖИМ";
        ink(g,subject+"   /   "+(packed?"Сейчас · "+SettingDial.label(menu.type,dial,current()):title.getString()),17,14,247,PAPER);
        g.fill(13,y,269,179,PAPER);
        if(!packed){
            g.fill(16,y+16,266,y+17,0x44477977);
            String name=dial==SettingDial.LINE?menu.panel.getString("zone"):SettingDial.label(menu.type,dial,current());
            ink(g,"Сейчас · "+name,19,y+5,241,0xff78452a);
            y+=18;
        }
        if(selectedPosition<0){
            ink(g,"Выбери положение",19,y+2,239,BLACK);return;
        }
        boolean line=dial==SettingDial.LINE;
        String note;
        if(line)note=DialNotes.lines(menu.panel,selectedPosition);
        else if(dial==SettingDial.SECONDS)note=menu.type==ESCAPE?
            "С какой ветки соседнего щитка снять ток при сбросе.":
            "Время удержания, задержки или второго шага. Зависит от режима.";
        else note=DialNotes.explain(menu.type,selectedPosition,menu.panel);
        int row=y+2;
        for(var part:font.split(Component.literal(note),243)){
            if(row+8>178)break;
            g.drawString(font,part,19,row,BLACK,false);row+=9;
        }
        String warning=line?"Смена линии отзовёт допуск прибора":
            (menu.type.guard() || menu.type==DIFFUSER)?"Смена режима снимет взвод и заказ":
            menu.type==PATROL?"Смена режима сбросит тревогу":"";
        if(!packed && !warning.isBlank() && selectedPosition!=current())
            ink(g,warning,19,168,242,0xff972d20);
    }
    void build(){
        setFocused(null);
        clearWidgets();
        built=menu.panel.getBoolean("owner");
        choosing=menu.panel.getBoolean("choose");
        routing=menu.type==PATROL && built && menu.panel.getBoolean("plan");
        if(!built || routing || choosing || jammed())dial=0;
        if(dial!=0){positions();return;}
        if(!canName())naming=false;
        if(naming){labelControls();return;}
        if(canName())key(PLATE,147,8,66);
        if(routing){
            key(ROUTE,13,175,125);key(TEST,139,175,130);return;
        }
        if(choosing){
            pan=stream=sheet=false;
            if(menu.type.guard() || menu.type==DIFFUSER)key(ASSIGN,23,106,234);
            key(CYCLE,13,163,88);key(ISSUE,102,163,98);key(BACK,201,163,68);
            return;
        }
        if(menu.type==NOTICES){noteControls();return;}
        if(menu.type==LAST_SEAL){
            if(built){key(BOUNDS,12,152,54);key(CARTRIDGE,67,152,61);key(CENSUS,129,152,48);key(ACCEPT,178,152,46);key(ABORT,225,152,45);}
            return;
        }
        if(menu.type==VIEWER){
            sheet=menu.panel.getBoolean("paper");
            pan=controls();stream=image!=null;keys=menu.panel.getInt("keys");
            key(NEXT,211,34,59);key(QUALITY,211,56,59);
            if(!pan)for(int i=0;i<keys;i++)key(CARD+i,211,78+22*i,59);
            if(!built)return;
            if(pan) {
                key(LEFT,211,78,29);key(RIGHT,241,78,29);
                key(TILT,211,100,59);key(ZOOM,211,122,59);key(DRIVE,211,144,59);
            }
            key(ON_CALL,13,145,98);
            if(sheet)key(PRINT,113,145,94);
            key(SWITCH,13,170,75);key(CHANNEL,89,170,72);key(PERMIT,162,170,108);
            return;
        }
        if(!built)return;
        if(menu.type.extension()){
            key(SWITCH,13,160,119);
            if(menu.type==CISTERN)key(PIPE,134,160,135);
            return;
        }
        if(menu.type==SLUICE){
            key(FLOOD,13,136,66);key(ROOM,80,136,65);key(LOWER,146,136,26);key(HEIGHT,173,136,26);key(PIPE,200,136,69);
            key(SWITCH,13,161,68);key(MODE,82,161,84);key(CHANNEL,167,161,49);key(PERMIT,217,161,52);
            return;
        }
        key(SWITCH,13,141,72);key(MODE,86,141,109);key(CHANNEL,196,141,73);
        if(menu.type==SEQUENCER){
            key(DELAY,13,165,73);key(RESET,87,165,76);key(PERMIT,164,165,105);return;
        }
        if(menu.type==ESCAPE){key(DELAY,13,165,129);key(PERMIT,143,165,126);return;}
        if(menu.type==DIFFUSER){
            key(SUPPLY,13,165,72);key(PUFF,86,165,61);key(TEST,148,165,52);key(PERMIT,201,165,68);return;
        }
        if(menu.type.guard()){key(SUPPLY,13,165,80);key(TEST,94,165,69);key(PERMIT,164,165,105);return;}
        if(menu.type==PATROL){
            key(ROUTE,13,165,58);key(TEST,72,165,60);key(RESET,133,165,60);key(PERMIT,194,165,75);
            return;
        }
        if(menu.type.detector() || menu.type.guard())key(TEST,13,165,73);
        if(menu.type.camera()){
            key(TILT,13,165,73);
            if(menu.type==PERISCOPE){key(DRIVE,166,108,92);key(LEFT,87,165,37);key(RIGHT,125,165,37);}
            key(PERMIT,163,165,106);return;
        }
        key(PERMIT,87,165,182);
    }
    void key(int id,int x,int y,int width){addRenderableWidget(new Lever(id,x,y,width));}
    @Override protected void containerTick(){
        super.containerTick();age++;
        if(menu.type==VIEWER)receive();
        if(composing && revision!=menu.panel.getInt("revision")){
            draftText="";composing=false;entry=null;build();
        }
        if(naming && (nameChannel!=menu.panel.getInt("dialLine") || !previousName.equals(menu.panel.getString("plate")))){
            naming=false;entry=null;build();
        }
        if(dial!=0 && jammed()){dial=0;build();}
        if(routing!=menu.panel.getBoolean("plan") || choosing!=menu.panel.getBoolean("choose") || built!=menu.panel.getBoolean("owner") || menu.type==VIEWER && (sheet!=menu.panel.getBoolean("paper") || pan!=controls() || stream!=(image!=null) || keys!=menu.panel.getInt("keys")))build();
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        super.render(g,mx,my,partial);
        if(!naming && dial==0 && !choosing && menu.type!=NOTICES && isHovering(218,10,53,16,mx,my))
            PowerScreen.units(g,font,mx,my);
    }
    private String caption(int id) {
        var t=menu.panel;
        if(id==PLATE)return "Зона";
        if(id==QUIT_LABEL)return "Назад";
        if(id==SAVE_LABEL)return nextName.isBlank()?"Без названия":"Подписать";
        if(id==ERASE_LABEL)return "Стереть";
        if(id>=PEER && id<PEER+4)return presets[id-PEER];
        if(id==LEAVE)return "Назад";
        if(id==APPLY)return selectedPosition==current()?"Без изменений":"Применить";
        if(position(id)){
            if(dial==SettingDial.LINE && id-dial==current())return menu.panel.getString("zone");
            return SettingDial.label(menu.type,dial,id-dial);
        }
        if(id>=CARD && id<CARD+4){
            String name=t.getString("card"+(id-CARD));
            return name.isBlank()?"Нет связи":name;
        }
        return switch(id){
            case ROUTE -> routing?"К журналу":"Связи";
            case PERIOD -> t.getInt("page")+"/"+t.getInt("pages")+" ›";
            case CATEGORY -> t.getString("head")+" ›";
            case SIGN -> t.getBoolean("signed")?"✓ "+t.getString("author"):"Без подписи";
            case REMOVE -> "Снять своё";
            case PIN -> "С листа";
            case POST -> t.getBoolean("mine")?"Заменить · 1 лист":"Приколоть · 1 лист";
            case CLOSE_NOTE -> "Назад";
            case WRITE -> draftText.isEmpty()?"Написать":"Черновик";
            case BOUNDS -> "Границы";
            case CARTRIDGE -> t.getBoolean("loaded")?"Извлечь":"Вставить";
            case CENSUS -> "Взвод";
            case ACCEPT -> "Пуск";
            case ABORT -> "Отбой";
            case SWITCH -> menu.type==SLUICE && t.getBoolean("pumping")?(t.getBoolean("on")?"Пауза":"Продолжить"):
                menu.type==DIFFUSER || menu.type.guard()?(t.getBoolean("on")?"Отключить":"Взвести"):t.getBoolean("on")?"Выключить":"Включить";
            case CHANNEL -> menu.type==SLUICE?"Линия":"Линия  ›";
            case MODE -> t.getString("mode")+(fixedMode()?"":" ›");
            case NEXT -> "Канал ›";
            case PRINT -> "Снять кадр";
            case ON_CALL -> t.getBoolean("incoming")?"✓ По сигналу":"По сигналу";
            case LEFT -> "‹";
            case RIGHT -> "›";
            case QUALITY -> switch(t.getInt("quality")){case 0->"Эко";case 2->"Чётко";default->"Норма";};
            case DRIVE -> switch(t.getInt("drive")){case 1->"Обход";case 2->"Входы";default->"Вручную";};
            case TILT -> "Наклон";
            case ZOOM -> "Оптика";
            case DELAY -> menu.type==ESCAPE?"Ветка · "+t.getString("cut"):"Время "+t.getInt("range")+" с";
            case RESET -> menu.type==SEQUENCER?"Сброс":"Принять";
            case FLOOD -> t.getBoolean("survey")?"Отмена":t.getBoolean("drain")?"Уходит…":t.getBoolean("flood")?"Осушить":"Затопить";
            case ROOM -> t.getBoolean("refill")?"Долить":"Замер";
            case HEIGHT -> "+";
            case LOWER -> "−";
            case SUPPLY -> menu.type==DIFFUSER?"Заправка":"Магазин";
            case PUFF -> t.getBoolean("spray")?"Закрыть":"Выпуск";
            case PIPE -> t.getBoolean("pipe")?"Впуск: вкл":"Впуск: выкл";
            case TEST -> routing?"Пробный звонок":menu.type==PATROL?"Учения":"Охват";
            case PERMIT -> menu.type==SLUICE || menu.type==DIFFUSER?(t.getInt("guest")>0?"Снять":"Гости"):t.getInt("guest")>0?"Отозвать":"Допуск…";
            case CYCLE -> t.getString("near").isBlank()?"Искать":"Другой ›";
            case ISSUE -> t.contains("order")?"Заказать":"Разрешить";
            case ASSIGN -> !t.getBoolean("assignable")?"Только просмотр":
                t.contains("order")?"Загрузка · "+t.getString("order")+"  ›":"Доступ · просмотр  ›";
            case BACK -> "Назад";
            default -> "";
        };
    }
    private boolean fixedMode(){return menu.type==LENS || menu.type==DISPATCH;}
    private String footnote(String normal){
        var t=menu.panel;
        if(!built || t.getInt("guest")<=0)return normal;
        int left=t.getInt("guest");
        String time=left>=60?(left+59)/60+" мин":left+" с";
        if(t.contains("order"))return t.getString("order")+" · "+t.getString("by")+" · "+time;
        return "Допуск · "+t.getString("by")+" · "+time+" · "+(menu.type.guard()?"свой":"чтение");
    }
    private void passCard(GuiGraphics g){
        var t=menu.panel;
        String name=t.getString("near");
        g.fill(17,36,270,156,0xff121617);
        g.fill(14,33,267,153,0xffefdbb3);
        g.fill(14,33,267,51,0xff915135);
        ink(g,"ВРЕМЕННЫЙ ДОПУСК   /   "+t.getInt("term")+" мин",23,38,235,PAPER);
        ink(g,name.isBlank()?"Некого выбрать":name,23,58,235,0xff382a20);
        for(int x=23;x<259;x+=5)g.fill(x,71,x+3,72,0xffae8765);
        String scope=switch(menu.type){
            case VIEWER -> "Обзор всех камер этой линии без управления объективом.";
            case PATROL -> "Только показания поста и его недавний журнал.";
            case SNARE,SENTRY -> "Показания прибора. Именно этот прибор пощадит гостя.";
            case SLUICE -> "Уровень воды и состояние клапана. Только чтение.";
            case DIFFUSER -> "Показания колбы. Смесь подействует и на гостя!";
            case WATCH -> "Показания. В режиме «Чужой шаг» глаз пропустит гостя.";
            default -> "Только показания этого прибора. Дверь и сейф останутся закрыты.";
        };
        if(t.contains("order"))scope="Загрузка с руки один раз. Без просмотра, управления и защиты от охраны.";
        int y=79;
        for(var part:font.split(Component.literal(scope),229)){
            g.drawString(font,part,23,y,BLACK,false);y+=10;
        }
        boolean delivery=menu.type.guard() || menu.type==DIFFUSER;
        if(!delivery)ink(g,"Действует только на этом приборе.",23,115,233,0xff5d3b2b);
        String note=name.isBlank()?"Встаньте рядом, в поле зрения.":"Сверьте имя перед выдачей.";
        if(delivery && !name.isBlank()){
            if(t.getBoolean("unavailable"))note="Прибор больше не ждёт эту загрузку.";
            else if(!t.getBoolean("assignable"))note="Заказ · снимите взвод, проверьте место.";
            else if(t.contains("order"))note="Взвод или смена режима отменят заказ.";
            else note="Для разовой загрузки смените доступ.";
        }
        ink(g,note,23,133,233,0xff77382b);
    }
    private void push(int action){
        if(menu.type==NOTICES){
            if(action==WRITE || action==CLOSE_NOTE){
                composing=action==WRITE;revision=menu.panel.getInt("revision");
                entry=null;build();return;
            }
            if(action==POST){
                if(!readyToPost())return;
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new StationMenu.Slip(
                    menu.containerId,draftText.strip(),menu.panel.getInt("topic"),menu.panel.getBoolean("signed"),revision));
                return;
            }
        }
        if(nameAction(action) || select(action))return;
        if(action==APPLY){
            if(dial==0 || selectedPosition<0 || selectedPosition==current() || jammed())return;
            action=dial+selectedPosition;
            dial=0;build();
        }
        if(menu.type==SLUICE && menu.panel.getBoolean("full") && !choosing)
            action=switch(action){case HEIGHT->RISE;case LOWER->FALL;case ROOM->TOP_UP;default->action;};
        if(action==ISSUE && menu.panel.contains("confirm"))action=menu.panel.getInt("confirm");
        if(minecraft!=null && minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
        if(action==TEST && menu.type!=PATROL)onClose();
    }
    private String tip(){
        if(menu.type==ESCAPE){
            if(menu.panel.contains("lineHint"))return menu.panel.getString("lineHint")+". Рукоять работает и вручную.";
            return "Потяни рукоять, чтобы закрыть соседнюю дверь и отключить выбранную ветку щитка.";
        }
        if(menu.type==TRIP)return menu.panel.getInt("function")==3?
            "Сзади и сбоку есть сигнал, пока открыто. Пост услышит только открытие. Своя дверь не запитывается.":
            "Язычком к двери или люку. Выход со свободных сторон. В режиме «Пока открыто» можно остановить муфту.";
        if(menu.type==PERISCOPE)return switch(menu.panel.getInt("drive")){
            case 1->"Мотор осматривает сектор. На крайних отметках он ждёт. Стрелка вернёт ручное управление.";
            case 2->"Пыль или повторитель с одного бока повернёт объектив в его сторону. Оба или ни одного — центр.";
            default->"Стрелки поворачивают обзор. В меню привода выбери обход или управление сигналом.";
        };
        if(menu.type==DIFFUSER)return menu.panel.getString("mix");
        if(menu.type==SEQUENCER)return switch(menu.panel.getInt("function")){
            case 1->"Два активных датчика на этой линии. Обрыв и одиночный сигнал не подходят.";
            case 2->"На левом И правом боку есть ток. Выход редстоуна спереди.";
            case 3->"Левый ИЛИ правый вход под током. Выход редстоуна спереди.";
            case 4->"Сигнал сбоку или с поста запустит отсчёт. На выходе один импульс.";
            case 5->"Дай сигнал на бок. Реле подержит дверь Create открытой ещё несколько секунд.";
            case 6->"Запомнит импульс сбоку или с поста. Пустая рука сбросит память.";
            case 7->"При "+menu.panel.getInt("threshold")+"% или ниже сбросит верхний рычаг своего щитка прямо впереди.";
            case 9->"Сначала левый вход, затем правый за отведённое время. Обратно — тихо.";
            case 10->"Сначала правый вход, затем левый за отведённое время. Обратно — тихо.";
            case 11->"Пока идёт отсчёт своей печати на этой линии, впереди есть сигнал.";
            case 8->"Пост сообщил о неисправности или потерял питание на общей ветке.";
            default->"Дублирует активную тревогу. Без поста достаточно одного датчика.";
        };
        return Component.translatable("power.frostbases.use."+menu.type.id()).getString();
    }
    private void ink(GuiGraphics g,String text,int x,int y,int width,int color){
        String s=font.width(text)<=width?text:font.plainSubstrByWidth(text,Math.max(1,width-7))+"…";
        g.drawString(font,s,x,y,color,false);
    }
    @Override protected void renderBg(GuiGraphics g,float delta,int mx,int my){
        g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
        g.fill(2,2,imageWidth+3,imageHeight+4,0x77000000);
        g.fill(2,0,imageWidth-2,imageHeight,BLACK);g.fill(0,2,imageWidth,imageHeight-2,BLACK);
        g.fill(2,2,imageWidth-2,imageHeight-2,edge);g.fill(4,4,imageWidth-4,imageHeight-4,shell);
        g.fill(9,8,imageWidth-9,28,BLACK);g.fill(11,10,imageWidth-11,26,0xff29353a);
        for(int x:new int[]{7,imageWidth-11})for(int y:new int[]{7,imageHeight-11}){
            g.fill(x,y,x+4,y+4,BLACK);g.fill(x,y,x+3,y+3,0xffc7b9a2);g.fill(x,y+1,x+3,y+2,0xff6a6862);
        }
        var t=menu.panel;
        if(dial!=0){dialPlate(g);g.pose().popPose();return;}
        if(naming){labelCard(g);g.pose().popPose();return;}
        ink(g,title.getString(),17,14,canName()?127:192,PAPER);
        if(choosing){passCard(g);g.pose().popPose();return;}
        if(menu.type==NOTICES){
            ink(g,t.getInt("posted")+" / "+t.getInt("limit"),222,14,48,BRASS);
            if(composing)draft(g);else slips(g);g.pose().popPose();return;
        }
        ink(g,t.getInt("cost")+" FE/т",222,14,48,BRASS);
        if(routing){route(g);g.pose().popPose();return;}
        if(menu.type.hydraulic()){sluice(g);g.pose().popPose();return;}
        if(menu.type==LAST_SEAL){irreversible(g);g.pose().popPose();return;}
        if(menu.type==VIEWER){
            g.fill(11,32,209,146,0xff081516);g.fill(12,33,208,145,0xff3e5450);
            g.fill(13,34,207,144,BLACK);
            if(!pan)for(int i=keys;i<4;i++){
                int y=78+22*i;
                g.fill(212,y+1,269,y+19,BLACK);
                g.fill(213,y+2,268,y+18,0xff37444a);
                for(int d=0;d<6;d++)g.fill(225+d*6,y+5,227+d*6,y+15,0xff202b31);
            }
            boolean valid=image!=null && age-frameTick<=Math.max(25,2*t.getInt("interval"));
            if(valid){
                g.blit(image,14,35,192,108,0f,0f,pixels,pixels*9/16,pixels,pixels*9/16);
                for(int y=36;y<143;y+=3)g.fill(14,y,206,y+1,0x1706252d);
                g.fill(14,35,206,47,0x95071719);
                ink(g,t.getInt("source")+"/"+t.getInt("cameras")+"   "+t.getString("name"),18,37,127,PAPER);
                ink(g,age-frameTick<2?"сейчас":(age-frameTick)*50+" мс",154,37,49,GOOD);
                g.fill(14,131,206,143,0x9a041413);
                ink(g,t.getString("lens")+"    "+t.getInt("angle")+"° / "+t.getInt("tilt")+"°",18,133,180,GOOD);
            } else {
                for(int y=40;y<140;y+=4)g.fill(15,y,205,y+1,0xff1a2529);
                ink(g,image!=null?"Сигнал устарел":t.getString("video"),25,86,174,HAZARD);
            }
            if(!built)ink(g,t.getString("zone"),16,152,103,PAPER);
            if(valid && t.contains("callAge")){
                String call="Вызов · "+t.getInt("callAge")+" с";
                g.fill(14,48,23+font.width(call),60,0xde54221a);
                ink(g,call,18,50,94,0xffffd797);
            }
            if(!sheet){
                String feedback=valid && t.contains("sheet")?t.getString("sheet"):valid?t.getString("video"):"Нет кадра";
                ink(g,feedback,114,152,92,valid?GOOD:HAZARD);
            }
            if(!built){
                int left=t.getInt("remaining");
                ink(g,"До конца допуска · "+(left/60)+" мин "+left%60+" с",17,172,244,BRASS);
            }
            String advice=!built?"Допуск · только просмотр":t.getBoolean("incoming")?
                "Канал вернёт ручное управление":"Для снимка · бумага в рюкзаке";
            if(sheet)advice="Один лист · выцветет за "+t.getInt("printLife")+" мин";
            ink(g,sheet?advice:footnote(advice),17,191,244,0xffcbd6c3);
            g.pose().popPose();return;
        }
        g.fill(13,33,269,64,BLACK);
        ink(g,t.getString("zone"),21,38,119,PAPER);
        ink(g,t.getString("status"),146,38,118,t.getBoolean("warn")?HAZARD:GOOD);
        int amount=t.getInt("nodes"),total=t.getInt("total");
        String what=menu.type.camera()?"экранов":"датчиков";
        boolean dry=t.contains("capacity");
        if(dry){
            total=t.getInt("capacity");amount=t.getInt("charge");
            what=menu.type==DIFFUSER?"порций":menu.type==SENTRY?"снежков":"петель";
        }else if(menu.type==SEQUENCER || menu.type==ESCAPE){
            total=15;amount=t.getInt("output");what="выход";
        }
        int bars=Math.min(14,Math.max(1,total));
        if(total>0){
            int unit=81/bars,lit=(amount*bars+total-1)/total;
            for(int i=0;i<bars;i++){
                int x=21+i*unit;
                g.fill(x,51,x+unit-2,59,i<lit?GOOD:0xff485050);
                if(i>=lit)g.fill(x+1,52,x+unit-3,58,BLACK);
            }
            ink(g,amount+" / "+total+" · "+what,111,51,149,0xffcadfd9);
        } else ink(g,menu.type.camera()?"Подключите видеопост":"Нет датчиков на линии",21,51,237,0xffcadfd9);
        g.fill(16,71,271,137,0x77000000);g.fill(14,69,267,135,0xffdac7a1);
        for(int y=menu.type==PATROL?81:84;y<134;y+=12)g.fill(16,y,266,y+1,0xffc4b393);
        if(menu.type==PATROL){
            for(int i=0;i<5;i++){
                var text=t.getString("row"+i);
                if(i==0 && text.isEmpty())text="Журнал пуст. Проверьте датчик.";
                ink(g,text,23,72+i*12,232,BLACK);
            }
        } else {
            int y=75;
            for(var part:font.split(Component.literal(tip()),230)){
                g.drawString(font,part,23,y,BLACK,false);y+=12;
                if(y>102)break;
            }
            if(menu.type==ESCAPE){
                ink(g,t.getString("stock"),23,111,238,0xff673a2c);
                ink(g,"Рукоять · спуск и возврат",23,123,238,0xff5d3b2b);
            } else if(menu.type==PERISCOPE){
                ink(g,"Поворот до 60° вбок",23,111,138,0xff673a2c);
                ink(g,"Привод объектива   ›",23,123,136,0xff5d3b2b);
            } else if(menu.type==DIFFUSER){
                String control=switch(t.getInt("function")){
                    case 1->"Импульс на корпус";
                    case 2->"По тревоге линии";
                    case 3->"Нужны два датчика";
                    default->"Правое колесо · пуск";
                };
                String stock=t.getString("stock");
                ink(g,font.width(stock+" · "+control)<=236?stock+" · "+control:stock,23,111,238,0xff673a2c);
                ink(g,t.getBoolean("lair")?"Заденет своих! Тягу режут кусачками":"Вне дома эффекты только на монстрах",23,123,238,0xff742a20);
            } else if(menu.type.guard()){
                ink(g,t.getString("stock")+"  ·  Смена цели снимет взвод",23,111,238,0xff673a2c);
                ink(g,t.contains("order")?"Заказ не даёт защиты от прибора":"Только допуск на просмотр защищает",23,123,238,0xff5d3b2b);
            } else if(menu.type==SEQUENCER){
                int pins=t.getInt("pins");
                for(int i=0;i<3;i++){
                    int x=23+i*78;
                    boolean on=(pins&(1<<i))!=0;
                    g.fill(x,111,x+7,118,0xff604731);
                    g.fill(x+1,112,x+6,117,on?0xfff8a637:0xffe6d9ba);
                    String name=i==0?"А слева":i==1?"Б справа":"Пост";
                    ink(g,name+(on?" +":" −"),x+10,111,67,BLACK);
                }
                ink(g,"Режим · порядок входов",23,123,238,0xff5d3b2b);
            } else {
                ink(g,t.contains("rf")?t.getString("rf"):"Корпус · настройки линии",23,111,230,0xff5d3b2b);
                if(t.contains("routes")){
                    int links=t.getInt("routes");
                    String peer=menu.type.camera()?"Датчиков":"Камер";
                    String line=links>0?peer+" в паре · "+links:
                        t.getInt("partners")>0 && t.getBoolean("live")?"Для пары выбери общую зону":
                        t.getInt("partners")==0?peer+" на линии нет":"Нет активной пары";
                    ink(g,line,23,123,230,links>0?0xff285740:0xff6e4228);
                }else if(!built)ink(g,"Управление у владельца",23,123,230,0xff5d3b2b);
            }
        }
        if(!built){
            ink(g,"Гостевой доступ  /  только показания",20,151,240,PAPER);
            int left=t.getInt("remaining");
            ink(g,"До конца · "+left/60+" мин "+left%60+" с",20,169,240,BRASS);
        }
        boolean warn=t.contains("lineHint") && menu.type!=ESCAPE;
        ink(g,footnote(warn?t.getString("lineHint"):built?"Допуск · по имени, на один прибор":"Настройки у установщика"),17,191,248,warn?HAZARD:0xffced7cf);
        g.pose().popPose();
    }
    private void slips(GuiGraphics g){
        var t=menu.panel;
        if(t.getInt("pages")<1)return;
        g.fill(12,31,270,131,0xff3d2c24);
        for(int i=0;i<3;i++){
            int y=33+33*i;
            boolean paper=!t.getString("msg"+i).isEmpty();
            g.fill(14,y,268,y+31,paper?i==1?0xffedd7a8:PAPER:0xff604534);
            if(!paper){
                ink(g,i==0?"Здесь может быть ваш первый заказ":"Свободное место",25,y+11,225,0xffb49473);
                continue;
            }
            g.fill(17,y+3,21,y+7,0xff86482f);
            ink(g,t.getString("who"+i),24,y+2,170,0xff783b24);
            ink(g,t.getInt("left"+i)+" мин",218,y+2,46,0xff78472f);
            int k=0;
            for(var line:font.split(Component.literal(t.getString("msg"+i)),238)){
                if(k>=2)break;
                g.drawString(font,line,21,y+12+9*k,BLACK,false);k++;
            }
        }
        String draft=t.getString("draft");
        String hint=t.getString("tip");
        String status=!hint.isBlank() && (draft.isBlank() || t.getInt("wait")>0)?hint:
            draft.isBlank()?t.getBoolean("blank")?"Чистый лист в рюкзаке · можно писать":"Чтобы оставить записку, принеси бумагу":"Готовый лист · "+draft;
        int lineY=132;
        for(var line:font.split(Component.literal(status),251)){
            g.drawString(font,line,15,lineY,PAPER,false);
            if((lineY+=9)>143)break;
        }
    }
    private static final String[] STEPS={"Датчики","Рупор","Дверь","Колба","Затвор","Видео","Батарея"};
    private void route(GuiGraphics g){
        var t=menu.panel;
        g.fill(12,33,270,157,BLACK);
        g.fill(14,35,268,52,0xff25383b);
        ink(g,"Линия "+(t.getInt("routeId")+1),20,40,58,0xffa4e7ef);
        ink(g,t.getString("mode"),81,40,119,PAPER);
        ink(g,"Связи",218,40,42,BRASS);
        g.fill(22,57,24,150,0xffa1835d);
        for(int i=0;i<STEPS.length;i++){
            int y=54+i*14,state=t.getInt("led"+i);
            int color=switch(state){case 1->GOOD;case 2->HAZARD;case 3->0xff77e3ff;default->0xff9aaba8;};
            g.fill(29,y,268,y+13,(i&1)==0?0xff263136:0xff20282e);
            g.fill(18,y+2,28,y+12,BLACK);
            g.fill(20,y+4,26,y+10,color);
            if(state==0)g.fill(21,y+5,25,y+9,BLACK);
            else g.fill(20,y+4,23,y+5,PAPER);
            ink(g,STEPS[i],36,y+3,62,state==0?color:PAPER);
            ink(g,t.getString("part"+i),104,y+3,160,color);
        }
        ink(g,t.getString("brief"),16,161,252,PAPER);
    }
    private void sluice(GuiGraphics g){
        var t=menu.panel;
        int wet=t.getInt("wet"),wanted=t.getInt("planned"),water=t.getInt("water");
        boolean busy=t.getBoolean("flood"),tank=menu.type==CISTERN,motor=menu.type==BOOSTER;
        int depth=t.getInt("height"),units=t.getInt("boosters");
        g.fill(12,33,270,99,BLACK);
        g.fill(16,37,266,95,0xff192b32);
        g.fill(21,42,45,90,0xff091d25);
        int y=88-water*44/Math.max(1,t.getInt("tank"));
        g.fill(23,y,43,88,0xff2583a3);
        if(water>0)g.fill(23,y,43,y+1,0xff98f9fe);
        for(int i=0;i<9;i++){
            int cap=t.getInt("depth");
            boolean active=motor?i>8-cap:!tank && i>8-depth;
            g.fill(23,45+i*5,active?43:i%2==0?31:27,46+i*5,active?BRASS:0xffbbd2c2);
        }
        ink(g,motor?"Напор до "+t.getInt("depth")+" бл.":tank?"Бак · "+t.getString("stock"):
            "Вода · "+t.getString("quantity")+" / "+t.getInt("volume")+" вёд.",53,43,207,0xffa4e7ef);
        ink(g,t.getString("status"),53,56,207,t.getBoolean("live") || t.getBoolean("full")?PAPER:HAZARD);
        String action=tank?"Под возврат · "+t.getString("occupied")+" вёд.":motor?
            "При подаче · "+t.getInt("power")+" FE/т":busy && !t.getBoolean("survey")?
            t.getBoolean("full")?"В зале · "+wet+" вёд. · "+t.getInt("surface")+" бл.":
            "В зале · "+wet+" / "+wanted+" вёд.":"Глубина · "+depth+" из "+t.getInt("depth")+" бл.";
        ink(g,action,53,69,207,BRASS);
        ink(g,"Баков "+t.getInt("cisterns")+"   Насосов "+units+"   Затворов "+t.getInt("outlets"),53,82,207,edge);
        if(tank || motor){
            ink(g,t.getInt("outlets")==0?"Приставь корпус к затвору или его бакам":
                "В системе · "+t.getInt("reserve")+" из "+t.getInt("volume")+" вёд.",16,106,252,GOOD);
            ink(g,motor?"Каждый насос поднимает воду ещё на блок":"Ведро в руку или труба с водой сверху",16,120,252,PAPER);
            ink(g,motor?"Подведи ток сзади или снизу":"Для возврата оставь бак подключённым",16,134,252,PAPER);
            return;
        }
        int measured=t.getInt("measure");
        if(!busy && measured>0){
            int deficit=measured-t.getInt("reserve"),tanks=t.getInt("shortTanks");
            String need=tanks>0?"добавь баков · "+tanks:deficit>0?"долей "+deficit+" вёд.":"запас есть";
            ink(g,"Замер · "+measured+" вёд. / "+need,16,104,252,deficit>0?HAZARD:GOOD);
            ink(g,footnote(depth>t.getInt("depth")?"Нужен дополнительный насос":
                "При "+t.getInt("peak")+" FE/т залив ≈ "+t.getInt("seconds")+" с"),16,118,252,PAPER);
            return;
        }
        String tip=t.getString("result");
        if(!busy && tip.isBlank() && t.contains("lineHint"))tip=t.getString("lineHint");
        if(tip.isBlank())tip=t.getBoolean("survey")?"Измеряем объём свободного пространства":
            t.getBoolean("full")?t.getBoolean("refill")?"Проверь стены и долей до "+depth+" бл.":
                "Кнопки − и + меняют уровень на один ряд":
            busy?"Дверь держит воду · слив с любой стороны":
            t.getInt("reserve")==0?"Наполни баки из ведра или трубы сверху":switch(t.getInt("function")){
                case 1->"Импульс начнёт залив. Слив вручную";
                case 2->"Начнёт при тревоге на этой линии";
                case 3->"Нужны два датчика на этой линии";
                default->"Сначала измерь, сколько воды войдёт";
            };
        ink(g,tip,16,104,252,PAPER);
        String sub=t.contains("rim")?t.getString("rim"):t.getBoolean("survey")?"Проверка пола и стен, слой за слоем":
            t.getBoolean("drain")?"Вода возвращается самотёком":
            t.getBoolean("full")?t.getInt("loss")>0?"Утечка · "+t.getInt("loss")+" вёд. за цикл":"Задний вентиль только осушает":
            busy?"Под нагрузкой насосов · "+t.getInt("delivery")+" из "+units:
            "Нужен ряд воздуха · высота от "+(depth+1)+" бл.";
        ink(g,footnote(sub),16,118,252,t.contains("rim")?HAZARD:GOOD);
        if(!built)ink(g,"Только просмотр",16,152,246,edge);
    }
    private void irreversible(GuiGraphics g){
        var t=menu.panel;
        int n=t.getInt("stage"),seconds=t.getInt("seconds"),run=t.getInt("run");
        boolean loaded=t.getBoolean("loaded");
        g.fill(12,33,270,57,0xff2e1a20);
        for(int i=14;i<266;i+=10){
            g.fill(i,34,i+5,37,0xffd18e42);g.fill(i+4,53,i+9,56,0xffd18e42);
        }
        String title=switch(n){
            case 4->"КАССЕТА НА МЕСТЕ · БЛОКИРОВКА";
            case 1->"ВЗВЕДЕНО · ОПАСНО ДЛЯ ЖИЗНИ";
            case 2->"ЭВАКУАЦИЯ · "+seconds+" с";
            case 3->"ОБРУШЕНИЕ";
            default->"ПУЛЬТ ПОДРЫВА";
        };
        ink(g,title,21,41,240,HAZARD);
        g.fill(12,61,270,146,PAPER);
        for(int i=74;i<145;i+=12)g.fill(13,i,269,i+1,0x34524023);
        int span=t.getInt("span");
        byte[] counts=t.getByteArray("map");
        g.fill(17,65,84,132,BLACK);
        for(int i=0;i<81;i++){
            int x=19+i%9*7,y=67+i/9*7;
            int k=counts.length==81?counts[i]:0;
            g.fill(x,y,x+6,y+6,k<=0?0xff485050:k<3?0xffb05d41:k<6?0xffdc6340:0xffffab60);
            if(i==t.getInt("safe"))g.fill(x+1,y+1,x+5,y+5,0xff76efff);
            if(i==t.getInt("core"))g.fill(x+1,y+1,x+5,y+5,0xff94ff90);
            if(i==t.getInt("here")){
                g.fill(x,y+2,x+6,y+4,0xffffffff);
                g.fill(x+2,y,x+4,y+6,0xffffffff);
            }
        }
        ink(g,"Север ↑",18,135,68,BLACK);
        ink(g,"Мой дом · "+span+" × "+span+" · высота "+t.getInt("depth"),91,65,177,0xff72221b);
        String note=t.getString("reason");
        if(n==2 || n==3){
            ink(g,n==2?"Выходи из здания!":"Опасность повторных ударов",91,77,176,0xff8e2114);
            ink(g,"Сейф останется на месте.",91,89,176,BLACK);
            ink(g,"Ядро потребует ремонта.",91,101,176,BLACK);
            ink(g,n==2?"Отменить можно до нуля.":"Отбой уже невозможен.",91,113,176,BLACK);
            ink(g,n==2?"Пустой рукой по пульту.":"За стеной безопаснее.",91,125,176,0xff72221b);
        }else{
            ink(g,"Конструкции "+t.getInt("walls")+" · техника "+t.getInt("gear"),91,77,176,BLACK);
            ink(g,"Личные постройки рухнут.",91,89,176,BLACK);
            ink(g,"Сейф уцелеет. Ядро сломается.",91,101,176,BLACK);
            ink(g,(loaded?"Кассета в гнезде":"Гнездо пусто")+" · "+run+" FE/т",91,113,176,0xff72221b);
            ink(g,"После пуска на выход "+t.getInt("evacuate")+" с",91,125,176,0xff72221b);
            if(note.isBlank())note=!loaded?t.getBoolean("spare")?"Вставь кассету из рюкзака.":"Нужна подрывная кассета со станции.":
                !t.getBoolean("live")?"Проверь питание пульта.":!t.getBoolean("ready")?"Пуск заблокирован.":
                n!=1?"Сними блокировку кнопкой «Взвод».":!t.getBoolean("current")?"Недостаточно тока для пуска.":"Пуск включит сирену и отсчёт.";
        }
        ink(g,"+ пульт",91,136,46,BLACK);
        g.fill(140,137,146,143,0xff2b893a);ink(g,"ядро",149,136,29,BLACK);
        g.fill(178,137,184,143,0xff208899);ink(g,"сейф",187,136,27,BLACK);
        g.fill(217,137,223,143,0xffdc6340);ink(g,"обвал",226,136,40,BLACK);
        ink(g,note,15,184,253,n==1?HAZARD:PAPER);
    }
    private final class Lever extends Button {
        final int id;
        Lever(int action,int x,int y,int w){
            super(leftPos+x,topPos+y,w,21,Component.literal(caption(action)),b->push(action),DEFAULT_NARRATION);
            id=action;
            String help=switch(id){
                case CARTRIDGE -> "Установить подрывную кассету из рюкзака или вернуть её.";
                case CENSUS -> "Снять предохранитель. Закрытие пульта вернёт блокировку.";
                case ACCEPT -> "Начать эвакуацию. Когда время истечёт, постройки рухнут.";
                case ABORT -> "Вернуть предохранитель или прервать отсчёт. Кассета останется в гнезде.";
                case PERMIT -> "Выбор гостя или отзыв текущего допуска.";
                case CHANNEL -> "Посмотреть свои приборы по линиям. Смена номера отзовёт допуск.";
                case PLATE -> "Задать имя. Для вызова по тревоге выбери одинаковую зону у камеры и датчика.";
                case MODE -> fixedMode()?"":"Сравнить режимы. До подтверждения ничего не изменится.";
                case DELAY -> menu.type==ESCAPE?"Какую ветку отключить при сбросе.":"Задать время для выбранного режима.";
                case ROUTE -> routing?"Вернуться к записям.":"Какие приборы подключены к этому посту и что им мешает.";
                case TEST -> menu.type==PATROL?"Пробный звонок без боевой команды. Сам стихнет.":"Закрыть панель и показать границы действия только вам.";
                case DRIVE -> "Вручную, обход сектора или управление сбоку редстоуном. Поворот стрелкой вернёт ручной режим.";
                case NEXT -> "Следующая камера. Возврат к ручному управлению.";
                case QUALITY -> "Экономия снижает частоту кадров и детализацию.";
                case PRINT -> "Потратить лист на один снимок. Его сможет рассмотреть любой, кто получит отпечаток.";
                case ON_CALL -> "Для одной камеры достаточно линии. Для нескольких назови датчик и камеру одинаково. Выбирать вызов последних 10 секунд. Только прямой эфир.";
                case RESET -> menu.type==PATROL?"Снять тревогу и запомнить текущее число датчиков.":"Сбросить память реле.";
                case SWITCH -> menu.type.guard()?"Сначала вставьте заряд и выберите цель.":"Включение и выключение прибора.";
                case FLOOD -> "Подать воду или вернуть её в баки. Для возврата хватит заднего вентиля. Ток не нужен.";
                case ROOM -> menu.panel.getBoolean("refill")?"Заделай пролом. Проверить отсек и восстановить выбранный уровень.":
                    "Замер покажет объём, запас и время при полной мощности. Брызги отметят воду, красная метка — препятствие.";
                case LOWER -> menu.panel.getBoolean("full")?"Слить верхний ряд в баки. Остальная вода останется. Питание не нужно.":"Снизить отметку залива на один блок.";
                case HEIGHT -> menu.panel.getBoolean("full")?"Проверить стены и добавить ряд воды. Слышен сигнал пуска.":
                    "Поднять уровень. Приставь дополнительный насос к затвору или баку, подведи питание. Каждый добавит один блок напора.";
                case PIPE -> menu.type.hydraulic()?"Впуск сверху для трубы с водой. Место для возврата остаётся свободным.":"Кран над стеклом. Нужен ток. Из трубы четверть ведра на порцию заправки, можно без взвода.";
                case PIN -> "Приколоть надпись с готового листа в руке.";
                case WRITE -> "Оставить записку на этой доске. Нужен один чистый лист.";
                case SIGN -> "Выберите, будет ли видно ваше имя после публикации.";
                case CYCLE -> "Выбрать следующего из присутствующих поблизости.";
                case ASSIGN -> "Для разовой загрузки снимите взвод и закройте подачу. Место нужно на всю порцию. Выберите, что должен принести мастер.";
                default -> "";
            };
            if(menu.type==SLUICE && id==SWITCH && menu.panel.getBoolean("pumping"))
                help="Пауза остановит насосы. Чтобы вернуть воду в баки, выбери «Осушить».";
            if(menu.type==SLUICE && id==MODE)help="Вентиль работает всегда. В автоматическом режиме добавь сигнал по проводу или редстоун.";
            if(!help.isBlank())setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(help)));
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY(),w=getWidth();
            active=!(id==MODE && fixedMode()) && (id!=ISSUE || !menu.panel.getString("near").isBlank());
            if(id==SAVE_LABEL)active=!nextName.strip().equals(previousName);
            if(id==ERASE_LABEL)active=!nextName.isEmpty();
            if(id==PRINT)active=menu.panel.getBoolean("paper") && image!=null &&
                age-frameTick<=Math.max(25,2*menu.panel.getInt("interval"));
            if(id==ASSIGN)active=menu.panel.getBoolean("assignable");
            if(id==ISSUE && menu.panel.getBoolean("unavailable"))active=false;
            boolean card=id>=CARD && id<CARD+4;
            if(card)active=menu.panel.contains("card"+(id-CARD));
            if(id==DELAY && menu.type==SEQUENCER)active=switch(menu.panel.getInt("function")){
                case 4,5,9,10 -> true;
                default -> false;
            };
            if(menu.type==NOTICES){
                var data=menu.panel;
                active=switch(id){
                    case PERIOD -> !composing && data.getInt("pages")>1;
                    case POST -> readyToPost();
                    case PIN -> !data.getString("draft").isBlank() && data.getInt("wait")==0 &&
                        (data.getBoolean("mine") || data.getInt("posted")<data.getInt("limit"));
                    case REMOVE -> data.getBoolean("mine");
                    default -> true;
                };
            }
            if(menu.type==LAST_SEAL){
                int state=menu.panel.getInt("stage");
                active=switch(id){
                    case BOUNDS -> state!=2 && state!=3;
                    case CARTRIDGE -> (state==0 || state==4) && (menu.panel.getBoolean("loaded") || menu.panel.getBoolean("spare"));
                    case CENSUS -> state==4 && menu.panel.getBoolean("ready");
                    case ACCEPT -> state==1 && menu.panel.getBoolean("current");
                    case ABORT -> state==1 || state==2;
                    default -> false;
                };
            }
            if(menu.type==SLUICE && !choosing && menu.panel.getBoolean("flood"))
                active=id==PERMIT || id==SWITCH || id==PIPE || id==FLOOD && !menu.panel.getBoolean("drain") ||
                    menu.panel.getBoolean("full") && (id==HEIGHT || id==LOWER || id==ROOM && menu.panel.getBoolean("refill"));
            if(id==PUFF)active=menu.panel.getBoolean("spray") || menu.panel.getBoolean("on") &&
                menu.panel.getInt("function")==0 && menu.panel.getBoolean("live") && menu.panel.getInt("charge")>0;
            if(id==HEIGHT)active &= menu.panel.getInt("surface")<menu.panel.getInt("depth");
            if(id==LOWER)active &= menu.panel.getInt("surface")>1;
            if(id==APPLY)active=selectedPosition>=0 && selectedPosition!=current() && !jammed();
            boolean hot=active && isHoveredOrFocused();
            boolean selected=id>=PEER && id<PEER+4 && nextName.equalsIgnoreCase(presets[id-PEER]) || card && menu.panel.getInt("pressed")==id-CARD+1 ||
                position(id) && id-dial==selectedPosition;
            int col=hot?PAPER:selected?GOOD:active?edge:0xff626566;
            g.fill(x,y,x+w,y+21,BLACK);g.fill(x+1,y+1,x+w-1,y+18,col);
            g.fill(x+2,y+2,x+w-2,y+17,active && (id==ACCEPT || id==PUFF)?(hot?0xffb12f22:0xff85241e):hot?0xff795033:0xff2b353a);
            g.fill(x+3,y+18,x+w-3,y+20,0xff544436);
            if(selected)g.fill(x+2,y+2,x+w-2,y+17,hot?0xff416e59:0xff1d5649);
            if(position(id) && id-dial==current()){
                g.fill(x+5,y+6,x+10,y+12,BLACK);g.fill(x+6,y+7,x+9,y+11,GOOD);
            }
            String s=caption(id);
            if(!getMessage().getString().equals(s))setMessage(Component.literal(s));
            ink(g,s,x+Math.max(4,(w-font.width(s))/2),y+6,w-8,active?PAPER:0xff839295);
        }
    }
}
