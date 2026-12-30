package frostbases.client;

import frostbases.*;
import static frostbases.SupplyMenu.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Four sample vials remain on the label, even with an empty inventory.
 * Recipes describe the process. The server alone determines yields. */
final class SupplyScreen extends WorkDesk<SupplyMenu> {
    private static final int[] TINT={FRAME,0xff85dfed,BRASS,0xffdbaeea,0xffd0dadf};
    private static final int[] LABEL={0,8,59,114,188,236};
    private final ItemStack[] icons=new ItemStack[5];
    SupplyScreen(SupplyMenu menu,Inventory inv,Component title){
        super(menu,inv,title,menu.series);
        for(int i=1;i<=4;i++)icons[i]=menu.example(i);
    }
    @Override public void init(){
        super.init();
        key(8,92,55,19,()->PANEL,()->"Назад",()->true,BRASS);
        key(64,92,82,19,()->menu.armed()?SAFE:UNLOAD,
            ()->menu.armed()?"Снять взвод":"Извлечь "+menu.packed(),()->menu.armed() || menu.stopped() && menu.packed()>0,BRASS);
        if(menu.lab()){
            key(147,92,89,19,()->menu.confirm()?CONFIRM:PURGE,()->menu.confirm()?"Подтвердить":"Слить раствор",menu::discard,HOT);
            latch(8,71,81,19,()->VALVE,()->menu.pipe()?"Впуск открыт":"Впуск закрыт",()->true,menu::pipe,BRASS);
            key(90,71,69,19,()->FEED,()->menu.selected()>=0 && menu.manual()?"Налить":"Вложить",menu::loadable,ON);
            key(160,71,76,19,()->FEED_ALL,()->menu.amount(true)>1 && !menu.manual()?"Все × "+menu.amount(true):"Партия",()->menu.loadable() && !menu.manual() && menu.amount(true)>1,ON);
        }else key(147,92,89,19,()->FEED,()->"Вложить "+menu.amount(true),menu::loadable,ON);
    }
    private int sourceSlot(int id){
        for(var slot:menu.slots)if(menu.content(slot.getContainerSlot())==id)return slot.getContainerSlot();
        return -1;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(menu.lab())for(int k=1;k<=4;k++)if(isHovering(LABEL[k],24,LABEL[k+1]-LABEL[k]-1,24,x,y)){
            int id=sourceSlot(k);
            if(button==0 && id>=0)mark(PICK+id);else if(button==0 || button==1)WorkshopHelp.open(icons[k]);
            return true;
        }
        if(button==0)for(var slot:menu.slots)if(isHovering(slot.x,slot.y,16,16,x,y)){
            int id=slot.getContainerSlot();
            if(menu.content(id)>0)mark(PICK+id);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override void draw(GuiGraphics g){
        String label=menu.lab()?menu.label(menu.mix()):menu.label(1);
        plate(g,label);
        brass.bulb(g,78,13,menu.armed()?Dials.RED:menu.busy()?Dials.AMBER:Dials.OFF);
        writing(g,menu.armed()?"Взведено":menu.liquid()>0?menu.liquid()+" мБ":"Снято",86,10,57,menu.armed()?HOT:MUTED);
        brass.counter(g,font,Integer.toString(menu.count()),147,6,40,false);
        writing(g,"из "+menu.capacity(),190,10,37,MUTED);
        if(menu.lab()){
            int liquid=TINT[Math.clamp(menu.mix(),0,4)];
            brass.glass(g,13,127,16,58,Dials.ratio(menu.count(),menu.capacity()),liquid);
            brass.glass(g,215,127,16,58,Dials.ratio(menu.liquid(),250),menu.mix()>0?liquid:HOT);
            for(int i=1;i<=4;i++){
                int x=LABEL[i],width=LABEL[i+1]-x-1;
                boolean match=menu.content(menu.selected())==i;
                boolean loaded=menu.mix()==i;
                int shift=brass.key(g,x,24,width,24,true,over(x,24,width,24),match,false);
                g.renderFakeItem(icons[i],x+3,27+shift);
                writing(g,menu.label(i),x+20,31+shift,width-23,TINT[i]);
                if(loaded || match)g.fill(x+5,44,x+width-5,46,TINT[i]);
            }
            brass.bulb(g,20,59,menu.confirm()?Dials.RED:menu.loadable()?Dials.GREEN:Dials.AMBER);
            writing(g,menu.hint(),30,56,199,menu.confirm()?HOT:menu.loadable()?ON:PAPER);
        }else{
            double level=Dials.ratio(menu.count(),menu.capacity());
            for(int i=0;i<8;i++)brass.bulb(g,i<4?21:223,181-17*(i%4),i<8*level?Dials.AMBER:Dials.OFF);
            socket(g,17,35,FRAME);
            g.renderFakeItem(icons[1],17,35);
            brass.gauge(g,179,30,1,level);
            Dials.rows(g,font,menu.use(1),41,28,131,19,PAPER,false);
            scale(g,41,49,131,menu.count(),menu.capacity(),BRASS);
            writing(g,menu.hint(),17,68,212,menu.loadable()?ON:MUTED);
        }
        for(var slot:menu.slots){
            int id=slot.getContainerSlot(),c=menu.content(id);
            if(c==0)continue;
            int x=slot.x,y=slot.y;
            brass.slot(g,x-1,y-1,18,18,id==menu.selected()?2:menu.same(c)?1:0);
            g.fill(x,y+15,x+16,y+17,id==menu.selected()?PAPER:menu.lab()?TINT[c]:ON);
        }
    }
    private String source(int k){
        return switch(k){
            case 1->"Сухая порция инея или обычное зелье замедления. В смесителе понадобятся снег, лёд и вода.";
            case 2->"Сухая порция смолы. Подогрей в смесителе еловое бревно, саженец ели и воду. Мёд увеличит партию.";
            case 3->"Обычное зелье слабости. Усиление и длительность зелья не переносятся. Через трубу подавай по 250 мБ.";
            default->"Сухая порция дыма. Подогрей в смесителе древесный уголь, пшеничную муку, бумагу и воду.";
        };
    }
    @Override protected void renderTooltip(GuiGraphics g,int x,int y){
        if(menu.lab())for(int k=1;k<=4;k++)if(over(LABEL[k],24,LABEL[k+1]-LABEL[k]-1,24)){
            String action=sourceSlot(k)>=0?"Выбрать в рюкзаке":WorkshopHelp.available()?"Открыть рецепт":"";
            if(sourceSlot(k)>=0 && WorkshopHelp.available())action+=" · ПКМ для рецепта";
            tip(g,menu.label(k)+"\n"+menu.use(k)+"\n"+source(k)+(action.isEmpty()?"":"\n"+action));return;
        }
        if(menu.lab() && hoveredSlot!=null && menu.content(hoveredSlot.getContainerSlot())==0 &&
            hoveredSlot.getItem().has(net.minecraft.core.component.DataComponents.POTION_CONTENTS)){
            tip(g,hoveredSlot.getItem().getHoverName().getString()+"\nДля колбы нужен обычный флакон с одним эффектом, например зелье замедления или слабости. Этот предмет не подходит.");
            return;
        }
        if(menu.lab() && over(11,123,20,67))tip(g,"Кассета · "+menu.count()+" из "+menu.capacity()+". Сухих порций для возврата — "+menu.packed()+".");
        else if(menu.lab() && over(213,123,20,67))tip(g,"В мернике "+menu.liquid()+" из 250 мБ. Одна полная мера переходит в кассету.");
        else if(menu.lab() && over(8,71,81,19))tip(g,"Верхний вход для готового зелья из трубы. Нужен ток. Для смены вещества закрой впуск.");
        else if(menu.lab() && over(147,92,89,19))tip(g,"Остаток в мернике и разведённый раствор исчезнут. Сухие порции останутся. Сначала отключи прибор и закрой впуск.");
        else if(over(64,92,82,19))tip(g,menu.armed()?"Остановить прибор для безопасного обслуживания.":menu.lab()?"Вернуть неиспользованные сухие порции. Раствор не превратится в сухую смесь.":"Вернуть заряды в рюкзак.");
        else super.renderTooltip(g,x,y);
    }
}
