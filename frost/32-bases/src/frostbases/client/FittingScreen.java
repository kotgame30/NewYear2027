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
        if(menu.type.portable())key(161,28,69,18,()->REMOVE_PACK,()->"Извлечь",menu::battery,ON);
        if(menu.type==DISPATCH)key(161,28,69,18,()->REMOVE_ANTENNA,()->"Снять",menu::aerial,ON);
        if(menu.type.recess())key(161,57,69,18,()->REMOVE_WALL,()->"Разобрать",menu::lined,BRASS);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0)for(var slot:menu.slots)if(isHovering(slot.x,slot.y,16,16,x,y)){
            int id=slot.getContainerSlot();
            if(menu.choice(id))mark(INSERT+id);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override void draw(GuiGraphics g){
        plate(g,title.getString());
        var type=menu.type;
        if(type.portable() || type==DISPATCH){
            boolean cell=type.portable(),has=cell?menu.battery():menu.aerial();
            var part=(cell?Part.PACK:Part.AERIAL).stack();
            socket(g,17,29,DARK);
            if(has)g.renderFakeItem(part,17,29);else ghost(g,part,17,29);
            writing(g,cell?has?menu.charge()+" FE":"Аккумулятор":has?"Антенна на мачте":"Антенна",40,27,118,has?ON:PAPER);
            int seconds=menu.charge()/20/Math.max(1,menu.load());
            String mode=!cell?has?"Дальний эфир":"Ближний эфир":!has?"Гнездо пусто":menu.charge()==0?"Разряжен":
                menu.using()?"Осталось ≈ "+seconds/60+" мин":menu.load()==0?"В резерве":"Внешнее питание";
            writing(g,mode,40,39,119,MUTED);
        }else{
            writing(g,type==CABLE?"Скрытая проводка":"Врезная рама",14,29,212,BRASS);
            writing(g,type==CABLE?"Облицовка сохранит соединения.":"Лицевая часть останется доступна.",14,41,217,MUTED);
        }
        if(type.embedded() || menu.lined()){
            socket(g,17,58,DARK);
            if(menu.lined())g.renderFakeItem(menu.wall(),17,58);
            writing(g,menu.lined()?menu.wall().getHoverName().getString():"Материал стены",40,56,116,PAPER);
            writing(g,menu.lined()?menu.paid()?"Встроен · 1 блок":"Встроен":"Нужен один блок",40,68,116,MUTED);
        }else{
            writing(g,"Навесной корпус",14,57,215,PAPER);
            writing(g,"Закрепи поверх целой стены.",14,69,215,MUTED);
        }
        writing(g,type==CABLE?"Выбери материал в рюкзаке":"Выбери деталь внизу",13,96,type==CABLE?215:120,ON);
        for(var slot:menu.slots)if(menu.choice(slot.getContainerSlot()))socket(g,slot.x,slot.y,0xff286b61);
    }
}
