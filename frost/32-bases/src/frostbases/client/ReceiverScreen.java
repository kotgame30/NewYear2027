package frostbases.client;

import frostbases.*;
import static frostbases.ReceiverMenu.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Three faces of the same hand receiver. The lower tray is a selector.
 * Equipment stays on the player even while an item is being examined. */
final class ReceiverScreen extends WorkDesk<ReceiverMenu> {
    private static final String[] NUMBERS={"I","II","III","IV"};
    private int layout,index;
    private final ItemStack finder=menu.example(),tag=menu.tagExample(),
        cutters=Part.CUTTERS.stack(),aerial=Part.AERIAL.stack();
    ReceiverScreen(ReceiverMenu m,Inventory inv,Component title){super(m,inv,title,EquipmentSeries.STANDARD);}
    @Override public void init(){
        super.init();controls();
    }
    @Override protected void containerTick(){
        super.containerTick();
        if(layout!=layout())controls();
    }
    private int layout(){return menu.page()*100+menu.band()*10+menu.total();}
    private void controls(){
        clearWidgets();
        addRenderableWidget(Handbook.ribbon(this));
        layout=layout();
        if(menu.receiver)for(int i=1;i<=3;i++){
            int tab=i;
            latch(8+(i-1)*76,24,75,18,()->tab,()->tab==AIR?"Связь":tab==BAG?"Маячки":"Антенна",()->tab!=menu.page(),()->tab==menu.page(),BRASS);
        }
        if(menu.page()==AIR){
            int count=menu.total();
            for(int i=0;i<2+count;i++){
                int k=i;
                int width=104/Math.max(1,count);
                latch(i<2?8+62*i:132+(i-2)*width,45,i<2?61:width-1,18,()->BAND+k,
                    ()->k==0?"Техника":k==1?"Пост":(count<=2?"Метка ":"")+NUMBERS[k-2],
                    ()->k!=menu.band(),()->k==menu.band(),menu.used(k)?ON:MUTED);
            }
            key(8,93,105,19,()->LISTEN,()->"Слушать",
                ()->menu.used(menu.band()) && menu.charge()>=menu.cost(),ON);
            if(menu.post()){
                latch(114,93,122,19,()->ALERTS,()->menu.alert()?"Оповещения есть":"Без оповещений",()->true,menu::alert,BRASS);
                key(8,181,125,19,()->QUERY,()->"Опрос · "+menu.cost()+" FE",
                    ()->menu.charge()>=menu.cost() && (!menu.measured() || menu.age()>=16),ON);
                key(134,181,102,19,()->NEXT_POST,()->menu.pages()<2?menu.pages()==1?"Один пост":"Посты":
                    "Пост "+(index+1)+"/"+menu.pages()+"  →",()->menu.pages()>1,BRASS);
            }
            else if(menu.band()>1)key(114,93,122,19,()->menu.confirm()?CONFIRM:RELEASE,
                ()->menu.confirm()?"Подтвердить":"Освободить волну",()->menu.used(menu.band()),HOT);
        }else if(menu.page()==POWER){
            key(8,92,228,19,()->TRANSFER,()->menu.room()>0?"Передать "+menu.room()+" FE":
                menu.charge()==0?"Батарея разряжена":menu.pick()<0?"Выбери прибор":"Заряжено",()->menu.room()>0,ON);
        }else if(menu.page()==PARTS){
            latch(8,92,228,19,()->ANTENNA,()->menu.antenna()?"Снять антенну":"Установить антенну",()->menu.antenna() || menu.spare(),menu::antenna,ON);
        }else{
            if(menu.receiver)key(8,92,106,19,()->SCAN,()->"Проверить всё",()->menu.charge()>=menu.scanCost(),BRASS);
            key(menu.receiver?115:8,92,menu.receiver?121:228,19,()->menu.redirects()?REFIT:menu.mount()?FIT:REMOVE,
                ()->menu.redirects()?"Переставить метку":menu.looseTag()?menu.spent()?"Утилизировать":"Погасить":
                menu.found(menu.pick())?menu.spent()?"Снять крепление":"Снять маячок":"Закрепить",
                ()->menu.redirects() || menu.mount() || menu.detach(),ON);
        }
    }
    @Override void send(int action){
        if(action==NEXT_POST){
            if(menu.pages()>1)index=(index+1)%menu.pages();
            return;
        }
        if(action==QUERY)index=0;
        super.send(action);
    }
    private static String span(long seconds){
        if(seconds<60)return seconds+" с";
        if(seconds<3600)return seconds/60+" мин";
        return seconds/3600+" ч "+(seconds/60)%60+" мин";
    }
    private String reserve(net.minecraft.nbt.CompoundTag row){
        if(!row.getBoolean("supply"))return "Общая сеть · нет показаний";
        if(row.contains("emergency"))return "На резерве ядра · ≈ "+span(row.getInt("emergency"));
        String prefix=row.getBoolean("low")?"Перегрузка":"Сеть";
        if(!row.contains("reserve"))return prefix+" · без резерва";
        String state=row.contains("seconds")?"хватит на ≈ "+span(row.getLong("seconds")):
            row.getInt("balance")>0?"идёт заряд":"без расхода";
        return prefix+" · "+row.getInt("reserve")+"% · "+state;
    }
    private void post(GuiGraphics g){
        int red=0xff952f1d,brown=0xff71411c,ash=0xff615b48,green=0xff185348;
        // A received paper slip, not a live link. Its age stays next to the stamped header.
        g.fill(8,115,236,180,FRAME);
        brass.slip(g,8,115,228,64);
        g.fill(15,129,229,130,0x59744b28);
        boolean stale=menu.age()>=1200;
        String age=menu.measured()?menu.age()<20?"сейчас":span(menu.age()/20)+" назад":"";
        int room=Math.min(106,font.width(age));
        writing(g,age,231-room,120,room+1,stale?red:ash);
        if(menu.pages()==0){
            String response=!menu.measured()?"Сводка с базы":menu.noisy()?"В эфире помехи":"Нет ответа";
            writing(g,response,14,120,212-room,menu.measured()?red:brown);
            writing(g,menu.measured()?menu.noisy()?"Смени позицию и повтори опрос.":"Нужен работающий передатчик.":"Тревоги, датчики и заряд на посту.",14,138,217,INK);
            String note=menu.measured()?"Проверь, есть ли питание у поста.":
                menu.hasKit()?"Метка на вещь → вкладка «Маячки»":
                menu.cutters()?"Проверка вещей → вкладка «Маячки»":"Нажми «Опрос» для разовой сводки.";
            writing(g,note,14,157,217,ash);
            return;
        }
        index=Math.min(index,menu.pages()-1);
        var row=menu.row(index);
        for(int i=0;i<4;i++)g.fill(14+i*4,127-i*2,17+i*4,129,i<row.getInt("bars")?green:0xffbdad8e);
        writing(g,"№"+row.getInt("number")+" · "+row.getString("zone"),34,120,193-room,brown);
        boolean alarm=row.getInt("alarm")!=0;
        String event=row.getString("event");
        if(!event.isBlank())event=Character.toUpperCase(event.charAt(0))+event.substring(1);
        if(alarm)event+=(row.getBoolean("active")?" · идёт":" · за "+span(row.getLong("since"))+" до замера");
        writing(g,event,14,132,215,alarm?red:INK);
        int ready=row.getInt("ready"),sensors=row.getInt("sensors"),images=row.getInt("images"),lenses=row.getInt("lenses");
        writing(g,"Датчики "+ready+"/"+sensors+"   ·   Камеры "+images+"/"+lenses,14,143,215,
            ready<sensors || images<lenses?red:INK);
        writing(g,reserve(row),14,154,215,row.getBoolean("low")?red:green);
        writing(g,row.contains("cell")?"Батарея ≈ "+span(row.getLong("cell"))+" · "+row.getString("unit"):
            "Нет расхода сменных батарей",14,165,215,row.contains("cell") && row.getLong("cell")<120?red:ash);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0 && !menu.post())for(var slot:menu.slots)if(isHovering(slot.x,slot.y,16,16,x,y)){
            int id=slot.getContainerSlot();
            if(menu.accepts(id))mark(SELECT+id);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    private void band(GuiGraphics g){
        int k=menu.band();
        boolean used=menu.used(k);
        String label=k==0?"Излучение техники":k==1?"Сигналы поста":
            used?menu.target(k):"Свободная частота";
        String right=used?"до "+menu.range()+" блоков":"";
        if(k>1 && used){
            int s=menu.seconds();
            right=s/60+":"+(s%60<10?"0":"")+s%60+"  ·  "+menu.range()+" блоков";
        }
        String info=!used?"Открой «Маячки» и выбери вещь":
            menu.charge()<menu.cost()?"Сначала заряди в зажиме":
            menu.confirm()?"Метка перестанет передавать":
            k==0?"Веди приёмник по горизонту":
            k==1?menu.alert()?"На поясе · тревога придёт сама":"С антенной у базы до "+menu.reach()+" блоков":
            "Держи в руке и ищи направление";
        int room=Math.min(128,font.width(right));
        writing(g,label,12,67,211-room,PAPER);
        writing(g,right,231-room,67,room+1,ON);
        writing(g,menu.message().isEmpty()?info:menu.message(),12,80,219,MUTED);
        if(k==0)writing(g,menu.cost()+" FE за замер",122,98,108,MUTED);
    }
    private void tray(GuiGraphics g){
        ItemStack item=menu.selection();
        int y=menu.receiver?45:28;
        pad(g,8,y,228,90-y,DARK,edge);
        socket(g,16,y+7,FRAME);
        boolean removed=item.isEmpty() && menu.justCut();
        if(!item.isEmpty())g.renderFakeItem(item,16,y+7);
        else if(removed)g.renderFakeItem(tag,16,y+7);
        else ghost(g,menu.hasKit()?tag:cutters,16,y+7);
        String label=removed?"Маячок снят":item.isEmpty()?"Выбери вещь внизу":item.getHoverName().getString();
        String work=removed?menu.droppedClip()?"Сумка полна. Метка упала на пол.":menu.looseLive()>0?"Он всё ещё передаёт сигнал.":"Проверь снятую метку.":
            menu.spent()?menu.looseTag()?"Метка больше не передаёт.":menu.cutters()?"Осталось пустое крепление":"Сними крепление кусачками":
            menu.redirects()?"Срок и волна сохранятся":
            menu.bait()?"Выбери вещь для ложного следа":
            menu.looseTag()?"Для приманки возьми метку в руку":
            menu.found(menu.pick())?menu.cutters()?"Маячок передаёт сигнал":"Для снятия нужны кусачки":
            item.isEmpty()?"Оружие, инструмент или доспех":menu.hasKit()?"Маячок готов к установке":
            "Нужен новый маячок";
        writing(g,label,39,y+6,187,PAPER);
        writing(g,work,39,y+18,188,menu.spent()?MUTED:menu.found(menu.pick()) || removed?HOT:ON);
        if(!menu.receiver)writing(g,menu.retired()?"У этой метки истёк срок или её отключили.":
            menu.bait()?"На вагонетку · Shift + ПКМ по сиденью":"Время работы · "+menu.minutes()+" мин",16,62,211,MUTED);
        String tip=menu.message();
        if(tip.isEmpty() && menu.looseTag() && !menu.spent() && menu.receiver)tip="ПКМ с меткой в руке откроет перенос.";
        if(tip.isEmpty() && menu.receiver)tip=menu.charge()>=menu.scanCost()?"Проверка всех вещей · "+menu.scanCost()+" FE":"Для проверки нужно "+menu.scanCost()+" FE";
        if(!tip.isEmpty())writing(g,tip,16,77,214,BRASS);
    }
    private void power(GuiGraphics g){
        pad(g,8,24,228,65,DARK,edge);
        writing(g,"Запас  ·  "+menu.charge()+" / "+menu.capacity()+" FE",15,30,216,PAPER);
        scale(g,15,41,213,menu.charge(),menu.capacity(),ON);
        ItemStack item=menu.selection();
        socket(g,16,59,FRAME);
        if(item.isEmpty())ghost(g,finder,16,59);
        else g.renderFakeItem(item,16,59);
        String label=item.isEmpty()?"Приёмник или бур":item.getHoverName().getString();
        String amount=menu.full()>0?menu.tool()+" / "+menu.full()+" FE":"";
        int room=Math.min(116,font.width(amount));
        writing(g,label,40,55,184-room,PAPER);
        if(!amount.isEmpty()){
            writing(g,amount,228-room,55,room+1,BRASS);
            scale(g,40,66,188,menu.tool(),menu.full(),BRASS);
        }else writing(g,menu.message().isEmpty()?"Выбери прибор в рюкзаке":menu.message(),40,70,188,ON);
        if(!amount.isEmpty() && !menu.message().isEmpty())writing(g,menu.message(),40,76,188,ON);
    }
    private void antenna(GuiGraphics g){
        pad(g,8,45,228,45,DARK,edge);
        socket(g,16,52,FRAME);
        if(menu.antenna())g.renderFakeItem(aerial,16,52);else ghost(g,aerial,16,52);
        brass.bulb(g,224,54,menu.antenna()?Dials.GREEN:menu.spare()?Dials.AMBER:Dials.OFF);
        writing(g,menu.antenna()?"Усиление включено":menu.spare()?"Антенна в рюкзаке":"Нужна антенна",39,50,176,menu.antenna()?ON:PAPER);
        writing(g,(menu.antenna()?"После снятия":"С антенной")+" · до "+menu.price()+" блоков",39,62,189,PAPER);
        writing(g,"Чем дальше приём, тем выше расход",13,77,218,MUTED);
    }
    private void tuning(GuiGraphics g){
        // The red cursor follows the accepted channel. It never simulates signal strength.
        int end=menu.total()+1;
        brass.rotary(g,116,13,Dials.ratio(menu.band(),end),menu.page()==AIR);
        brass.counter(g,font,Integer.toString(menu.charge()),142,6,63,menu.charge()<menu.cost());
        writing(g,"FE",209,10,19,PAPER);
        if(menu.post())return;
        g.fill(216,124,229,168,0xffd6c6a5);
        for(int i=0;i<=end;i++){
            int y=126+i*39/end;
            g.fill(217,y,222,y+1,INK);
            if(menu.used(i))g.fill(225,y-1,228,y+2,0xff356c45);
        }
        int y=126+menu.band()*39/end;
        g.fill(215,y,230,y+1,0xffa43522);
        g.fill(214,y-1,218,y+2,0xffc44625);
        g.fill(214,y-2,216,y+3,0xff6a3822);
    }
    @Override void draw(GuiGraphics g){
        plate(g,menu.receiver?"Приёмник":title.getString());
        if(menu.receiver)tuning(g);
        else if(menu.page()==POWER)brass.glass(g,215,123,15,46,Dials.ratio(menu.charge(),menu.capacity()),0xff58ae82);
        if(menu.page()==AIR)band(g);else if(menu.page()==BAG)tray(g);else if(menu.page()==POWER)power(g);else antenna(g);
        if(menu.post()){post(g);return;}
        for(var slot:menu.slots){
            int idx=slot.getContainerSlot(),x=slot.x,y=slot.y;
            boolean found=menu.found(idx);
            if(menu.pick()==idx || found || menu.accepts(idx)){
                brass.slot(g,x-1,y-1,18,18,found || menu.pick()==idx?2:1);
                if(found)g.fill(x-1,y-1,x+17,y+1,menu.looseAt(idx)?0xffffdd64:HOT);
                if(menu.pick()==idx)g.fill(x-1,y+15,x+17,y+17,PAPER);
            }
        }
    }
    @Override protected void renderTooltip(GuiGraphics g,int x,int y){
        if(menu.receiver && !menu.post() && over(212,119,21,54))tip(g,"Красная риска — выбранная волна. Первые две отвечают за технику и пост. Зелёная точка отмечает занятую волну.");
        else if(menu.post() && over(8,181,125,19))tip(g,"Принять одну сводку с каждого доступного передатчика. Сначала тревоги. Видно до шести постов. Данные не обновляются сами.");
        else if(menu.post() && over(8,115,228,64))tip(g,"Показания на момент опроса. Запас сети при такой нагрузке и самая быстрая разрядка среди датчиков, камер и рупоров этой линии.");
        else if(menu.page()==POWER && over(8,92,228,19))tip(g,"Батарея отдаст ровно столько, сколько поместится в прибор. Заряди её снова в зажиме на базе.");
        else if(menu.receiver && over(8,24,75,18))tip(g,"Слушать выбранную волну. Чтобы выключить приём, убери прибор из руки или открой его ещё раз.");
        else if(menu.receiver && over(84,24,75,18))tip(g,"Для установки выбери вещь и нажми «Закрепить». Для поиска нажми «Проверить всё». Кусачки снимут найденную метку прямо из рюкзака.");
        else if(menu.receiver && over(160,24,75,18))tip(g,"Дополнительная антенна увеличивает дальность. На один замер уйдёт вдвое больше энергии.");
        else if(menu.page()==AIR && over(8,93,105,19))tip(g,"Приём в руке. Замер каждые 0,8 с за "+menu.cost()+" FE. Укрытия и помехи мешают связи.");
        else if(menu.page()==AIR && menu.band()==1 && over(114,93,122,19))tip(g,"Оставь приёмник на панели быстрого доступа. Когда твой пост подаст тревогу, придёт личный вызов. Расход только при приёме.");
        else if(menu.page()==BAG && over(menu.receiver?115:8,92,menu.receiver?121:228,19))tip(g,
            menu.redirects()?"Переставь снятый маячок на свой инструмент или доспех. Старый приёмник услышит ту же волну.":
            menu.spent()?menu.looseTag()?"У этой метки уже нет сигнала. Из неё нельзя сделать приманку.":"Сигнала нет. Положи кусачки в рюкзак и сними крепление. Сама вещь сохранится.":
            menu.looseTag()?"Погасить и уничтожить метку. Для ложного следа возьми её в руку. Выбери вещь или нажми Shift + ПКМ по пустой обычной вагонетке на рельсах.":
            menu.justCut()?"Нажми на снятую метку в сумке, чтобы погасить её. Для ложного следа возьми саму метку в руку и нажми ПКМ.":
            menu.found(menu.pick())?"Снять кусачками в рюкзаке. Пока есть заряд, снятый маячок продолжит передавать сигнал.":
            "Выбери вещь с бирюзовой рамкой. Новый маячок займёт свободную частоту на "+menu.minutes()+" мин.");
        else super.renderTooltip(g,x,y);
    }
}
