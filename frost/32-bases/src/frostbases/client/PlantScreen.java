package frostbases.client;

import frostbases.*;
import static frostbases.PowerType.*;
import static frostbases.PlantMenu.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;

final class PlantScreen extends WorkDesk<PlantMenu> {
    PlantScreen(PlantMenu m,Inventory inv,Component title){super(m,inv,title,m.series);}
    @Override public void init(){
        super.init();
        if(menu.type!=SHREDDER)key(143,5,92,17,()->KEEP,()->menu.saving()?"Без резерва":"С резервом",()->true,BRASS);
        if(menu.type==FABRICATOR){
            key(171,25,60,21,()->PORTS,()->menu.automated()?"Линия":"Вручную",()->true,BRASS);
            key(11,92,111,18,()->request(menu.plan(),hasShiftDown()),()->hasShiftDown()?"Подать серию":"Подать детали",()->hasShiftDown() || missing(),ON);
            key(125,92,108,18,()->EJECT,()->menu.current()>0?"Снять заготовку":"Забрать всё",
                ()->!menu.empty() || menu.current()>0,BRASS);
        }else if(menu.type==SHREDDER){
            key(39,87,166,21,()->DESTROY,()->"Уничтожить оригинал",
                ()->menu.selected()>=0 && menu.current()>=menu.max() && menu.max()>0,HOT);
        }
    }
    private boolean missing(){
        for(int i=0;i<3;i++)if(!menu.getSlot(i).hasItem())return true;
        return false;
    }
    private int jig(){
        for(int i=0;i<Pattern.values().length;i++)if(over(12+i*25,25,23,21))return i;
        return -1;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(menu.type==FABRICATOR && button==1 && menu.getCarried().isEmpty()){
            mouseX=(int)x;mouseY=(int)y;
            int index=jig();
            if(index>=0 && WorkshopHelp.open(Pattern.values()[index].result()))return true;
            for(int j=0;j<4;j++){
                var slot=menu.getSlot(j);
                if(!slot.hasItem() && isHovering(slot.x,slot.y,16,16,x,y) &&
                    WorkshopHelp.open(j==3?menu.plan().result():new ItemStack(menu.plan().ingredient(j))))return true;
            }
        }
        if(button==0 && menu.getCarried().isEmpty()){
            mouseX=(int)x;mouseY=(int)y;
            if(menu.type==FABRICATOR && jig()>=0){
                if(menu.empty() && menu.current()==0)mark(jig());
                return true;
            }
            if(menu.type==SHREDDER)for(var slot:menu.slots)if(over(slot.x,slot.y,16,16)){
                if(menu.canCut(slot.getContainerSlot()))mark(SELECT+slot.getContainerSlot());
                return true;
            }
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        super.render(g,x,y,partial);
        if(menu.type!=SHREDDER && over(143,5,92,17)){
            tip(g,menu.saving()?"Без резерва. Когда генераторы встанут, станок сохранит работу и не тронет складские батареи. Прямой вход FE остаётся открыт.":"С резервом. Когда тока не хватает, станок берёт энергию из батарей на линии. Переключи, чтобы оставить заряд охране.");
            return;
        }
        if(menu.type==FABRICATOR){
            int i=jig();
            if(i>=0){
                var plan=Pattern.values()[i];
                String text=plan.result().getHoverName().getString()+" × "+plan.batch+" · "+plan.work+" FE";
                if(WorkshopHelp.available())text+="\nПКМ · открыть рецепт";
                tip(g,text+(menu.empty() && menu.current()==0?"":"\nОсвободи станок для смены формы."));return;
            }
            if(over(11,92,111,18)){
                String problem=menu.shortage(menu.plan(),hasShiftDown());
                tip(g,problem.isEmpty()?"Заполнить гнёзда на одну пайку. Удерживай Shift для партии по запасу деталей и месту в лотке.":problem);
            }
            if(over(171,25,60,21))tip(g,"Линия открывает подачу деталей сверху и выдачу снизу. Сигнал красного камня приостанавливает пайку.");
            if(over(125,92,108,18) && menu.current()>0)tip(g,"Вернуть все детали и прервать пайку. Уже израсходованная энергия потеряется.");
            for(int j=0;j<4;j++){
                var slot=menu.getSlot(j);
                if(!slot.hasItem() && over(slot.x,slot.y,16,16)){
                    ItemStack ghost=j==3?menu.plan().result():new ItemStack(menu.plan().ingredient(j));
                    g.renderTooltip(font,ghost,x,y);
                }
            }
        }
    }
    @Override void draw(GuiGraphics g){
        plate(g,title.getString());
        if(menu.type==FABRICATOR)solder(g);
        else if(menu.type==SHREDDER)cut(g);
        else dock(g);
    }
    private void solder(GuiGraphics g){
        for(var plan:Pattern.values()){
            int i=plan.ordinal(),x=12+i*25;
            boolean selected=plan==menu.plan();
            pad(g,x,25,23,21,selected?0xff966036:DARK,selected?BRASS:jig()==i?PAPER:edge);
            g.renderFakeItem(plan.result(),x+4,27);
        }
        for(int i=0;i<4;i++){
            var slot=menu.getSlot(i);
            if(!slot.hasItem())ghost(g,i==3?menu.plan().result():new ItemStack(menu.plan().ingredient(i)),slot.x,slot.y);
            if(i<2)writing(g,"+",slot.x+19,58,8,edge);
        }
        scale(g,103,54,88,menu.current(),menu.max(),menu.stopped()?HOT:ON);
        writing(g,menu.rate()+" FE/т",106,65,84,PAPER);
        var out=menu.getSlot(3).getItem();
        String status=menu.stopped()?"Остановлен красным камнем":
            !out.isEmpty() && out.getCount()+menu.plan().batch>out.getMaxStackSize()?"Лоток заполнен":
            menu.starved()?menu.interruption():missing() && !out.isEmpty()?"Готово · "+out.getHoverName().getString()+" × "+out.getCount():menu.plan().result().getHoverName().getString()+" × "+menu.plan().batch+
            (missing()?" · нужны детали":"");
        writing(g,status,14,80,219,menu.stopped() || menu.starved()?HOT:PAPER);
    }
    private void dock(GuiGraphics g){
        boolean empty=menu.empty();
        if(empty)ghost(g,Part.PACK.stack(),25,47);
        writing(g,empty?"Вставь прибор в зажим":menu.getSlot(0).getItem().getHoverName().getString(),58,31,168,PAPER);
        scale(g,58,48,165,menu.current(),menu.max(),ON);
        writing(g,empty?"Аккумулятор, бур, приёмник":menu.current()+" / "+menu.max()+" FE",58,64,174,ON);
        String line=empty?"Нажми на станцию с прибором в руке":menu.current()==menu.max()?"Заряжено · забери пустой рукой":
            menu.stopped()?"Остановлена красным камнем":menu.starved()?menu.interruption():"Заряд · "+menu.rate()+" FE/т";
        writing(g,line,13,91,224,BRASS);
    }
    private void cut(GuiGraphics g){
        int selected=menu.selected();
        boolean ready=menu.current()>=menu.max() && menu.max()>0;
        writing(g,menu.finished()?"Оригинал уничтожен":selected<0?"Выбери свою книгу в рюкзаке":pack.getItem(selected).getHoverName().getString(),14,29,216,PAPER);
        writing(g,selected<0?"Только подписанный оригинал":"Безвозвратно. Копии сохранятся.",14,43,216,selected<0?MUTED:HOT);
        for(var slot:menu.slots){
            int i=slot.getContainerSlot();
            if(menu.canCut(i))socket(g,slot.x,slot.y,i==selected?0xffae5927:0xff307467);
        }
        scale(g,15,62,69,menu.current(),menu.max(),ready?ON:BRASS);
        writing(g,ready?"Ножи готовы":"Заряд привода",90,62,132,ready?ON:BRASS);
        if(!ready && menu.starved())writing(g,menu.interruption(),15,74,213,HOT);
    }
}
