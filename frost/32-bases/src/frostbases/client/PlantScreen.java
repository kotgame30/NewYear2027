package frostbases.client;

import frostbases.*;
import static frostbases.PowerType.*;
import static frostbases.PlantMenu.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;

final class PlantScreen extends WorkDesk<PlantMenu> {
    private final Dials.Hand needle=new Dials.Hand();
    PlantScreen(PlantMenu m,Inventory inv,Component title){super(m,inv,title,m.series);}
    @Override public void init(){
        super.init();
        if(menu.type!=SHREDDER)latch(143,5,92,17,()->KEEP,()->menu.saving()?"Без резерва":"С резервом",()->true,()->!menu.saving(),BRASS);
        if(menu.type==FABRICATOR){
            latch(164,25,70,21,()->PORTS,()->menu.automated()?"Линия":"Вручную",()->true,menu::automated,BRASS);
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
            if(over(164,25,70,21))tip(g,"Вручную выбери изделие и подай детали из рюкзака. В режиме «Линия» заготовки поступают сверху, готовые изделия выходят снизу. Сигнал красного камня приостанавливает пайку.");
            if(over(100,49,95,27))tip(g,"Пайка · "+menu.current()+" из "+menu.max()+" FE. Утюжок проходит всю дорожку за один цикл.");
            if(over(213,125,19,62))tip(g,"Три лампы сверху вниз соответствуют гнёздам слева направо. Горит зелёная — деталь на месте.");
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
            brass.slot(g,x,25,23,21,selected?2:jig()==i?3:0);
            g.renderFakeItem(plan.result(),x+4,27);
            if(selected)g.fill(x+4,44,x+19,46,brass.highlight);
        }
        for(int i=0;i<4;i++){
            var slot=menu.getSlot(i);
            if(!slot.hasItem())ghost(g,i==3?menu.plan().result():new ItemStack(menu.plan().ingredient(i)),slot.x,slot.y);
            if(i<3)brass.bulb(g,222,133+23*i,slot.hasItem()?Dials.GREEN:Dials.OFF);
        }
        // The tip and the tinned pads follow actual work, including a stalled joint.
        double work=Dials.ratio(menu.current(),menu.max());
        int tip=(int)Math.round(76*work), hot=menu.stopped() || menu.starved()?HOT:brass.highlight;
        if(tip>0)g.fill(107,55,107+tip,56,hot);
        for(int i=0;i<8 && 10*i<tip;i++){
            g.fill(105+10*i,58,109+10*i,61,0xffa3bdc1);
            g.fill(106+10*i,58,108+10*i,59,0xfff8ffed);
        }
        brass.part(g,104+tip,46,189,150,21,18);
        if(tip>0 && menu.rate()>0 && !menu.stopped())g.fill(106+tip,59,109+tip,61,0xffffca59);
        writing(g,Math.round(work*100)+"%",105,65,28,ON);
        Dials.line(g,font,menu.rate()+" FE/такт",134,65,57,PAPER,true);
        var out=menu.getSlot(3).getItem();
        boolean stuck=!out.isEmpty() && out.getCount()+menu.plan().batch>out.getMaxStackSize(), need=missing();
        String status=menu.stopped()?"Убери сигнал красного камня":stuck?"Освободи лоток справа":
            menu.starved()?menu.interruption():need && !out.isEmpty()?"Готово · "+out.getHoverName().getString()+" × "+out.getCount():
            (need?"Подай детали · ":"")+menu.plan().result().getHoverName().getString()+" × "+menu.plan().batch;
        if(need && out.isEmpty() && !menu.stopped() && !menu.starved()){
            String issue=menu.shortage(menu.plan(),false);
            if(!issue.isEmpty())status=issue;
            else{
                int last=-1,empty=0;
                for(int i=0;i<3;i++)if(!menu.getSlot(i).hasItem()){last=i;empty++;}
                // The exact missing part is visible to the operator only.
                // Keep its name off the machine's public inspection data.
                if(empty==1)status="В рюкзаке · "+menu.plan().ingredient(last).getDescription().getString();
            }
        }
        writing(g,status,15,81,215,menu.stopped() || menu.starved() || stuck?HOT:PAPER);
    }
    private void dock(GuiGraphics g){
        boolean empty=menu.empty(), charged=!empty && menu.max()>0 && menu.current()>=menu.max();
        if(empty)ghost(g,Part.PACK.stack(),25,47);
        double value=Dials.ratio(menu.current(),menu.max());
        brass.gauge(g,181,31,1,needle.read(value));
        brass.glass(g,14,132,14,46,value,0xff4cbb90);
        brass.glass(g,216,132,14,46,value,0xff4cbb90);
        writing(g,empty?"Вставь прибор в зажим":menu.getSlot(0).getItem().getHoverName().getString(),58,31,118,PAPER);
        scale(g,58,47,116,menu.current(),menu.max(),ON);
        writing(g,empty?"Аккумулятор, бур, приёмник":menu.current()+" / "+menu.max()+" FE",58,66,171,ON);
        String line=empty?"Нажми на станцию с прибором в руке":charged?"Заряжено · забери пустой рукой":
            menu.stopped()?"Убери сигнал красного камня":menu.starved()?menu.interruption():"Заряд · "+menu.rate()+" FE за такт";
        brass.bulb(g,22,96,empty?Dials.OFF:charged?Dials.GREEN:menu.starved() || menu.stopped()?Dials.RED:Dials.AMBER);
        writing(g,line,32,92,197,charged?ON:BRASS);
    }
    private void cut(GuiGraphics g){
        int selected=menu.selected();
        boolean ready=menu.current()>=menu.max() && menu.max()>0;
        if(selected>=0)g.renderFakeItem(pack.getItem(selected),17,33);
        else ghost(g,new ItemStack(Items.WRITTEN_BOOK),17,33);
        writing(g,menu.finished()?"Оригинал уничтожен":selected<0?"Выбери свою книгу в рюкзаке":pack.getItem(selected).getHoverName().getString(),41,30,187,PAPER);
        writing(g,selected<0?"Только подписанный оригинал":"Безвозвратно. Копии сохранятся.",41,43,187,selected<0?MUTED:HOT);
        for(var slot:menu.slots){
            int i=slot.getContainerSlot();
            if(menu.canCut(i))brass.slot(g,slot.x-1,slot.y-1,18,18,i==selected?2:1);
        }
        scale(g,15,61,83,menu.current(),menu.max(),ready?ON:BRASS);
        brass.bulb(g,109,65,ready?Dials.GREEN:menu.starved()?Dials.RED:Dials.AMBER);
        writing(g,ready?"Ножи готовы":"Заряд привода",118,61,108,ready?ON:BRASS);
        if(!ready && menu.starved())writing(g,menu.interruption(),15,74,213,HOT);
    }
}
