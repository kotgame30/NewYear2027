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
    private static final String[] SHORT={"","Иней","Смола","Слаб.","Дым"};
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
            key(147,92,89,19,()->menu.confirm()?CONFIRM:PURGE,()->menu.confirm()?"Слить насовсем":"Слить раствор",menu::discard,HOT);
            key(8,71,81,19,()->VALVE,()->menu.pipe()?"Впуск открыт":"Впуск закрыт",()->true,BRASS);
            key(90,71,69,19,()->FEED,()->menu.manual()?"Налить":"Вложить",menu::loadable,ON);
            key(160,71,76,19,()->FEED_ALL,()->"Все × "+menu.amount(true),()->menu.loadable() && !menu.manual() && menu.amount(true)>1,ON);
        }else key(147,92,89,19,()->FEED,()->"Вложить "+menu.amount(true),menu::loadable,ON);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0)for(var slot:menu.slots)if(isHovering(slot.x,slot.y,16,16,x,y)){
            int id=slot.getContainerSlot();
            if(menu.content(id)>0)mark(PICK+id);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override void draw(GuiGraphics g){
        String label=menu.lab()?menu.label(menu.mix()):menu.label(1);
        String extra=menu.liquid()>0?"   + "+menu.liquid()+" мБ":menu.armed()?"   •   Взведено":"";
        plate(g,label+"   "+menu.count()+" / "+menu.capacity()+extra);
        if(menu.lab()){
            for(int i=1;i<=4;i++){
                int x=8+(i-1)*57;
                boolean match=menu.content(menu.selected())==i;
                boolean loaded=menu.mix()==i;
                pad(g,x,24,56,24,match?0xff405551:DARK,loaded || match?TINT[i]:edge);
                g.renderFakeItem(icons[i],x+3,28);
                writing(g,SHORT[i],x+20,32,35,TINT[i]);
                if(loaded || match)g.fill(x+2,46,x+54,48,TINT[i]);
            }
            pad(g,8,50,228,19,DARK,edge);
            writing(g,menu.hint(),14,56,217,menu.confirm()?HOT:menu.loadable()?ON:PAPER);
        }else{
            pad(g,8,25,228,63,DARK,edge);
            socket(g,17,35,FRAME);
            g.renderFakeItem(icons[1],17,35);
            writing(g,menu.use(1),41,33,188,PAPER);
            scale(g,41,46,186,menu.count(),menu.capacity(),BRASS);
            writing(g,menu.hint(),17,68,212,menu.loadable()?ON:MUTED);
        }
        for(var slot:menu.slots){
            int id=slot.getContainerSlot(),c=menu.content(id);
            if(c==0)continue;
            int x=slot.x,y=slot.y;
            g.fill(x-1,y-1,x+17,y+17,id==menu.selected()?PAPER:menu.lab()?TINT[c]:ON);
            g.fill(x,y,x+16,y+16,id==menu.selected()?0xff845e37:0xff25444c);
        }
    }
    private String source(int k){
        return switch(k){
            case 1->"Смеситель · снег, лёд и вода. Можно залить зелье замедления.";
            case 2->"Подогрев · еловое бревно, саженец ели и вода. Мёд как связующее увеличит партию.";
            case 3->"Зелье слабости из варочной стойки. Из трубы подаётся по 250 мБ.";
            default->"Подогрев · древесный уголь, пшеничная мука, бумага и вода.";
        };
    }
    @Override protected void renderTooltip(GuiGraphics g,int x,int y){
        if(menu.lab())for(int k=1;k<=4;k++)if(over(8+(k-1)*57,24,56,24)){
            tip(g,menu.label(k)+"\n"+menu.use(k)+"\n"+source(k));return;
        }
        if(menu.lab() && over(8,71,81,19))tip(g,"Верхний вход для готового зелья из трубы. Нужен ток. Для смены вещества закрой впуск.");
        else if(menu.lab() && over(147,92,89,19))tip(g,"Остаток в мернике и разведённый раствор исчезнут. Сухие порции останутся. Сначала отключи прибор и закрой впуск.");
        else if(over(64,92,82,19))tip(g,menu.armed()?"Остановить прибор для безопасного обслуживания.":menu.lab()?"Вернуть неиспользованные сухие порции. Раствор не превратится в сухую смесь.":"Вернуть заряды в рюкзак.");
        else super.renderTooltip(g,x,y);
    }
}
