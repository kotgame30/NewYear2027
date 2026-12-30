package frostbases.client;

import frostbases.*;
import static frostbases.PowerType.*;
import static frostbases.FittingMenu.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class FittingScreen extends WorkDesk<FittingMenu>{
    FittingScreen(FittingMenu m,Inventory inv,Component title){super(m,inv,title,m.series);}
    @Override public void init(){
        super.init();
        if(menu.type!=CABLE)key(137,90,94,19,()->SETTINGS,()->"Настройка",()->true,BRASS);
        if(menu.type.portable()){
            key(161,25,69,18,()->REMOVE_PACK,()->"Извлечь",menu::battery,ON);
            key(161,68,69,18,()->REMOVE_RADIO,()->"Снять",menu::radio,ON);
            latch(13,90,121,19,()->PAIR,()->menu.radio()?menu.selected()?"Сменить узел":"Найти узел":"Линия "+menu.channel(),menu::radio,menu::reception,BRASS);
        }
        if(menu.type==DISPATCH)key(161,28,69,18,()->REMOVE_ANTENNA,()->"Снять",menu::aerial,ON);
        if(menu.type.embedded() || menu.lined())key(161,menu.type.portable()?47:57,69,18,()->REMOVE_WALL,()->"Разобрать",menu::lined,BRASS);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==1 && menu.type==DISPATCH && isHovering(14,27,142,21,x,y))return WorkshopHelp.open(Part.AERIAL.stack());
        if(button==1 && menu.type.portable()){
            if(isHovering(14,24,142,19,x,y))return WorkshopHelp.open(Part.PACK.stack());
            if(isHovering(14,68,142,19,x,y))return WorkshopHelp.open(Part.RADIO.stack());
        }
        if(button==0)for(var slot:menu.slots)if(isHovering(slot.x,slot.y,16,16,x,y)){
            int id=slot.getContainerSlot();
            if(menu.choice(id))mark(INSERT+id);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override protected void renderTooltip(GuiGraphics g,int x,int y){
        if(menu.type.portable() && (over(12,66,142,21) || over(13,90,121,19))){
            tip(g,"Поставь свой передатчик на ту же линию. Радиомодуль ищет его в пределах "+menu.radius()+" блоков. С мачтой до "+menu.boosted()+". Сверь номер на корпусе передатчика. Питание подай отдельно.");
        }else if(menu.type==DISPATCH && over(12,25,142,25)){
            tip(g,"Подсоедини проводом к посту. На вынесенном приборе выставь ту же линию и вставь радиомодуль. С мачтой связь дотянется дальше.");
        }else if(menu.type.portable() && over(12,24,142,20)){
            tip(g,"Положи аккумулятор в отсек. При обрыве кабеля прибор перейдёт на него. Старый аккумулятор вернётся в сумку.");
        }else if(menu.type.embedded() && over(12,menu.type.portable()?46:56,142,20)){
            tip(g,"Выбери один цельный блок стены в рюкзаке. При разборке он вернётся.");
        }else if(over(9,115,24,84))tip(g,"Выбери в рюкзаке подсвеченную деталь. Она сразу встанет в своё гнездо.");
        else super.renderTooltip(g,x,y);
    }
    private void terminal(GuiGraphics g,int y,int state){
        g.fill(12,y-2,158,y+18,0xff121c20);
        g.fill(13,y-1,157,y+17,shell);
        g.fill(12,y-2,14,y+18,edge);
        brass.bulb(g,150,y+7,state);
    }
    @Override void draw(GuiGraphics g){
        plate(g,title.getString());
        var type=menu.type;
        if(type.portable() || type==DISPATCH){
            boolean cell=type.portable(),has=cell?menu.battery():menu.aerial();
            var part=(cell?Part.PACK:Part.AERIAL).stack();
            int y=cell?26:29;
            terminal(g,y,!has?Dials.OFF:!cell || menu.charge()>0?Dials.GREEN:Dials.RED);
            socket(g,17,y,DARK);
            if(has)g.renderFakeItem(part,17,y);else ghost(g,part,17,y);
            writing(g,cell?has?menu.charge()+" FE":"Аккумулятор":has?"Антенна на мачте":"Антенна",40,y-1,103,has?ON:PAPER);
            int seconds=menu.charge()/20/Math.max(1,menu.load());
            String mode=!cell?has?"Дальний эфир":"Ближний эфир":!has?"Гнездо пусто":menu.charge()==0?"Разряжен":
                menu.using()?seconds<60?"Осталось "+seconds+" с":"Осталось ≈ "+seconds/60+" мин":menu.load()==0?"В резерве":"Внешнее питание";
            writing(g,mode,40,y+9,103,MUTED);
        }else{
            writing(g,type==CABLE?"Скрытая проводка":"Врезная рама",14,29,212,BRASS);
            writing(g,type==CABLE?"Материал влияет на защиту кабеля.":"Лицевая часть останется доступна.",14,41,217,MUTED);
        }
        int v=type.portable()?48:58;
        if(type.embedded() || menu.lined()){
            terminal(g,v,menu.lined()?Dials.GREEN:Dials.OFF);
            socket(g,17,v,DARK);
            if(menu.lined())g.renderFakeItem(menu.wall(),17,v);
            writing(g,menu.lined()?menu.wall().getHoverName().getString():"Материал стены",40,v-1,103,PAPER);
            writing(g,type==CABLE?menu.cableProtection():menu.lined()?menu.paid()?"Встроен · 1 блок":"Встроен":"Нужен один блок",40,v+9,103,MUTED);
        }else{
            writing(g,type.camera()?"Крепление камеры":"Навесной корпус",14,v-1,215,PAPER);
            writing(g,type.camera()?"Стена, пол или потолок.":"Закрепи поверх целой стены.",14,v+9,215,MUTED);
        }
        if(type.portable()){
            terminal(g,69,menu.reception()?Dials.GREEN:menu.radio()?Dials.AMBER:Dials.OFF);
            socket(g,17,69,DARK);
            if(menu.radio())g.renderFakeItem(Part.RADIO.stack(),17,69);else ghost(g,Part.RADIO.stack(),17,69);
            writing(g,menu.air(),40,68,103,menu.reception()?ON:menu.radio()?HOT:PAPER);
            writing(g,menu.radio()?menu.plate():"Связь без кабеля",40,78,103,MUTED);
        }else if(type==DISPATCH){
            writing(g,menu.plate(),14,86,119,PAPER);
            writing(g,menu.ports(),14,98,119,ON);
        }else writing(g,type==CABLE?"Выбери материал в рюкзаке":"Выбери деталь внизу",13,96,type==CABLE?215:120,ON);
        for(var slot:menu.slots)if(menu.choice(slot.getContainerSlot()))brass.slot(g,slot.x-1,slot.y-1,18,18,1);
    }
}
