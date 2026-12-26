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
        clearWidgets();layout=layout();
        if(menu.receiver)for(int i=1;i<=3;i++){
            int tab=i;
            key(8+(i-1)*76,24,75,18,()->tab,()->tab==AIR?"Связь":tab==BAG?"Вещи":"Антенна",()->tab!=menu.page(),BRASS);
        }
        if(menu.page()==AIR){
            int count=menu.total();
            for(int i=0;i<2+count;i++){
                int k=i;
                int width=104/Math.max(1,count);
                key(i<2?8+62*i:132+(i-2)*width,45,i<2?61:width-1,18,()->BAND+k,
                    ()->k==0?"Техника":k==1?"Пост":(count<=2?"Метка ":"")+NUMBERS[k-2],
                    ()->k!=menu.band(),menu.used(k)?ON:MUTED);
            }
            key(8,93,105,19,()->LISTEN,()->"Слушать",
                ()->menu.used(menu.band()) && menu.charge()>=menu.cost(),ON);
            if(menu.post()){
                key(114,93,122,19,()->ALERTS,()->menu.alert()?"Оповещения ✓":"Оповещения ×",()->true,BRASS);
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
            key(8,92,228,19,()->ANTENNA,()->menu.antenna()?"Снять антенну":"Установить антенну",()->menu.antenna() || menu.spare(),ON);
        }else{
            if(menu.receiver)key(8,92,106,19,()->SCAN,()->"Проверить всё",()->menu.charge()>=menu.scanCost(),BRASS);
            key(menu.receiver?115:8,92,menu.receiver?121:228,19,()->menu.mount()?FIT:REMOVE,
                ()->menu.looseTag()?"Погасить":menu.found(menu.pick())?"Снять маячок":"Закрепить",
                ()->menu.mount() || menu.detach(),ON);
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
        pad(g,8,115,228,64,DARK,edge);
        boolean stale=menu.age()>=1200;
        String age=menu.measured()?menu.age()<20?"сейчас":span(menu.age()/20)+" назад":"";
        int room=font.width(age);
        writing(g,age,231-room,120,room+1,stale?HOT:MUTED);
        if(menu.pages()==0){
            String response=!menu.measured()?"Сводка с базы":menu.noisy()?"В эфире помехи":"Нет ответа";
            writing(g,response,14,120,212-room,menu.measured()?HOT:BRASS);
            writing(g,menu.measured()?menu.noisy()?"Смени позицию и повтори опрос.":"Нужен работающий передатчик.":"Тревоги, датчики и заряд на посту.",14,138,217,PAPER);
            writing(g,"Связь есть, пока район активен.",14,157,217,MUTED);
            return;
        }
        index=Math.min(index,menu.pages()-1);
        var row=menu.row(index);
        for(int i=0;i<4;i++)g.fill(14+i*4,127-i*2,17+i*4,129,i<row.getInt("bars")?ON:shell);
        writing(g,"№"+row.getInt("number")+" · "+row.getString("zone"),34,120,193-room,BRASS);
        boolean alarm=row.getInt("alarm")!=0;
        String event=row.getString("event");
        if(!event.isBlank())event=Character.toUpperCase(event.charAt(0))+event.substring(1);
        if(alarm)event+=(row.getBoolean("active")?" · идёт":" · за "+span(row.getLong("since"))+" до замера");
        writing(g,event,14,132,215,alarm?HOT:PAPER);
        int ready=row.getInt("ready"),sensors=row.getInt("sensors"),images=row.getInt("images"),lenses=row.getInt("lenses");
        writing(g,"Датчики "+ready+"/"+sensors+"   ·   Камеры "+images+"/"+lenses,14,143,215,
            ready<sensors || images<lenses?HOT:PAPER);
        writing(g,reserve(row),14,154,215,row.getBoolean("low")?HOT:ON);
        writing(g,row.contains("cell")?"Батарея ≈ "+span(row.getLong("cell"))+" · "+row.getString("unit"):
            "Нет расхода сменных батарей",14,165,215,row.contains("cell") && row.getLong("cell")<120?HOT:MUTED);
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
        int step=104/Math.max(1,menu.total());
        int x=k<2?8+62*k:132+(k-2)*step;
        g.fill(x+2,61,x+(k<2?59:step-3),63,ON);
        for(int i=0;i<menu.total();i++)if(menu.used(i+2)){
            int a=136+i*step;
            g.fill(a,48,a+3,51,BRASS);
        }
        boolean used=menu.used(k);
        String label=k==0?"Излучение техники":k==1?"Сигналы поста":
            used?menu.target(k):"Свободная частота";
        String right=used?"до "+menu.range()+" бл.":"";
        if(k>1 && used){
            int s=menu.seconds();
            right=s/60+":"+(s%60<10?"0":"")+s%60+"  ·  "+menu.range()+" бл.";
        }
        String info=!used?"В разделе «Вещи» закрепи маячок":
            menu.charge()<menu.cost()?"Сначала заряди в зажиме":
            menu.confirm()?"Сигнал этой метки погаснет":
            k==0?"Веди приёмник по горизонту":
            k==1?menu.alert()?"На поясе · тревога придёт сама":"С антенной у базы до "+menu.reach()+" бл.":
            "В руке · направление без координат";
        int room=font.width(right);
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
        if(item.isEmpty())ghost(g,Part.CUTTERS.stack(),16,y+7);else g.renderFakeItem(item,16,y+7);
        String label=item.isEmpty()?"Выбери вещь внизу":item.getHoverName().getString();
        String work=menu.looseTag()?"Можно оставить как приманку":
            menu.found(menu.pick())?menu.cutters()?"Найден маячок":"Для снятия нужны кусачки":
            item.isEmpty()?"Оружие, инструмент или доспех":menu.hasKit()?"Маячок готов к установке":
            "Нужен новый маячок";
        writing(g,label,39,y+6,187,PAPER);
        writing(g,work,39,y+18,188,menu.found(menu.pick())?HOT:ON);
        if(!menu.receiver)writing(g,menu.looseTag()?"Погашенный корпус пропадёт":"Время работы · "+menu.minutes()+" мин",16,62,211,MUTED);
        String tip=menu.message();
        if(tip.isEmpty() && menu.receiver)tip=menu.charge()>=menu.scanCost()?"Проверка всех вещей · "+menu.scanCost()+" FE":"Для проверки нужно "+menu.scanCost()+" FE";
        if(!tip.isEmpty())writing(g,tip,16,77,214,BRASS);
    }
    private void power(GuiGraphics g){
        pad(g,8,24,228,65,DARK,edge);
        writing(g,"Запас  ·  "+menu.charge()+" / "+menu.capacity()+" FE",15,30,216,PAPER);
        scale(g,15,41,213,menu.charge(),menu.capacity(),ON);
        ItemStack item=menu.selection();
        socket(g,16,59,FRAME);
        if(item.isEmpty())ghost(g,menu.example(),16,59);
        else g.renderFakeItem(item,16,59);
        String label=item.isEmpty()?"Приёмник или бур":item.getHoverName().getString();
        String amount=menu.full()>0?menu.tool()+" / "+menu.full()+" FE":"";
        int room=font.width(amount);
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
        if(menu.antenna())g.renderFakeItem(Part.AERIAL.stack(),16,52);else ghost(g,Part.AERIAL.stack(),16,52);
        writing(g,menu.antenna()?"Усиление включено":menu.spare()?"Антенна в рюкзаке":"Нужна антенна",39,50,186,ON);
        writing(g,(menu.antenna()?"После снятия":"С антенной")+" · метка до "+menu.price()+" бл.",39,62,189,PAPER);
        writing(g,"Чем дальше приём, тем выше расход",13,77,218,MUTED);
    }
    @Override void draw(GuiGraphics g){
        plate(g,menu.receiver?"Приёмник   ·   "+menu.charge()+" FE":title.getString());
        if(menu.receiver)g.fill(9+(menu.page()-1)*76,40,82+(menu.page()-1)*76,42,BRASS);
        if(menu.page()==AIR)band(g);else if(menu.page()==BAG)tray(g);else if(menu.page()==POWER)power(g);else antenna(g);
        if(menu.post()){post(g);return;}
        for(var slot:menu.slots){
            int idx=slot.getContainerSlot(),x=slot.x,y=slot.y;
            boolean found=menu.found(idx);
            if(menu.pick()==idx || found || menu.accepts(idx)){
                int c=found?HOT:menu.pick()==idx?PAPER:0xff69c4ae;
                g.fill(x-1,y-1,x+17,y+17,c);g.fill(x,y,x+16,y+16,found?0xff532a26:menu.pick()==idx?0xff705936:0xff1a4447);
            }
        }
    }
    @Override protected void renderTooltip(GuiGraphics g,int x,int y){
        if(menu.post() && over(8,181,125,19))tip(g,"Принять одну сводку с каждого доступного передатчика. Сначала тревоги. Видно до шести постов. Данные не обновляются сами.");
        else if(menu.post() && over(8,115,228,64))tip(g,"Показания на момент опроса. Запас сети при такой нагрузке и самая быстрая разрядка среди датчиков, камер и рупоров этой линии.");
        else if(menu.page()==POWER && over(8,92,228,19))tip(g,"Батарея отдаст ровно столько, сколько поместится в прибор. Заряди её снова в зажиме на базе.");
        else if(menu.receiver && over(8,24,75,18))tip(g,"Слушать выбранную волну. Чтобы выключить приём, убери прибор из руки или открой его ещё раз.");
        else if(menu.receiver && over(84,24,75,18))tip(g,"Проверить рюкзак и надетые доспехи. Метки подсветятся оранжевым. Кусачки сработают прямо из сумки.");
        else if(menu.receiver && over(160,24,75,18))tip(g,"Дополнительная антенна увеличивает дальность. На один замер уйдёт вдвое больше энергии.");
        else if(menu.page()==AIR && over(8,93,105,19))tip(g,"Приём в руке. Замер каждые 0,8 с за "+menu.cost()+" FE. Укрытия и помехи мешают связи.");
        else if(menu.page()==AIR && menu.band()==1 && over(114,93,122,19))tip(g,"Оставь приёмник на панели быстрого доступа. Когда твой пост подаст тревогу, придёт личный вызов. Расход только при приёме.");
        else if(menu.page()==BAG && over(menu.receiver?115:8,92,menu.receiver?121:228,19))tip(g,
            menu.looseTag()?"Уничтожить извлечённый маячок. Можно сохранить сигнал и оставить ложный след.":
            menu.found(menu.pick())?"Снять кусачками в рюкзаке. Пока есть заряд, снятый маячок продолжит передавать сигнал.":
            "Выбери вещь с бирюзовой рамкой. Новый маячок займёт свободную частоту на "+menu.minutes()+" мин.");
        else super.renderTooltip(g,x,y);
    }
}
