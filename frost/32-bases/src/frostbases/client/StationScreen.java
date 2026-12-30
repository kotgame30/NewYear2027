package frostbases.client;

import frostbases.*;
import static frostbases.StationMenu.*;
import static frostbases.PowerType.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Stamped metal plate, paper service ticket and latching keys.  Fits the 320x240 GUI. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class StationScreen extends AbstractContainerScreen<StationMenu> {
    static final int PAPER=0xffffedc4, BLACK=0xff13191e, BRASS=0xffcd9254, GOOD=0xffb3efb1, HAZARD=0xffff915e;
    private final Dials brass;
    private final int edge;
    private final ResourceLocation panel,deck;
    private static final ResourceLocation SCHEMES=Dials.graphic("schemes");
    private boolean built,choosing,routing,footsteps;
    private int age, frameTick, sequence=-1;
    private net.minecraft.client.renderer.texture.DynamicTexture live;
    private net.minecraft.resources.ResourceLocation image;
    private int pixels;
    private byte[] displayed;
    private boolean pan,stream,sheet,inTray;
    private int keys,autoChannel;
    private boolean controls(){
        return menu.panel.getBoolean("owner") && menu.panel.getBoolean("pivot") && !menu.panel.getBoolean("incoming");
    }
    private void release(){
        if(image!=null)minecraft.getTextureManager().release(image);
        live=null;image=null;sequence=-1;displayed=null;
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
        if(!java.util.Arrays.equals(displayed,raw))upload(live,raw,w,h);
        displayed=raw;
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
        brass=Dials.of(m.series);
        edge=brass.edge;
        deck=brass.art("deck");
        panel=brass.art(m.type.hydraulic()?"tank":switch(m.type){
            case NOTICES->"notes";case LAST_SEAL->"seal";case VIEWER->"viewer";default->"station";
        });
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
        brass.slip(g,13,34,256,136);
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
        brass.slip(g,15,34,252,95);
        g.fill(21,38,27,45,0xffad442e);
        g.fill(22,39,25,42,0xffe98a58);
        String who=t.getString("author");
        ink(g,t.getString("head")+" · "+(who.isBlank()?"Без подписи":who),32,38,166,0xff783b24);
        ink(g,t.getInt("minutes")+" мин",210,38,50,0xff783b24);
        for(int i=0;i<3;i++)g.fill(23,65+i*12,258,66+i*12,0xffd0b782);
        Dials.rows(g,font,draftText,23,54,234,35,BLACK,false);
        ink(g,"Текст",23,95,148,0xff783b24);
        ink(g,draftText.length()+" / 48",206,95,52,0xff783b24);
        String help=!t.getBoolean("blank")?"Нужен чистый лист в рюкзаке":t.getInt("wait")>0?"Снова через "+t.getInt("wait")+" с":
            t.getBoolean("mine")?"Заменит твою записку · 1 лист":t.getInt("posted")>=t.getInt("limit")?"На доске пока нет места":"Один лист · видно у этой доски";
        ink(g,help,20,136,246,PAPER);
    }
    private boolean noSupply(){
        return menu.type==BLOWER && dial==SettingDial.FUNCTION && selectedPosition==1 &&
            (menu.panel.getBoolean("airFlush") || menu.panel.getInt("airCells")==0 ||
                menu.panel.getBoolean("shaft") && !menu.panel.getBoolean("shaftFeeds"));
    }
    private String positionName(int i){
        if(menu.type==BLOWER && dial==SettingDial.FUNCTION && i==0 && menu.panel.getBoolean("shaft"))return "Без смеси";
        return SettingDial.label(menu.type,dial,i);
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
            int offset=twin || count<2?0:78;
            key(dial+i,13+offset+side*129,y+row*(count>8?21:22),twin?127:256-offset);
        }
        if(dial==SettingDial.LINE && LineKey.supported(menu.type)){
            key(LEAVE,13,181,56);key(ON_WRENCH,71,181,82);key(APPLY,155,181,114);
        }else{key(LEAVE,13,181,96);key(APPLY,111,181,158);}
    }
    private boolean turning;
    private static double angle(int position,int count){return 4.5*Dials.ratio(position,count-1)-2.25;}
    private void knob(GuiGraphics g,int count){
        int x=51,y=77;
        brass.wheel(g,x,y);
        for(int i=0;i<count;i++){
            double a=angle(i,count);
            int u=x+(int)Math.round(29*Math.sin(a)),v=y-(int)Math.round(29*Math.cos(a));
            brass.bulb(g,u,v,i==current()?Dials.GREEN:i==selectedPosition?Dials.AMBER:Dials.OFF);
        }
        double a=angle(selectedPosition,count);
        int u=x+(int)Math.round(17*Math.sin(a)),v=y-(int)Math.round(17*Math.cos(a));
        Dials.stroke(g,x+1,y+1,u+1,v+1,BLACK);
        Dials.stroke(g,x,y,u,v,brass.highlight);
        brass.bulb(g,x,y,selectedPosition==current()?Dials.GREEN:Dials.AMBER);
        Dials.line(g,font,"Поверни",18,115,66,PAPER,true);
    }
    // The local pointer only previews a detent. Committing it uses the usual Apply key.
    private boolean turn(double x,double y,boolean start){
        if(dial==0)return false;
        int count=SettingDial.size(menu.type,dial);
        if(count<2 || count>4)return false;
        double dx=x-leftPos-51,dy=y-topPos-77;
        if(start && dx*dx+dy*dy>34*34)return false;
        if(dx*dx+dy*dy>=9){
            double f=(Math.atan2(dx,-dy)+2.25)/4.5;
            selectedPosition=Math.clamp(Math.round(f*(count-1)),0,count-1);
        }else if(start)selectedPosition=(selectedPosition+1)%count;
        return true;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        turning=button==0 && turn(x,y,true);
        return turning || super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        return turning && button==0 && turn(x,y,false) || super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(turning && button==0){turning=false;return true;}
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(dial!=0 && vertical!=0 && isHovering(12,31,258,128,x,y)){
            int count=SettingDial.size(menu.type,dial);
            if(count>0)selectedPosition=Math.floorMod(selectedPosition+(vertical>0?-1:1),count);
            return count>0;
        }
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    private void dialPlate(GuiGraphics g){
        int count=SettingDial.size(menu.type,dial);
        boolean packed=count>8;
        int y=packed?158:129;
        String subject=dial==SettingDial.LINE?"ЛИНИЯ":dial==SettingDial.SECONDS?
            (menu.type==ESCAPE?"ВЕТКА":"ВРЕМЯ"):"РЕЖИМ";
        ink(g,subject+"   /   "+(packed?"Сейчас · "+positionName(current()):title.getString()),17,14,229,PAPER);
        if(count>1 && count<5)knob(g,count);
        else brass.rotary(g,258,18,Dials.ratio(selectedPosition,count-1),selectedPosition>=0);
        brass.slip(g,13,y,256,179-y);
        if(!packed){
            g.fill(16,y+16,266,y+17,0x44477977);
            String name=dial==SettingDial.LINE?menu.panel.getString("zone"):positionName(current());
            ink(g,"Сейчас · "+name,20,y+5,241,0xff78452a);
            y+=18;
        }
        if(selectedPosition<0){
            ink(g,"Выбери положение",19,y+2,239,BLACK);return;
        }
        boolean line=dial==SettingDial.LINE;
        String note;
        if(line)note=DialNotes.lines(menu.panel,selectedPosition);
        else if(dial==SettingDial.SECONDS && (menu.type==HORN || menu.type==PATROL))
            note=menu.type==PATROL || menu.panel.getBoolean("postClock")?
                "Задаёт время тревоги для всего поста. Новое время применяется со следующего вызова.":
                "Время звучания от кнопки или датчика. На радиолинии длительность задаёт сам пост.";
        else if(dial==SettingDial.SECONDS)note=menu.type==ESCAPE?
            "С какой ветки соседнего щитка снять ток при сбросе.":
            "Время удержания, задержки или второго шага. Зависит от режима.";
        else note=DialNotes.explain(menu.type,selectedPosition,menu.panel);
        String warning=line?"Смена линии отзовёт допуск прибора":
            (menu.type.guard() || menu.type.turret() || menu.type==DIFFUSER)?"Смена режима снимет взвод и заказ":
            menu.type==PATROL && dial==SettingDial.FUNCTION?"Смена режима сбросит тревогу":"";
        boolean caution=!packed && !warning.isBlank() && selectedPosition!=current();
        int h=(caution?167:178)-y;
        Dials.rows(g,font,note,20,y,241,h,BLACK,false);
        if(font.width(note)>241)extend(note,17,y,248,h);
        if(caution)ink(g,warning,20,168,241,0xff972d20);
    }
    private static final int SERVICE=106;
    private boolean servicing,manualPost;
    private boolean manual(){
        return menu.type==LANCER && menu.panel.getInt("function")==4 && menu.panel.getBoolean("on");
    }
    private int mouseX,mouseY;
    private String extended;
    private final Dials.Reading reading=new Dials.Reading();
    private boolean drawingButton;
    private void faceKeys(){
        if(menu.type.trap()){
            key(SWITCH,13,140,96);key(MODE,110,140,96);key(CHANNEL,207,140,62);
            key(TEST,13,164,menu.type==PAINT_JET?95:147);
            if(menu.type==PAINT_JET)key(SUPPLY,109,164,86);
            key(PERMIT,menu.type==PAINT_JET?196:161,164,menu.type==PAINT_JET?73:108);
            return;
        }
        if(menu.type.airway()){
            if(menu.type!=DUCT)key(SWITCH,13,163,256);
            return;
        }
        if(!servicing){
            key(SWITCH,13,140,75);
            if(menu.type!=DUMMY)key(MODE,89,140,123);
            key(CHANNEL,menu.type==DUMMY?89:213,140,menu.type==DUMMY?180:56);
            if(menu.type==BLOWER)key(105,13,164,101);
            else if(menu.type!=DUMMY)key(manualPost?DRIVE:TEST,13,164,101);
            else key(PUFF,13,164,101);
            key(PERMIT,115,164,73);key(SERVICE,189,164,80);
        }else if(menu.type==BLOWER){
            key(101,13,140,128);key(102,142,140,127);
            key(103,13,164,90);key(104,104,164,98);key(SERVICE,203,164,66);
        }else{
            key(LEFT,13,140,70);key(RIGHT,84,140,70);
            if(menu.type!=DUMMY)key(manualPost?TEST:TILT,155,140,114);
            key(RESET,13,164,81);
            if(menu.panel.getInt("capacity")>0 &&
                (!menu.panel.getBoolean("on") || menu.panel.getInt("function")!=0))key(SUPPLY,95,164,107);
            else if(menu.type!=DUMMY)key(PUFF,95,164,107);
            key(SERVICE,203,164,66);
        }
    }
    private void trapPage(GuiGraphics g){
        var t=menu.panel;
        boolean armed=t.getBoolean("on"), live=t.getBoolean("live");
        String status=armed && !live && t.getBoolean("foundation")?t.getString("status"):t.getString("trap");
        brass.bulb(g,22,47,!t.getBoolean("foundation") || armed && !live?Dials.RED:armed?Dials.GREEN:Dials.AMBER);
        if(font.width(status)<=235){
            ink(g,status,31,37,231,PAPER);
            String current=t.getInt("cost")+" FE/т";
            String power=current+"  /  ход "+t.getInt("driveCost")+" FE/т";
            int x=263-font.width(power);
            ink(g,"Линия "+t.getString("zone"),31,49,x-35,0xffbecad0);
            ink(g,power,x,48,263-x,BRASS);
        }else paragraph(g,status,31,37,231,2,PAPER);
        brass.slip(g,15,65,252,70);
        ink(g,TrapCard.heading(menu.type,t),22,68,238,0xff782f20);
        TrapCard.diagram(g,menu.type,21,80,t.getInt("phase"),t.getBoolean("pair"),armed);
        paragraph(g,TrapCard.instruction(menu.type,t),84,80,177,5,0xff383a33);
        if(!built)paragraph(g,"У тебя гостевой допуск. Можно посмотреть состояние этого прибора. Менять настройки может хозяин.",20,147,239,3,PAPER);
    }
    // Each print depicts the actual part. The highlighted path is the armed circuit,
    // never a target, a line of sight or a guessed frame of movement.
    private void scheme(GuiGraphics g){
        int tile=switch(menu.type){
            case TRIP->0;case BEAM->1;case WATCH->2;case GEOPHONE->3;case BELL->4;
            case HORN->5;case LENS->6;case PERISCOPE->7;case MOTH->8;case DISPATCH->9;
            case SEQUENCER->10;case SNARE->11;case SENTRY->12;case DIFFUSER->13;case ESCAPE->14;
            case BLOWER->15;case DUCT->16;case DAMPER->17;case GRILLE->18;case LANCER->19;
            case RATCHET->20;case DUMMY->21;case SQUALL->22;case TORCHJET->23;case RAILGUN->24;
            default->-1;
        };
        if(tile<0)return;
        var t=menu.panel;
        boolean path=t.getBoolean("on") && (t.getBoolean("live") || menu.type.mechanical());
        int x=20,y=74;
        g.blit(SCHEMES,x,y,(float)(56*(tile%5)+(path?280:0)),52f*(tile/5),56,52,560,260);
        if(menu.type==DIFFUSER){
            int h=(int)Math.round(18*Dials.ratio(t.getInt("charge"),t.getInt("capacity")));
            if(h>0){
                g.fill(x+17,y+35-h,x+28,y+35,0xff569c8a);
                g.fill(x+17,y+35-h,x+28,y+36-h,0xff2a6e66);
            }
        }
        if(menu.type.turret() && t.getInt("capacity")>0){
            int cap=t.getInt("capacity");
            for(int i=0;i<Math.min(4,cap);i++){
                int a=x+26+4*i;
                g.fill(a,y+44,a+3,y+49,0xff634733);
                if(i<t.getInt("charge"))g.fill(a+1,y+45,a+3,y+48,0xfff3bb42);
            }
        }
    }
    private void card(GuiGraphics g){
        brass.slip(g,15,68,252,66);
        scheme(g);
    }
    private static String amount(int n,String one,String few,String many){
        int i=n%10;
        return n+" "+(n%100>=11 && n%100<=14?many:i==1?one:i>=2 && i<=4?few:many);
    }
    private static String cells(int n){return amount(n,"блок","блока","блоков");}
    private static String buckets(int n){return amount(n,"ведро","ведра","вёдер");}
    private static String doses(int n){return amount(n,"порция","порции","порций");}
    private String fieldInstruction(String full){
        // Keep the entire service note legible on hover. The short plate answers
        // what to do next, without squeezing paragraphs into a single line.
        if(font.width(full)<=470)return full;
        var t=menu.panel;
        if(menu.type==DUMMY)return "Взведи пружину. Сигнал с датчика или импульс даст холостой выстрел.";
        if(!t.getBoolean("on") && t.getInt("charge")<t.getInt("capacity"))
            return "Для загрузки нажми зарядом на правый лоток с тыла. Не приседай.";
        if(full.contains("FE/"))return full;
        return switch(t.getInt("function")){
            case 0->"Поставь стойку для брони перед установкой. Учение не тратит боеприпасы.";
            case 1->"Стреляет по монстрам. Человек в проёме перекроет линию огня.";
            case 2->"На базе предупредит чужого. Гостю выдай «Белый проход». Ключ не защитит.";
            case 3->"Реагирует на взлом или порчу твоих приборов. Укрытие сорвёт захват.";
            default->full;
        };
    }
    private void facePage(GuiGraphics g){
        var t=menu.panel;
        boolean armed=t.getBoolean("on"),live=t.getBoolean("live") || menu.type.mechanical();
        String status=t.getString("status").replace("яч./такт","блоков за такт");
        int cap=t.getInt("capacity");
        boolean fault=t.getBoolean("warn") || armed && !live;
        brass.bulb(g,23,48,fault?Dials.RED:!armed?Dials.OFF:Dials.GREEN);
        int color=fault?HAZARD:PAPER;
        if(menu.type.airway())paragraph(g,status,33,38,227,2,color);
        else{
            ink(g,status,33,38,227,color);
            String gauge=menu.type==BLOWER?t.getString("airDrive"):t.getString("arc");
            int dose=Math.max(1,t.getInt("airDose"));
            boolean meter=cap>0 && font.width(gauge)<160;
            ink(g,gauge,33,50,meter?155:227,0xffbdcdcb);
            if(meter){
                int quantity=menu.type==BLOWER?t.getInt("airCells"):t.getInt("charge");
                brass.bar(g,193,49,68,10,quantity,(long)cap*dose,quantity>0?brass.highlight:HAZARD);
            }
        }
        card(g);
        int red=0xff773620,grey=0xff46413a,x=82,w=178;
        if(menu.type==BLOWER){
            int rate=t.getInt("airRate");
            String route=t.getString("airRoute").replace(rate+" яч. за ¼ с",cells(rate)+" за ¼ с");
            int stored=t.getInt("airCells"),dose=Math.max(1,t.getInt("airDose"));
            String stock=t.getString("stock");
            int split=stock.indexOf(" · ");
            if(split>0 && stored>0)stock=stock.substring(0,split)+" · "+doses(stored/dose)+(stored%dose>0?" + "+cells(stored%dose):"");
            ink(g,route,x,73,w,red);
            ink(g,stock,x,85,w,BLACK);
            ink(g,t.getString("airFilter"),x,97,w,grey);
            ink(g,"В воздухе · "+cells(t.getInt("airCount")),x,109,w,grey);
            ink(g,footnote("Линия "+t.getString("zone")),x,121,w,red);
        }else if(menu.type.airway()){
            String text=switch(menu.type){
                case DAMPER -> "Поверни рукоять, чтобы открыть или перекрыть ветку. Сигнал красной пыли меняет её положение на обратное.";
                case GRILLE -> "Открой рамку и подойди к лазу пригнувшись. При закрытой рамке воздух проходит, а залезть внутрь нельзя.";
                default -> "Соедини раструб машины с решёткой. Лицевая сторона решётки должна выходить в комнату.";
            };
            paragraph(g,text,x,74,w,5,BLACK);
            if(menu.type==DUCT && built){
                brass.bulb(g,24,157,fault?Dials.RED:Dials.AMBER);
                paragraph(g,"Утечку слышно по свисту. Затяни разрыв монтажным ключом.",35,147,221,2,PAPER);
            }
        }else{
            ink(g,t.getString("stock"),x,73,w,red);
            String note=servicing?
                menu.type==DUMMY?"Разверни подставку к проходу. Макет стреляет вхолостую.":
                manualPost?"Проверь сектор. Чтобы взять рычаги, нажми «Назад».":
                armed?"Для поворота или смены угла сначала сними установку с охраны.":
                menu.type==RAILGUN?"Проверь ток под нагрузкой. Энергию выстрела накапливают катушки.":
                menu.type==SQUALL?"Оставь свободное место перед жалюзи и за воздухозаборником.":
                menu.type==TORCHJET?"Вставь огненный заряд с тыла. Не стой перед соплом.":
                t.getBoolean("rear")?"Ты у лотка. Загружай заряды прямо в гнездо.":"Для работы с лотком подойди к тумбе сзади.":
                t.getString("guidance");
            Dials.rows(g,font,servicing?note:fieldInstruction(note),x,82,w,36,grey,false);
            extend(note,80,82,w,36);
            String trace=t.getString("trace");
            ink(g,servicing?trace:footnote(trace),x,121,w,red);
            extend(t.getString("guidance"),19,73,58,54);
        }
        if(built && t.contains("mount"))footer(g,t.getString("mount"),HAZARD);
        else if(built && t.contains("lineHint"))footer(g,t.getString("lineHint"),HAZARD);
        if(!built)paragraph(g,"Доступен только просмотр. Управление осталось у хозяина.",20,149,239,3,PAPER);
    }
    private void paragraph(GuiGraphics g,String value,int x,int y,int width,int lines,int color){
        int height=lines*10;
        if(font.width(value)>width || value.indexOf('\n')>=0)extend(value,x,y,width,height);
        Dials.rows(g,font,value,x,y,width,height,color,false);
    }
    private void extend(String text,int x,int y,int width,int height){
        if(!drawingButton){x+=leftPos;y+=topPos;}
        if(mouseX>=x-2 && mouseX<x+width+2 && mouseY>=y-2 && mouseY<y+height+2)extended=text;
    }
    private String faceCaption(int id){
        var t=menu.panel;
        if(menu.type.trap())return switch(id){
            case SWITCH -> t.getBoolean("on")?"Снять с охраны":"Взвести";
            case MODE -> t.getString("mode");
            case CHANNEL -> "Линия";
            case TEST -> "Показать зону";
            case SUPPLY -> "Взять краску";
            case PERMIT -> t.getInt("guest")>0?"Отозвать":"Допуск";
            default -> null;
        };
        if(menu.type==DAMPER || menu.type==GRILLE)return id==SWITCH?"Перевести рукоять":null;
        if(id==SERVICE)return servicing?"Назад":"Сервис";
        if(id==CHANNEL)return "Линия";
        if(menu.type==BLOWER)return switch(id){
            case 101 -> "Порции · "+(t.getInt("airLimit")==0?"весь бак":t.getInt("airLimit"));
            case 102 -> t.getBoolean("airRecover")?"С возвратом":"Без возврата";
            case 103 -> "Снять фильтр";
            case 104 -> "Взять порции";
            case 105 -> t.getBoolean("shaft") && !t.getBoolean("shaftReady")?"Вал стоит":
                t.getBoolean("shaftFeeds")?"Закрыть смесь":"Вытянуть всё";
            default -> null;
        };
        if(!menu.type.turret())return null;
        return switch(id){
            case SWITCH -> t.getBoolean("on")?"Снять":t.getInt("function")==0?"Запустить":"Взвести";
            case TEST -> "Показать сектор";
            case TILT -> "Ширина сектора";
            case LEFT -> "‹ Влево";
            case RIGHT -> "Вправо ›";
            case DRIVE -> "За рычаги";
            case SUPPLY -> menu.type==TORCHJET?"Снять топливо":"Вынуть заряды";
            case RESET -> "Сброс следа";
            case PUFF -> menu.type==DUMMY?"Проверить":menu.type==SQUALL?"Продувка":"Проба";
            default -> null;
        };
    }
    private String faceHelp(int id,String fallback){
        if(menu.type.trap())return switch(id){
            case SWITCH -> "Сначала проверь проход. Если кто-то стоит у прибора, дождись, пока он отойдёт.";
            case MODE -> "Сравни три способа запуска. После смены режима снова взведи прибор.";
            case CHANNEL -> "Для команды от датчика соедини его с прибором и выставь один номер. После смены линии взведи прибор заново.";
            case PERMIT -> "Гость увидит показания. Этот прибор его пропустит. Проверь допуск к остальным секциям.";
            case TEST -> "Показать границу возле прибора. Показ видишь только ты. Механизм останется в текущем положении.";
            case SUPPLY -> "Сними с охраны, чтобы вернуть неиспользованные порции в рюкзак.";
            default -> fallback;
        };
        if(menu.type==BLOWER)return switch(id){
            case 101 -> "Сколько порций разрешено выпустить за одно включение. Каждая делится между открытыми решётками.";
            case 102 -> "Улавливать часть однородной смеси при вытяжке. Нужен фильтр.";
            case 103 -> "Забрать фильтр из остановленной машины с оставшимся ресурсом.";
            case 104 -> "Вернуть запечатанные порции в инвентарь.";
            case MODE -> "Режим работы. Для выпуска смеси выбери «Подача». Дозу за один пуск задай в сервисе.";
            case 105 -> menu.panel.getBoolean("shaft")?
                "Перекрывает смесь. Чтобы вытянуть остатки, вал Create должен тянуть из комнаты.":
                "Перекрыть подачу и включить вытяжку.";
            default -> fallback;
        };
        if(!menu.type.turret())return fallback;
        return switch(id){
            case TEST -> "Увидеть границы сектора и места, где мешает укрытие. Этот замер не расходует заряды.";
            case TILT -> "Изменить ширину сектора. Сначала сними установку с охраны.";
            case LEFT,RIGHT -> "Повернуть основание на четверть оборота. Сначала отключи установку.";
            case DRIVE -> "Монтажный ключ в основную руку. Встань за тумбой и возьми рычаги. Держи прицел на чужом игроке до щелчка и нажми ПКМ. Чтобы выйти, смени предмет.";
            case SUPPLY -> menu.type==TORCHJET?"Сними с охраны и подойди с тыла. Вернутся только целые огненные заряды.":
                "Сними установку с охраны. Подойди сзади и забери оставшиеся заряды.";
            case RESET -> "Убрать отметку о срабатывании на корпусе.";
            case PUFF -> menu.type==DUMMY?"Встань сзади и взведи пружину. Панель закроется, чтобы было видно флажок.":
                menu.type==SQUALL?"Проверить поток или рассеять дым без толчка.":"Проверить механику без боевого выстрела.";
            case PERMIT -> "Выдай только нужное право. Разовая загрузка и просмотр не защищают от огня.";
            default -> fallback;
        };
    }

    void build(){
        turning=false;
        reading.reset();
        setFocused(null);
        clearWidgets();
        addRenderableWidget(Handbook.ribbon(this));
        built=menu.panel.getBoolean("owner");
        footsteps=menu.type==BELL && menu.panel.getBoolean("cam");
        if(footsteps && dial==SettingDial.FUNCTION)dial=0;
        manualPost=manual();
        choosing=menu.panel.getBoolean("choose");
        routing=menu.type==PATROL && built && menu.panel.getBoolean("plan");
        if(!built || routing || choosing || jammed())dial=0;
        if(dial!=0){positions();return;}
        if(!canName())naming=false;
        if(naming){labelControls();return;}
        if(canName())key(PLATE,menu.type.trap()?203:147,8,66);
        if(routing){
            key(ROUTE,13,175,125);key(TEST,139,175,130);return;
        }
        if(choosing){
            pan=stream=sheet=false;
            if(menu.panel.contains("assignable"))key(ASSIGN,23,106,234);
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
            inTray=menu.panel.getBoolean("trayFull");
            autoChannel=menu.panel.getInt("autoChannel");
            pan=controls();stream=image!=null;keys=menu.panel.getInt("keys");
            key(NEXT,211,34,59);key(QUALITY,211,56,59);
            if(!pan)for(int i=0;i<keys;i++)key(CARD+i,211,78+22*i,59);
            if(!built)return;
            if(pan) {
                key(LEFT,211,78,29);key(RIGHT,241,78,29);
                key(TILT,211,100,59);key(ZOOM,211,122,59);key(DRIVE,211,144,59);
            }
            key(ON_CALL,13,145,78);
            if(sheet)key(PRINT,92,145,47);
            key(inTray?EJECT:autoChannel>0?AIM_TRAY:EXPOSE,140,145,67);
            key(SWITCH,13,170,75);key(CHANNEL,89,170,72);key(PERMIT,162,170,108);
            return;
        }
        if(!built)return;
        if(menu.type.trap() || menu.type.turret() || menu.type.air()){faceKeys();return;}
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
            key(ROUTE,13,165,43);key(TEST,57,165,45);key(DELAY,103,165,44);key(RESET,148,165,54);key(PERMIT,203,165,66);
            return;
        }
        if(menu.type==HORN){
            key(DELAY,13,165,77);key(RESET,91,165,102);key(PERMIT,194,165,75);
            return;
        }
        if(footsteps){key(SUPPLY,13,165,102);key(PERMIT,116,165,153);return;}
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
        if(menu.type==BELL && footsteps!=menu.panel.getBoolean("cam") ||
           manualPost!=manual() || routing!=menu.panel.getBoolean("plan") || choosing!=menu.panel.getBoolean("choose") || built!=menu.panel.getBoolean("owner") || menu.type==VIEWER && (inTray!=menu.panel.getBoolean("trayFull") || autoChannel!=menu.panel.getInt("autoChannel") || sheet!=menu.panel.getBoolean("paper") || pan!=controls() || stream!=(image!=null) || keys!=menu.panel.getInt("keys")))build();
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        mouseX=mx;mouseY=my;extended=null;
        super.render(g,mx,my,partial);
        if(!reading.ready(mx,my))return;
        if(!naming && dial==0 && !choosing && menu.type!=NOTICES && isHovering(218,10,53,16,mx,my))
            PowerScreen.units(g,font,mx,my);
        if(extended!=null)g.renderTooltip(font,font.split(Component.literal(extended),Math.min(246,width-34)),mx,my);
    }
    private String caption(int id) {
        var t=menu.panel;
        if(menu.type.trap() || menu.type.turret() || menu.type.air()){
            String face=faceCaption(id);
            if(face!=null)return face;
        }
        if(id==PLATE)return "Зона";
        if(id==QUIT_LABEL)return "Назад";
        if(id==SAVE_LABEL)return nextName.isBlank()?"Без названия":"Подписать";
        if(id==ERASE_LABEL)return "Стереть";
        if(id>=PEER && id<PEER+4)return presets[id-PEER];
        if(id==LEAVE)return "Назад";
        if(id==ON_WRENCH)return "На ключ";
        if(id==APPLY)return selectedPosition==current()?"Без изменений":noSupply()?"Подача закрыта":"Применить";
        if(position(id)){
            if(dial==SettingDial.LINE && id-dial==current())return menu.panel.getString("zone");
            return positionName(id-dial);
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
            case PRINT -> "Снимок";
            case ON_CALL -> "По тревоге";
            case AIM_TRAY -> "К автокадру";
            case EXPOSE -> "Автокадр";
            case EJECT -> "Снять лист";
            case LEFT -> "‹";
            case RIGHT -> "›";
            case QUALITY -> switch(t.getInt("quality")){case 0->"Экономно";case 2->"Чётко";default->"Норма";};
            case DRIVE -> switch(t.getInt("drive")){case 1->"Обход";case 2->"Входы";default->"Вручную";};
            case TILT -> "Наклон";
            case ZOOM -> "Оптика";
            case DELAY -> menu.type==ESCAPE?"Ветка · "+t.getString("cut"):
                (menu.type==PATROL?"":"Время ")+t.getInt("range")+" с";
            case RESET -> menu.type==SEQUENCER?"Сброс":menu.type==HORN?
                t.getBoolean("hushed")?"Приглушено":"Убрать звук":t.getBoolean("alarmLive")?"Снять":"Принять";
            case FLOOD -> t.getBoolean("survey")?"Отмена":t.getBoolean("drain")?"Идёт слив":t.getBoolean("flood")?"Осушить":"Затопить";
            case ROOM -> t.getBoolean("refill")?"Долить":"Замер";
            case HEIGHT -> "+";
            case LOWER -> "−";
            case SUPPLY -> menu.type==BELL?"Снять кулачок":menu.type==DIFFUSER?"Заправка":"Магазин";
            case PUFF -> t.getBoolean("spray")?"Закрыть":"Выпуск";
            case PIPE -> t.getBoolean("pipe")?"Впуск открыт":"Впуск закрыт";
            case TEST -> menu.type==TRIP?"Проба цепи":routing?"Пробный звонок":menu.type==PATROL?"Проба":"Охват";
            case PERMIT -> menu.type==SLUICE || menu.type==DIFFUSER?(t.getInt("guest")>0?"Снять":"Гости"):t.getInt("guest")>0?"Отозвать":"Допуск";
            case CYCLE -> t.getString("near").isBlank()?"Искать":"Другой ›";
            case ISSUE -> t.contains("joint")?"Поручить":t.getBoolean("pass")?"Дать проход":t.contains("order")?"Заказать":"Разрешить";
            case ASSIGN -> t.contains("joint")?"Муфта · "+t.getString("joint")+"  ›":
                t.getBoolean("pass")?"Безопасный проход  ›":!t.getBoolean("assignable")?"Только просмотр":
                t.contains("order")?"Загрузка · "+t.getString("order")+"  ›":"Доступ · просмотр  ›";
            case BACK -> "Назад";
            default -> "";
        };
    }
    private boolean fixedMode(){return footsteps || menu.type==DUMMY || menu.type==LENS || menu.type==DISPATCH;}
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
        brass.slip(g,14,33,253,120);
        g.fill(14,33,267,51,0xff915135);
        ink(g,"ВРЕМЕННЫЙ ДОПУСК   /   "+t.getInt("term")+" мин",23,38,235,PAPER);
        ink(g,name.isBlank()?"Некого выбрать":name,23,58,235,0xff382a20);
        for(int x=23;x<259;x+=5)g.fill(x,71,x+3,72,0xffae8765);
        String scope=switch(menu.type){
            case VIEWER -> "Обзор всех камер этой линии без управления объективом.";
            case PATROL -> "Только показания поста и его недавний журнал.";
            case SNARE,SENTRY,DROP_FLOOR,SHOVE,PAINT_JET,CUT_GATE,TINES -> "Показания прибора. Именно этот прибор пощадит гостя.";
            case SLUICE -> "Уровень воды и состояние клапана. Только чтение.";
            case DIFFUSER -> "Показания колбы. Смесь подействует и на гостя!";
            case WATCH -> "Показания. В режиме «Чужой шаг» глаз пропустит гостя.";
            default -> "Только показания этого прибора. Дверь и сейф останутся закрыты.";
        };
        if(t.getBoolean("pass"))scope="Здесь и у связанной охраны в секторе. За его пределами защита закончится.";
        else if(t.contains("joint"))scope="Один стык. Ремкомплектом по корпусу. Без управления, чтения и защиты.";
        else if(t.contains("order"))scope="Загрузка с руки один раз. Без просмотра, управления и защиты от охраны.";
        Dials.rows(g,font,scope,23,75,229,29,BLACK,false);
        boolean delivery=t.contains("assignable");
        if(!delivery)ink(g,"Действует только на этом приборе.",23,115,233,0xff5d3b2b);
        String note=name.isBlank()?"Встаньте рядом, в поле зрения.":"Сверьте имя перед выдачей.";
        if(delivery && !name.isBlank()){
            if(t.getBoolean("pass"))note="Без доступа к дверям, сейфу и управлению.";
            else if(t.getBoolean("unavailable"))note="Заявка устарела · выбери заново.";
            else if(t.contains("joint"))note="После ремонта подай питание сам.";
            else if(menu.type.detector())note="Для ремонта отключи прибор у обрыва.";
            else if(!t.getBoolean("assignable"))note="Заказ · снимите взвод, проверьте место.";
            else if(t.contains("order"))note="Взвод или смена режима отменят заказ.";
            else note="Для разовой загрузки смените доступ.";
        }
        ink(g,note,23,133,233,0xff77382b);
    }
    private void push(int action){
        if(action==SERVICE){servicing=!servicing;build();return;}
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
            if(dial==0 || selectedPosition<0 || selectedPosition==current() || jammed() || noSupply())return;
            action=dial+selectedPosition;
            dial=0;build();
        }
        if(menu.type==SLUICE && menu.panel.getBoolean("full") && !choosing)
            action=switch(action){case HEIGHT->RISE;case LOWER->FALL;case ROOM->TOP_UP;default->action;};
        if(action==ISSUE && menu.panel.contains("confirm"))action=menu.panel.getInt("confirm");
        if((action==PUFF && menu.type==DUMMY || action==TEST && menu.type==DIFFUSER) && minecraft!=null)
            TheatreCues.preparation(menu,action,net.minecraft.client.gui.screens.Screen.hasShiftDown());
        if(minecraft!=null && minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
        if(action==TEST && menu.type!=PATROL && menu.type!=TRIP && !menu.type.turret() ||
            action==PUFF && menu.type==DUMMY && menu.panel.getBoolean("live"))onClose();
    }
    // Issued text only, mirrored in the scrollable handbook for this menu.
    void describe(java.util.Set<String> into){
        var t=menu.panel;
        into.add(t.getString("status"));
        into.add(t.getString("lineHint"));
        if(menu.type.hydraulic()){
            if(t.getInt("measure")>t.getInt("reserve"))into.add(t.getString("shortfall"));
            into.add(t.getString("result"));
        }else if(menu.type.trap()){
            into.add(TrapCard.heading(menu.type,t));into.add(TrapCard.instruction(menu.type,t));
        }else if(menu.type.turret() || menu.type.air()){
            into.add(t.getString("guidance"));into.add(t.getString("trace"));
        }else if(menu.type==VIEWER)into.add(t.getString("trayHint"));
        else if(menu.type!=LAST_SEAL && menu.type!=NOTICES){
            String s=tip();
            if(!s.startsWith("power.frostbases."))into.add(s);
        }
    }
    private String tip(){
        if(menu.type==HORN)return menu.panel.getBoolean("hushed")?
            "До конца этой тревоги горит только лампа. Следующий вызов снова будет слышен.":
            "Убери звук до конца вызова или выбери «Только свет» для постоянной тишины.";
        if(menu.type==ESCAPE){
            if(menu.panel.contains("washTip"))return menu.panel.getString("washTip");
            if(menu.panel.contains("lineHint"))return menu.panel.getString("lineHint")+". Рукоять работает и вручную.";
            return "Потяни рукоять, чтобы закрыть соседнюю дверь и отключить выбранную ветку щитка.";
        }
        if(menu.type==BELL)return menu.panel.getBoolean("cam")?"Кулачок имитирует шаги. Потяни кольцо для пробы. Для обычного звона нажми «Снять кулачок».":"Нажми по чаше, чтобы проверить звук. Для проверки проводки выбери «Проба цепи» на концевике у двери.";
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
        if(font.width(text)>width)extend(text,x,y,width,10);
        Dials.line(g,font,text,x,y,width,color,false);
    }
    @Override protected void renderBg(GuiGraphics g,float delta,int mx,int my){
        g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
        Dials.back(g,dial!=0 || naming || choosing || routing?deck:panel,0,0,imageWidth,imageHeight);
        var t=menu.panel;
        if(dial!=0){dialPlate(g);g.pose().popPose();return;}
        if(naming){labelCard(g);g.pose().popPose();return;}
        ink(g,title.getString(),17,14,menu.type.trap()?(canName()?183:246):canName()?127:192,PAPER);
        if(choosing){passCard(g);g.pose().popPose();return;}
        if(menu.type==NOTICES){
            ink(g,t.getInt("posted")+" / "+t.getInt("limit"),222,14,48,BRASS);
            if(composing)draft(g);else slips(g);g.pose().popPose();return;
        }
        if(menu.type.trap()){trapPage(g);g.pose().popPose();return;}
        ink(g,t.getInt("cost")+" FE/т",222,14,48,BRASS);
        if(menu.type.air() || menu.type.turret()){facePage(g);g.pose().popPose();return;}
        if(routing){route(g);g.pose().popPose();return;}
        if(menu.type.hydraulic()){sluice(g);g.pose().popPose();return;}
        if(menu.type==LAST_SEAL){irreversible(g);g.pose().popPose();return;}
        if(menu.type==VIEWER){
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
                brass.bulb(g,154,40,Dials.GREEN);
                ink(g,"В эфире",162,37,40,GOOD);
                g.fill(14,131,206,143,0x9a041413);
                ink(g,t.getString("lens")+"    "+t.getInt("angle")+"° / "+t.getInt("tilt")+"°",18,133,180,GOOD);
            } else {
                for(int y=40;y<140;y+=4)g.fill(15,y,205,y+1,0xff1a2529);
                brass.bulb(g,110,66,Dials.RED);
                Dials.rows(g,font,image!=null?"Сигнал устарел":t.getString("video"),23,74,174,25,HAZARD,true);
            }
            if(!built)ink(g,t.getString("zone"),16,152,103,PAPER);
            if(valid && t.contains("callAge")){
                String call="Вызов · "+t.getInt("callAge")+" с";
                g.fill(14,48,23+font.width(call),60,0xde54221a);
                ink(g,call,18,50,94,0xffffd797);
            }
            if(!sheet){
                String feedback=valid && t.contains("sheet")?t.getString("sheet"):valid?t.getString("video"):"Нет кадра";
                if(built){
                    String shortNote=switch(feedback){
                        case "Кадр готов"->"Готово";case "Нужен чистый лист"->"Нужен лист";
                        case "Освободите слот"->"Освободи место";default->feedback;
                    };
                    brass.slip(g,92,145,47,21);
                    Dials.rows(g,font,shortNote,95,146,41,18,valid?0xff205743:0xff9d3724,true);
                    extend(feedback,92,145,47,21);
                }else ink(g,feedback,147,152,112,valid?GOOD:HAZARD);
            }
            if(!built){
                int left=t.getInt("remaining");
                ink(g,"До конца допуска · "+(left/60)+" мин "+left%60+" с",17,172,244,BRASS);
            }
            String advice=!built?"Допуск · только просмотр":t.getBoolean("incoming")?
                "Канал вернёт ручное управление":"Для снимка · бумага в рюкзаке";
            if(built && valid){
                if("Кадр готов".equals(t.getString("sheet")))advice="Снимок в рюкзаке · ПКМ по нему в воздухе";
                else if(t.getBoolean("incoming"))advice="Тревога выбирает камеру · «Канал» вернёт ручной выбор";
                else if(sheet)advice="Лист на снимок · выцветет через "+t.getInt("printLife")+" мин";
                else if(t.contains("sheet"))advice=switch(t.getString("sheet")){
                    case "Нужен чистый лист"->"Для снимка положи в рюкзак чистую бумагу";
                    case "Освободите слот"->"Освободи одну ячейку для отпечатка";
                    case "Кассета занята"->"Кассета заполнена · нужен свободный кадр";
                    default->"Следующий снимок · "+t.getString("sheet").toLowerCase(java.util.Locale.ROOT);
                };
            }
            if(built && valid && autoChannel>0 && !"Кадр готов".equals(t.getString("sheet")))
                advice="Автокадр на камере "+autoChannel+" · "+t.getString("autoLabel");
            if(built && !t.getString("trayHint").isBlank())advice=t.getString("trayHint");
            boolean marked=t.contains("mark") && !inTray;
            footer(g,marked?t.getString("mark")+" · сброс ПКМ тестером":sheet?advice:footnote(advice),marked?HAZARD:0xffcbd6c3);
            if(valid && built)PrivatePrint.render(menu,g,delta);
            g.pose().popPose();return;
        }
        boolean local=menu.type==TRIP || menu.type==BELL;
        readings(g,local);
        if(menu.type==PATROL)journal(g);
        else operatingCard(g);
        if(!built){
            ink(g,"Гостевой доступ · только показания",20,151,240,PAPER);
            int left=t.getInt("remaining");
            ink(g,"До конца · "+left/60+" мин "+left%60+" с",20,169,240,BRASS);
        }
        boolean warn=t.contains("lineHint") && menu.type!=ESCAPE;
        String note=warn?t.getString("lineHint"):t.contains("mount")?t.getString("mount"):
            t.contains("mark")?t.getString("mark")+" · сброс ПКМ тестером":"";
        footer(g,footnote(note),warn || t.contains("mark")?HAZARD:0xffced7cf);
        g.pose().popPose();
    }
    private void footer(GuiGraphics g,String text,int color){
        if(text.isBlank())return;
        g.fill(12,190,270,202,brass.shade);
        ink(g,text,17,192,248,color);
    }
    private void readings(GuiGraphics g,boolean local){
        var t=menu.panel;
        String state=t.getString("status"),zone=t.getString("zone");
        boolean fault=t.getBoolean("warn"),on=t.getBoolean("on"),live=t.getBoolean("live") || menu.type.mechanical();
        int light=fault || on && !live?Dials.RED:on?Dials.GREEN:Dials.OFF;
        brass.bulb(g,23,42,light);
        int hue=light==Dials.RED?HAZARD:on?GOOD:PAPER;
        if(local){
            if(font.width(state)>230)paragraph(g,state,32,37,229,2,hue);
            else{
                ink(g,zone,32,38,227,PAPER);
                ink(g,state,21,51,240,hue);
            }
            return;
        }
        int name=font.width(zone);
        if(name+font.width(state)<=215){
            ink(g,zone,32,38,Math.max(1,name),PAPER);
            ink(g,state,261-font.width(state),38,Math.max(1,font.width(state)),hue);
        }else{
            ink(g,state,32,38,228,hue);
            extend(zone+" · "+state,20,36,241,12);
        }
        int amount=t.getInt("nodes"),total=t.getInt("total");
        String what=menu.type.camera()?"Экраны":"Датчики";
        if(t.contains("capacity")){
            total=t.getInt("capacity");amount=t.getInt("charge");
            what=menu.type==DIFFUSER?"Порции":menu.type==SENTRY?"Снежки":"Петли";
        }else if(menu.type==SEQUENCER || menu.type==ESCAPE){
            total=15;amount=t.getInt("output");what="Выход";
        }
        if(total>0){
            brass.bar(g,19,49,94,10,amount,total,brass.highlight);
            ink(g,what+" · "+amount+" из "+total,120,51,139,0xffcadfd9);
        }else ink(g,menu.type.camera()?"Подключи видеопост":"Нет датчиков на линии",21,51,237,0xffcadfd9);
    }
    private void journal(GuiGraphics g){
        brass.slip(g,15,68,252,66);
        g.fill(34,70,35,131,0x899f684c);
        var t=menu.panel;
        for(int i=0;i<5;i++){
            int y=72+12*i;
            g.fill(21,y+9,262,y+10,0x367f7854);
            var text=t.getString("row"+i);
            if(i==0 && text.isEmpty())text="Журнал пуст. Проверь датчик.";
            ink(g,Integer.toString(i+1),23,y,9,0xff874e32);
            ink(g,text,40,y,219,BLACK);
        }
    }
    private void operatingCard(GuiGraphics g){
        card(g);
        var t=menu.panel;
        int x=82,w=178,brown=0xff633621,red=0xff912e20;
        String full=tip(),shortNote=full;
        if(menu.type==DIFFUSER)shortNote=full.replace(" Одно работающее сопло расходует одну порцию.","");
        if(menu.type==SENTRY)shortNote="Вложи снежки. Услышав хлопок, шагни вбок или подними щит.";
        if(menu.type==SNARE)shortNote="Вставь нить. Петлю можно перепрыгнуть или перерезать кусачками.";
        if(menu.type==DISPATCH)shortNote="Провод идёт к посту. Проверь номер у радиомодуля датчика. На приёмнике выбери «Пост».";
        Dials.rows(g,font,shortNote,x,72,w,36,BLACK,false);
        extend(full,19,71,244,36);
        String line1="",line2="";
        int last=brown;
        switch(menu.type){
            case TRIP->{
                line1="Кнопка снизу включает охрану";
                line2="Ток не нужен";
            }
            case BELL->{
                line1=footsteps?"Кулачок отводит боёк от чаши":"Пустой рукой по чаше · проба";
                line2=footsteps?"Снять можно после остановки":"Работает без питания";
            }
            case HORN->{
                line1=t.getBoolean("postClock")?"Время задаёт пост":"Прямой вызов · "+t.getInt("range")+" с";
                line2=!t.getBoolean("on")?"Рупор отключён":!t.getBoolean("live")?"Проверь питание":
                    t.getBoolean("hushed")?"Следующий вызов будет слышен":
                    t.getInt("function")==1?"Горит только лампа":
                    t.getBoolean("alarmLive")?"Кнопка уберёт звук до отбоя":"Первый сигнал, ответ и пауза";
            }
            case ESCAPE->{
                line1=t.getString("stock");
                line2="Рукоять · спуск и возврат";
            }
            case PERISCOPE->{
                w=80;line1="Предел ±60°";line2="Привод ›";
            }
            case DIFFUSER->{
                line1=switch(t.getInt("function")){
                    case 1->"Импульс на корпус";case 2->"По тревоге линии";case 3->"Нужны два датчика";
                    default->"Правое колесо · пуск";
                };
                line2=t.getBoolean("lair")?"Заденет своих! Срежь тягу кусачками":"Вне базы действует на монстров";
                last=red;
            }
            case SNARE,SENTRY->{
                line1="Смена цели снимет взвод";
                line2=t.contains("order")?"Заказ не защищает от охраны":"Против игроков · на своей базе";
                last=red;
            }
            case SEQUENCER->{
                int pins=t.getInt("pins");
                for(int i=0;i<3;i++){
                    int a=x+i*60;
                    boolean on=(pins&(1<<i))!=0;
                    brass.bulb(g,a+4,114,on?Dials.GREEN:Dials.OFF);
                    ink(g,(i==0?"Слева":i==1?"Справа":"Пост")+(on?" +":" −"),a+11,110,48,BLACK);
                }
                line2="Режим задаёт порядок входов";
            }
            default->{
                line1=t.contains("rf")?t.getString("rf"):"";
                if(t.contains("routes")){
                    int links=t.getInt("routes");
                    String peer=menu.type.camera()?"Датчиков":"Камер";
                    line2=links>0?peer+" в паре · "+links:
                        t.getInt("partners")>0 && t.getBoolean("live")?"Для пары выбери общую зону":
                        t.getInt("partners")==0?peer+" на линии нет":"Нет активной пары";
                    if(links>0)last=0xff285740;
                }
            }
        }
        ink(g,line1,x,110,w,brown);
        ink(g,line2,x,122,w,last);
    }
    private void slips(GuiGraphics g){
        var t=menu.panel;
        for(int i=0;i<3;i++){
            int y=33+33*i;
            boolean paper=!t.getString("msg"+i).isEmpty();
            if(!paper){
                if(i==0){
                    g.fill(27,y+4,255,y+27,0xaa3e2d25);
                    Dials.line(g,font,"Здесь может быть твой первый заказ",32,y+12,215,PAPER,true);
                }
                continue;
            }
            int left=i==1?18:14;
            g.fill(left+2,y+2,left+252,y+32,0x71442d19);
            brass.slip(g,left,y,251,31);
            brass.bulb(g,left+9,y+6,i==0?Dials.RED:i==1?Dials.AQUA:Dials.AMBER);
            ink(g,t.getString("who"+i),left+16,y+3,174,0xff783b24);
            ink(g,t.getInt("left"+i)+" мин",left+199,y+3,46,0xff78472f);
            String message=t.getString("msg"+i);
            Dials.rows(g,font,message,left+7,y+12,236,18,BLACK,false);
            if(font.width(message)>236)extend(message,left,y,251,31);
        }
        String draft=t.getString("draft");
        String hint=t.getString("tip");
        String status=!hint.isBlank() && (draft.isBlank() || t.getInt("wait")>0)?hint:
            draft.isBlank()?t.getBoolean("blank")?"Чистый лист в рюкзаке · можно писать":"Чтобы оставить записку, принеси бумагу":"Готовый лист · "+draft;
        g.fill(13,132,269,151,brass.shade);
        Dials.rows(g,font,status,16,133,250,18,PAPER,true);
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
            brass.bulb(g,23,y+6,switch(state){case 1->Dials.GREEN;case 2->Dials.RED;case 3->Dials.AQUA;default->Dials.OFF;});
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
        int head=t.getInt("depth"),volume=t.getInt("volume"),reserve=t.getInt("reserve");
        brass.glass(g,22,43,22,46,motor?Dials.ratio(head,8):Dials.ratio(water,t.getInt("tank")),motor?0xffb98a46:0xff2788ae);
        extend(motor?"Высота подъёма · "+cells(head):"В этом баке · "+t.getString("stock"),19,40,28,52);
        boolean measuring=busy && wanted>0 && !t.getBoolean("survey");
        brass.gauge(g,210,38,1,measuring?Dials.ratio(wet,wanted):Dials.ratio(reserve,volume));
        extend(measuring?"Залив · "+wet+" из "+wanted+" вёдер":"Общий запас · "+reserve+" из "+volume+" вёдер",207,37,54,30);
        ink(g,motor?"Напор · "+cells(head):tank?"Бак · "+t.getString("stock"):
            "Вода · "+t.getString("quantity")+" / "+buckets(volume),53,43,150,0xffa4e7ef);
        String state=!busy && !motor && !tank && t.getInt("measure")>reserve?"Наполни баки":t.getString("status");
        ink(g,state.replace(" бл."," блоков"),53,56,150,t.getBoolean("live") || t.getBoolean("full") || tank?PAPER:HAZARD);
        String action=tank?"Под возврат · "+t.getString("occupied")+" вёдер":motor?
            "При подаче · "+t.getInt("power")+" FE/т":busy && !t.getBoolean("survey")?
            t.getBoolean("full")?"В зале · "+buckets(wet)+" · "+cells(t.getInt("surface")):
            "В зале · "+wet+" / "+buckets(wanted):"Глубина · "+depth+" из "+head+" блоков";
        ink(g,action,53,69,207,BRASS);
        ink(g,"Баков "+t.getInt("cisterns")+"   Насосов "+units+"   Затворов "+t.getInt("outlets"),53,82,207,edge);
        if(tank || motor){
            brass.slip(g,15,104,252,48);
            ink(g,t.getInt("outlets")==0?"Приставь корпус к затвору или его бакам":
                "В системе · "+reserve+" из "+volume+" вёдер",21,110,239,0xff773620);
            ink(g,motor?"Насос поднимает воду ещё на блок":"Ведро в руку или труба с водой сверху",21,123,239,BLACK);
            ink(g,motor?"Подведи ток сзади или снизу":"Для возврата оставь бак подключённым",21,136,239,BLACK);
            return;
        }
        int measured=t.getInt("measure");
        if(!busy && measured>0){
            int deficit=measured-t.getInt("reserve"),tanks=t.getInt("shortTanks");
            ink(g,deficit>0?t.getString("shortfall"):"Запаса хватает на отсек · "+buckets(measured),16,104,252,deficit>0?HAZARD:GOOD);
            String next=depth>t.getInt("depth")?"Нужен дополнительный насос":
                tanks>0?(tanks==1?"Нужен ещё один бак":"Дополнительных баков · "+tanks)+"   Всего "+buckets(measured):
                "При "+t.getInt("peak")+" FE/т залив ≈ "+t.getInt("seconds")+" с";
            ink(g,footnote(next),16,118,252,PAPER);
            return;
        }
        String tip=t.getString("result");
        if(!busy && tip.isBlank() && t.contains("lineHint"))tip=t.getString("lineHint");
        if(tip.isBlank())tip=t.getBoolean("survey")?"Измеряем объём свободного пространства":
            t.getBoolean("full")?t.getBoolean("refill")?"Проверь стены и долей до "+depth+(depth==1?" блока":" блоков"):
                "Кнопки − и + меняют уровень на один ряд":
            busy?"Перекрыть спереди · слив сзади":
            t.getInt("reserve")==0?"Наполни баки из ведра или трубы сверху":switch(t.getInt("function")){
                case 1->"Импульс начнёт залив. Слив вручную";
                case 2->"Начнёт при тревоге на этой линии";
                case 3->"Нужны два датчика на этой линии";
                default->"Сначала измерь, сколько воды войдёт";
            };
        ink(g,tip,16,104,252,PAPER);
        String sub=t.contains("rim")?t.getString("rim"):t.getBoolean("survey")?"Проверка пола и стен, слой за слоем":
            t.getBoolean("drain")?"Вода возвращается самотёком":
            t.getBoolean("full")?t.getInt("loss")>0?"Утечка · "+buckets(t.getInt("loss"))+" за цикл":"Осушение с сухой стороны":
            busy?"Под нагрузкой насосов · "+t.getInt("delivery")+" из "+units:
            "Нужен ряд воздуха · высота от "+(depth+1)+" блоков";
        ink(g,footnote(sub),16,118,252,t.contains("rim")?HAZARD:GOOD);
        if(!built)ink(g,"Только просмотр",16,152,246,edge);
    }
    private void irreversible(GuiGraphics g){SealPanel.draw(g,font,menu.panel);}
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
                case CHANNEL -> "Показать приборы по линиям. Смена номера отзовёт допуск. С монтажным ключом можно взять настройку с собой.";
                case ON_WRENCH -> !Part.SPANNER.is(minecraft.player.getMainHandItem())?
                    "Возьми монтажный ключ в основную руку и открой линию ещё раз.":
                    selectedPosition!=current()?"Сначала примени выбранный номер.":
                    "Взять текущий номер и подпись зоны. ПКМ по своим приборам рядом. Пустая подпись сохраняет имя приёмника. Shift + ПКМ отменяет.";
                case PLATE -> "Задать имя. Для вызова по тревоге выбери одинаковую зону у камеры и датчика.";
                case MODE -> footsteps?"Сними кулачок, чтобы вернуть удары по чаше.":fixedMode()?"":"Сравнить режимы. До подтверждения ничего не изменится.";
                case DELAY -> menu.type==ESCAPE?"Какую ветку отключить при сбросе.":menu.type==PATROL || menu.type==HORN?"Сколько секунд звучит тревога. Выбери время и нажми «Применить».":"Задать время для выбранного режима.";
                case ROUTE -> routing?"Вернуться к записям.":"Какие приборы подключены к этому посту и что им мешает.";
                case TEST -> menu.type==TRIP?"Проверить створку и проводку. Откликнутся только звонки, без запуска тревоги.":menu.type==PATROL?"Пробный звонок без боевой команды. Сам стихнет.":"Закрыть панель и показать границы действия только вам.";
                case DRIVE -> "Вручную, обход сектора или управление сбоку редстоуном. Поворот стрелкой вернёт ручной режим.";
                case NEXT -> "Следующая камера. Возврат к ручному управлению.";
                case QUALITY -> "Нажми, чтобы сменить качество картинки. В режиме «Экономно» камера передаёт меньше деталей и реже обновляет кадр.";
                case PRINT -> "Потратить лист на один снимок. Его сможет рассмотреть любой, кто получит отпечаток.";
                case AIM_TRAY -> "Перейти к камере "+autoChannel+" с работающим датчиком. Бумага останется в сумке. На нужной камере нажми «Автокадр», чтобы вложить один лист.";
                case EXPOSE -> "Вложить лист для одного снимка по тревоге. Датчик и камера должны быть на одной линии. Если камер несколько, дай датчику и нужной камере одинаковое имя. Готовый снимок можно забрать из лотка.";
                case EJECT -> "Забрать лист из приёмного лотка, пока его не унесли.";
                case ON_CALL -> "Включи, чтобы пост сам переключался на камеру, откуда за последние 10 секунд пришла тревога. На линии с несколькими камерами дай датчику и нужной камере одинаковое имя. Показывается прямой эфир.";
                case RESET -> menu.type==PATROL?"Во время тревоги останавливает вызов. В покое запоминает число датчиков.":menu.type==HORN?"Заглушить этот рупор до следующей тревоги. Свет и передатчик продолжат работать.":"Сбросить память реле.";
                case SWITCH -> menu.type.guard()?"Сначала вставьте заряд и выберите цель.":"Включение и выключение прибора.";
                case FLOOD -> "Чтобы вернуть воду в баки, встань у заднего вентиля на сухой стороне. Ток для слива не нужен.";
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
                case ASSIGN -> "Выключи прибор. Для загрузки освободи место и закрой подачу. Для монтажа нужна своя разомкнутая муфта на проводе сзади или снизу.";
                default -> "";
            };
            if(menu.type==SLUICE && id==SWITCH && menu.panel.getBoolean("pumping"))
                help="Пауза остановит насосы. Чтобы вернуть воду в баки, подойди сзади и выбери «Осушить».";
            if(menu.type==SLUICE && id==MODE)help="Вентиль работает всегда. В автоматическом режиме добавь сигнал по проводу или редстоун.";
            help=faceHelp(id,help);
            if(!help.isBlank()){
                setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(help)));
                setTooltipDelay(java.time.Duration.ofMillis(420));
            }
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY(),w=getWidth();
            active=!(id==MODE && fixedMode()) && (id!=ISSUE || !menu.panel.getString("near").isBlank());
            if(id==SAVE_LABEL)active=!nextName.strip().equals(previousName);
            if(id==ERASE_LABEL)active=!nextName.isEmpty();
            if(id==PRINT || id==EXPOSE || id==AIM_TRAY)active=(id!=PRINT || menu.panel.getBoolean("paper")) && image!=null &&
                age-frameTick<=Math.max(25,2*menu.panel.getInt("interval"));
            if(id==ASSIGN)active=menu.panel.getBoolean("assignable");
            if(id==ISSUE && menu.panel.getBoolean("unavailable"))active=false;
            boolean card=id>=CARD && id<CARD+4;
            if(card)active=menu.panel.contains("card"+(id-CARD));
            if(id==RESET && menu.type==HORN)active=menu.panel.getBoolean("alarmLive") &&
                !menu.panel.getBoolean("hushed") && menu.panel.getInt("function")!=1;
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
                    case ACCEPT -> state==1 && menu.panel.getBoolean("current") && menu.panel.getBoolean("released");
                    case ABORT -> state==1 || state==2 && menu.panel.getBoolean("ownConsole");
                    default -> false;
                };
            }
            if(menu.type==SLUICE && !choosing && menu.panel.getBoolean("flood"))
                active=id==PERMIT || id==SWITCH || id==PIPE || id==FLOOD && !menu.panel.getBoolean("drain") ||
                    menu.panel.getBoolean("full") && (id==HEIGHT || id==LOWER || id==ROOM && menu.panel.getBoolean("refill"));
            if(id==PUFF && menu.type==DIFFUSER)active=menu.panel.getBoolean("spray") || menu.panel.getBoolean("on") &&
                menu.panel.getInt("function")==0 && menu.panel.getBoolean("live") && menu.panel.getInt("charge")>0;
            if(menu.type.trap() && id==SUPPLY)active=!menu.panel.getBoolean("on") && menu.panel.getInt("charge")>0;
            if(menu.type.trap() && id==SWITCH && !menu.panel.getBoolean("on"))
                active=menu.panel.getBoolean("foundation") && (menu.type!=PAINT_JET || menu.panel.getInt("charge")>0);
            if(menu.type.turret()){
                if(id==LEFT || id==RIGHT || id==TILT || id==SUPPLY)active=!menu.panel.getBoolean("on");
                if(id==PUFF && menu.type!=DUMMY)active=menu.panel.getBoolean("live") &&
                    (menu.panel.getInt("function")==0 || menu.type==SQUALL && menu.panel.getInt("function")==4);
            }
            if(id==HEIGHT)active &= menu.panel.getInt("surface")<menu.panel.getInt("depth");
            if(id==LOWER)active &= menu.panel.getInt("surface")>1;
            if(id==APPLY)active=selectedPosition>=0 && selectedPosition!=current() && !jammed() && !noSupply();
            if(id==ON_WRENCH)active=selectedPosition==current() && !jammed() && Part.SPANNER.is(minecraft.player.getMainHandItem());
            boolean hot=active && isHoveredOrFocused();
            boolean selected=id>=PEER && id<PEER+4 && nextName.equalsIgnoreCase(presets[id-PEER]) || card && menu.panel.getInt("pressed")==id-CARD+1 ||
                position(id) && id-dial==selectedPosition;
            String s=caption(id);
            if(!getMessage().getString().equals(s))setMessage(Component.literal(s));
            var t=menu.panel;
            boolean engaged=switch(id){
                case SWITCH->t.getBoolean("on");case PIPE->t.getBoolean("pipe");
                case ON_CALL->t.getBoolean("incoming");case SIGN->t.getBoolean("signed");
                case CENSUS->t.getInt("stage")==1;case CARTRIDGE->t.getBoolean("loaded");
                case 102->menu.type==BLOWER && t.getBoolean("airRecover");
                default->false;
            };
            boolean danger=id==ACCEPT || id==PUFF || id==FLOOD && !t.getBoolean("flood");
            int travel=brass.key(g,x,y,w,21,active,hot,selected || engaged,danger);
            y+=travel;
            int pad=0,n=font.width(s);
            if(position(id)){
                brass.bulb(g,x+10,y+9,id-dial==current()?Dials.GREEN:selected?Dials.AMBER:Dials.OFF);
                pad=13;
            }else if(id==SWITCH && w>=66 && n<=1.06*(w-31)){
                brass.toggle(g,x+2,y,engaged);
                pad=23;
            }else if(id==MODE && w>=78 && n<=1.18*(w-29) && !fixedMode()){
                brass.rotary(g,x+13,y+10,Dials.ratio(t.getInt("function"),SettingDial.size(menu.type,SettingDial.FUNCTION)-1),active);
                pad=21;
            }else if(id==SWITCH || id==PIPE || id==ON_CALL || id==SIGN || id==102){
                if(n<=1.14*(w-20) || s.contains(" ")){
                    brass.bulb(g,x+9,y+9,engaged?Dials.GREEN:Dials.OFF);
                    pad=12;
                }else g.fill(x+6,y+17,x+w-6,y+18,engaged?0xff9adc91:0xff494846);
            }else if(id==CHANNEL && t.contains("dialLine") && w>=66){
                s="Линия "+(t.getInt("dialLine")+1);
                brass.rotary(g,x+13,y+10,Dials.ratio(t.getInt("dialLine"),7),active);
                pad=20;
            }
            int room=w-8-pad;
            int tint=!active && !selected && !engaged?0xffa4aeae:hot?brass.highlight:PAPER;
            Dials.rows(g,font,s,x+pad+4,y+1,room,18,tint,true);
            if(font.width(s)>room && getTooltip()==null){
                drawingButton=true;extend(s,x,y,w,21);drawingButton=false;
            }
        }
    }
}
