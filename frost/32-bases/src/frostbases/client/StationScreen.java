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
    private boolean built;
    private int age, frameTick, sequence=-1;
    private net.minecraft.client.renderer.texture.DynamicTexture live;
    private net.minecraft.resources.ResourceLocation image;
    private int pixels;
    private boolean pan,stream;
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
    }
    StationScreen(StationMenu m,Inventory inv,Component c) {
        super(m,inv,c);imageWidth=282;imageHeight=206;
        shell=switch(m.series){case STANDARD->0xff394a55;case DESPICABLE->0xff40556f;case PHINEAS->0xff483958;};
        edge=switch(m.series){case STANDARD->0xff8a9e9f;case DESPICABLE->0xffffc945;case PHINEAS->0xffd0b694;};
    }
    @Override public void init() {
        super.init();build();
    }
    void build(){
        clearWidgets();
        built=menu.panel.getBoolean("owner");
        if(menu.type==NOTICES){
            key(CATEGORY,13,152,79);key(SIGN,93,152,120);key(PERIOD,214,152,55);
            key(PIN,13,175,166);key(REMOVE,180,175,89);return;
        }
        if(menu.type==LAST_SEAL){
            if(built){key(CENSUS,12,152,71);key(ACCEPT,84,152,112);key(ABORT,197,152,73);}
            return;
        }
        if(menu.type==VIEWER){
            pan=menu.panel.getBoolean("pivot");stream=image!=null;
            key(NEXT,211,37,59);key(QUALITY,211,60,59);
            if(!built)return;
            if(pan) {
                key(LEFT,211,84,29);key(RIGHT,241,84,29);
                key(TILT,211,107,59);key(ZOOM,211,130,59);
            }
            key(SWITCH,13,170,75);key(CHANNEL,89,170,72);key(PERMIT,162,170,108);
            return;
        }
        if(!built)return;
        key(SWITCH,13,141,72);key(MODE,86,141,109);key(CHANNEL,196,141,73);
        if(menu.type==SEQUENCER){
            key(DELAY,13,165,73);key(RESET,87,165,76);key(PERMIT,164,165,105);return;
        }
        if(menu.type==ESCAPE){key(DELAY,13,165,129);key(PERMIT,143,165,126);return;}
        if(menu.type==DIFFUSER){key(TEST,13,165,73);key(PIPE,87,165,76);key(PERMIT,164,165,105);return;}
        if(menu.type.detector() || menu.type.guard() || menu.type==PATROL)key(TEST,13,165,73);
        if(menu.type.camera()){
            key(TILT,13,165,73);
            if(menu.type==PERISCOPE){key(LEFT,87,165,37);key(RIGHT,125,165,37);}
            key(PERMIT,163,165,106);return;
        }
        if(menu.type==PATROL)key(RESET,87,165,76);
        key(PERMIT,menu.type==PATROL?164:87,165,menu.type==PATROL?105:182);
    }
    void key(int id,int x,int y,int width){addRenderableWidget(new Lever(id,x,y,width));}
    @Override protected void containerTick(){
        super.containerTick();age++;
        if(menu.type==VIEWER)receive();
        if(built!=menu.panel.getBoolean("owner") || menu.type==VIEWER && (pan!=menu.panel.getBoolean("pivot") || stream!=(image!=null)))build();
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){}
    private String caption(int id) {
        var t=menu.panel;
        return switch(id){
            case PERIOD -> t.getInt("page")+"/"+t.getInt("pages")+" ›";
            case CATEGORY -> t.getString("head")+" ›";
            case SIGN -> t.getBoolean("signed")?"✓ "+t.getString("author"):"Без подписи";
            case REMOVE -> "Снять своё";
            case PIN -> t.getInt("wait")>0?"Снова через "+t.getInt("wait")+" с":(t.getBoolean("mine")?"Заменить":"Приколоть")+" · "+t.getInt("minutes")+" мин";
            case CENSUS -> "Осмотр";
            case ACCEPT -> t.getInt("stage")==1 && t.getInt("seconds")>0?"Сверка · "+t.getInt("seconds")+" с":"Уничтожить базу";
            case ABORT -> "Отмена";
            case SWITCH -> t.getBoolean("on")?"Выключить":"Включить";
            case CHANNEL -> "Линия  ›";
            case MODE -> t.getString("mode")+" ›";
            case NEXT -> "Канал ›";
            case LEFT -> "‹";
            case RIGHT -> "›";
            case QUALITY -> switch(t.getInt("quality")){case 0->"Эко";case 2->"Чётко";default->"Норма";};
            case TILT -> "Наклон";
            case ZOOM -> "Оптика";
            case DELAY -> menu.type==ESCAPE?"Ветка · "+t.getString("cut"):"Время "+t.getInt("range")+" с";
            case RESET -> menu.type==SEQUENCER?"Сброс":"Принять";
            case PIPE -> t.getBoolean("pipe")?"Вход открыт":"Вход закр.";
            case TEST -> menu.type==PATROL?"Учения":"Зона";
            case PERMIT -> t.getInt("guest")>0?"Отозвать · "+t.getInt("guest")+"с":t.getString("near").isBlank()?"Нет гостя":"Допуск · "+t.getString("near");
            default -> "";
        };
    }
    private void push(int action){
        if(minecraft!=null && minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
    }
    private String tip(){
        if(menu.type==DIFFUSER && menu.panel.getInt("function")==0)
            return "Включите. Пустая рука — выпуск, ещё раз — стоп. Колба принимает мёд, замедление, слабость и ночное зрение.";
        if(menu.type==SEQUENCER)return switch(menu.panel.getInt("function")){
            case 1->"Два активных датчика на этой линии. Обрыв и одиночный сигнал не подходят.";
            case 2->"На левом И правом боку есть ток. Выход редстоуна спереди.";
            case 3->"Левый ИЛИ правый вход под током. Выход редстоуна спереди.";
            case 4->"Сигнал сбоку или с поста запустит отсчёт. На выходе один импульс.";
            case 5->"Сигнал сбоку или с поста. Отпустит через выбранное время.";
            case 6->"Запомнит импульс сбоку или с поста. Пустая рука сбросит память.";
            case 7->"При "+menu.panel.getInt("threshold")+"% или ниже сбросит верхний рычаг своего щитка прямо впереди.";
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
        ink(g,title.getString(),17,14,192,PAPER);
        if(menu.type==NOTICES){
            ink(g,t.getInt("posted")+" / "+t.getInt("limit"),222,14,48,BRASS);
            slips(g);g.pose().popPose();return;
        }
        ink(g,t.getInt("cost")+" FE/т",222,14,48,BRASS);
        if(menu.type==LAST_SEAL){irreversible(g);g.pose().popPose();return;}
        if(menu.type==VIEWER){
            g.fill(11,32,209,146,0xff081516);g.fill(12,33,208,145,0xff3e5450);
            g.fill(13,34,207,144,BLACK);
            boolean valid=image!=null && age-frameTick<=Math.max(25,2*t.getInt("interval"));
            if(valid){
                g.blit(image,14,35,192,108,0f,0f,pixels,pixels*9/16,pixels,pixels*9/16);
                for(int y=36;y<143;y+=3)g.fill(14,y,206,y+1,0x1706252d);
                g.fill(14,35,206,47,0x95071719);
                ink(g,t.getInt("source")+"/"+t.getInt("cameras")+"   "+t.getString("name"),18,37,127,PAPER);
                ink(g,(age-frameTick)*50+" мс",154,37,49,GOOD);
                g.fill(14,131,206,143,0x9a041413);
                ink(g,t.getString("lens")+"    "+t.getInt("angle")+"° / "+t.getInt("tilt")+"°",18,133,180,GOOD);
            } else {
                for(int y=40;y<140;y+=4)g.fill(15,y,205,y+1,0xff1a2529);
                ink(g,image!=null?"Сигнал устарел":t.getString("video"),25,86,174,HAZARD);
            }
            ink(g,t.getString("zone"),16,152,134,PAPER);
            ink(g,valid?t.getString("video"):"Нет кадра",152,152,117,valid?GOOD:HAZARD);
            ink(g,built?"Обзор · смена линии сбросит допуск":"Гостевой доступ · только просмотр",17,191,244,0xffcbd6c3);
            g.pose().popPose();return;
        }
        g.fill(13,33,269,64,BLACK);
        ink(g,t.getString("zone"),21,38,119,PAPER);
        ink(g,t.getString("status"),146,38,118,t.getBoolean("warn")?HAZARD:GOOD);
        int amount=t.getInt("nodes"),total=t.getInt("total");
        for(int i=0;i<8;i++)g.fill(21+i*10,52,29+i*10,58,i<amount?GOOD:i<total?HAZARD:0xff485050);
        ink(g,amount+" / "+total+"  датчиков на линии",111,51,149,0xffb0c6be);
        g.fill(16,71,271,137,0x77000000);g.fill(14,69,267,135,0xffdac7a1);
        for(int y=81;y<133;y+=12)g.fill(16,y,266,y+1,0xffc4b393);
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
                ink(g,"Пустая рука · спустить или взвести",23,123,238,0xff5d3b2b);
            } else if(menu.type==DIFFUSER){
                ink(g,t.getString("stock")+"  ·  Сверху 250 mB",23,111,238,0xff673a2c);
                ink(g,"Заденет и своих! За дверь или назад.",23,123,238,0xff742a20);
            } else if(menu.type.guard()){
                ink(g,t.getString("stock")+"  ·  Смена цели снимет взвод",23,111,238,0xff673a2c);
                ink(g,"Допуск бережёт от этого прибора",23,123,238,0xff5d3b2b);
            } else {
            ink(g,"Редстоун · смена линии",23,111,230,0xff5d3b2b);
            ink(g,"Бирка с именем · название зоны",23,123,230,0xff5d3b2b);
            }
        }
        if(!built)ink(g,"Гостевой доступ  /  только показания",20,151,240,PAPER);
        ink(g,built?"Ближний гость · только этот прибор":"Настройки у установщика",17,191,248,0xffced7cf);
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
        String status=draft.isBlank()?hint.isBlank()?"Дайте бумаге имя на наковальне и возьмите её. О цене договаривайтесь лично.":hint:draft;
        int lineY=132;
        for(var line:font.split(Component.literal(status),251)){
            g.drawString(font,line,15,lineY,PAPER,false);
            if((lineY+=9)>143)break;
        }
    }
    private void irreversible(GuiGraphics g){
        var t=menu.panel;
        int n=t.getInt("stage"),seconds=t.getInt("seconds"),run=t.getInt("run");
        g.fill(12,33,270,57,0xff2e1a20);
        for(int i=14;i<266;i+=10){
            g.fill(i,34,i+5,37,0xffd18e42);g.fill(i+4,53,i+9,56,0xffd18e42);
        }
        ink(g,n<2?"САМОУНИЧТОЖЕНИЕ БАЗЫ":n==2?"ЭВАКУАЦИЯ · "+seconds+" с":"НЕОБРАТИМО · ИДЁТ РАСПАД",21,41,240,HAZARD);
        g.fill(12,61,270,144,PAPER);
        for(int i=74;i<143;i+=13)g.fill(13,i,269,i+1,0x34524023);
        if(n<2){
            ink(g,n==1?"Блоков · "+t.getInt("walls")+"     Техники · "+t.getInt("gear"):"Утрата личных построек и техники.",20,65,241,0xff72221b);
            ink(g,"Без возврата вещей. Ядро повредится.",20,78,242,BLACK);
            ink(g,"Сейф, чужое и общее останутся.",20,91,241,BLACK);
            ink(g,"Цена · око Эндера × "+t.getInt("price")+"   /   "+run+" FE/т",20,104,241,BLACK);
            ink(g,"До распада "+t.getInt("evacuate")+" с. Плату не вернуть.",20,117,241,BLACK);
            ink(g,t.getString("reason").isBlank()?(n==1?"Сверьте число блоков и приборов":"Держите плату в основной руке"):t.getString("reason"),20,130,243,0xff7c291d);
        } else {
            ink(g,t.getString("reason"),20,65,240,0xff72221b);
            ink(g,"Осталось позиций · "+t.getInt("left")+" / "+t.getInt("all"),20,78,241,BLACK);
            ink(g,"Ядро потребует ремонта.",20,91,241,BLACK);
            ink(g,"Сейф и добыча сохраняются.",20,104,241,BLACK);
            ink(g,n==2?"Можно прервать, пока идёт отсчёт.":"Назад дороги нет. Уходите.",20,117,241,0xff77211b);
            ink(g,n==2?"Отмена также пустой рукой по печати.":"Укрытие рядом небезопасно.",20,130,241,BLACK);
        }
        ink(g,n==1 && seconds>0?"Печать заряжается · "+seconds+" с":n<2?"Открытие панели не запускает распад":"Слышно только возле базы",16,187,248,0xffe6dbc5);
    }
    private final class Lever extends Button {
        final int id;
        Lever(int action,int x,int y,int w){
            super(leftPos+x,topPos+y,w,21,Component.literal(caption(action)),b->push(action),DEFAULT_NARRATION);
            id=action;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY(),w=getWidth();
            active=id!=PERMIT || !menu.panel.getString("near").isBlank() || menu.panel.getInt("guest")>0;
            if(menu.type==NOTICES){
                var data=menu.panel;
                active=switch(id){
                    case PERIOD -> data.getInt("pages")>1;
                    case PIN -> !data.getString("draft").isBlank() && data.getInt("wait")==0 &&
                        (data.getBoolean("mine") || data.getInt("posted")<data.getInt("limit"));
                    case REMOVE -> data.getBoolean("mine");
                    default -> true;
                };
            }
            if(menu.type==LAST_SEAL){
                int state=menu.panel.getInt("stage");
                active=id==CENSUS?state==0:id==ACCEPT?state==1 && menu.panel.getInt("seconds")==0:state==1 || state==2;
            }
            boolean hot=active && isHoveredOrFocused();
            int col=hot?PAPER:active?edge:0xff626566;
            g.fill(x,y,x+w,y+21,BLACK);g.fill(x+1,y+1,x+w-1,y+18,col);
            g.fill(x+2,y+2,x+w-2,y+17,active && id==ACCEPT?(hot?0xffb12f22:0xff85241e):hot?0xff795033:0xff2b353a);
            g.fill(x+3,y+18,x+w-3,y+20,0xff544436);
            String s=caption(id);
            if(!getMessage().getString().equals(s))setMessage(Component.literal(s));
            ink(g,s,x+Math.max(4,(w-font.width(s))/2),y+6,w-8,active?PAPER:0xff839295);
        }
    }
}
