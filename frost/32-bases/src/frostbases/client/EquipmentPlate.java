package frostbases.client;

import frostbases.*;
import java.util.List;
import java.util.ArrayList;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import static frostbases.client.ManualScreen.*;

/** Real empty kit models on a scale drawing, or a three-frame operation.
 * Built once per open page. None of these examples can be picked up. */
final class EquipmentPlate {
    record Sample(ItemStack sample,String legend,String ref){}
    final List<Sample> samples=new ArrayList<>(3);
    final String key;
    final boolean family;
    int focus=-1;

    EquipmentPlate(String part){
        key=part;
        for(var style:EquipmentSeries.values()){
            var stack=FrostBases.illustration(part,style);
            if(stack.isEmpty())break;
            String name=switch(style){
                case STANDARD -> "НИИ «Мороз»";
                case DESPICABLE -> "Грю";
                case PHINEAS -> "Фуфелшмертц";
            };
            samples.add(new Sample(stack,name,part));
        }
        family=!samples.isEmpty();
        if(family)return;
        switch(part){
            case "repair_kit" -> row("wedge","Трещина","concrete","Секция","repair_kit","Запаять");
            case "finder","cutters" -> row("finder","Проверить всё","mark","Найти метку","cutters","Снять");
            case "mark" -> row("mark","Маячок","minecraft:spyglass","Закрепить","finder","Слушать");
            case "loose" -> row("cutters","Снять","mark","Оставить след","finder","Или погасить");
            case "pack" -> row("charger","Зарядить","pack","Взять в путь","drill","Передать ток");
            case "tester" -> row("cell","Источник","cable","Провод","lamp","Нагрузка");
            case "drill" -> row("charger","Зажим","drill","Удерживать","vault","Или к замку");
            case "tuner" -> row("tuner","Перемычка","lock","Дорожки","beam","Или игла");
            case "lock_probe" -> row("vault","Замок","lock_probe","Резонатор","drill","Или бур");
            case "wedge" -> row("wedge","Ослабить","minecraft:iron_pickaxe","Кирка","drill","Или бур");
            case "spanner" -> row("spanner","Монтаж","battery","Накопитель","tester","Проверка");
            case "aerial" -> row("aerial","Антенна","finder","Приёмник","dispatch","Вышка");
            case "air_filter","respirator" -> row("respirator","Надеть","air_filter","Заменить","blower","Вытяжка");
            case "mechanical_seal" -> row("minecraft:oak_door","Закрыть","mechanical_seal","Опечатать","trip","Для тревоги");
            case "impression" -> row("lens","Камера","viewer","Автокадр","impression","Отпечаток");
            case "pass","issued" -> row("pass","Бланк","lock","Записать","shutter","Проверить");
            case "optic" -> row("minecraft:glass","Стекло","create:sand_paper","Полировка","optic","Оптика");
            case "escapement" -> row("trip","Концевик","bell","Звонок","escapement","Завод");
            case "cassette" -> row("last_seal","Пульт","cassette","Кассета","escape","Выход");
            case "round" -> row("round","Боеприпас","lancer","Одиночная","ratchet","Спаренная");
            case "resin_dose","frost_dose","mist_dose" -> row(part,"Смесь","diffuser","На проход","blower","На комнату");
            case "winding" -> row("create:copper_sheet","Лист","create:shaft","Вал","winding","Обмотка");
            case "board","servo","radio","driver" -> {
                String start=part.equals("board")?"substrate":part.equals("servo")?"winding":"board";
                row(start,"Деталь","fabricator","Станция",part,"Результат");
            }
            case "substrate" -> row("create:basin","Чаша","create:mechanical_press","Пресс",part,"Основа");
            case "builders_chalk" -> row(part,"Во вторую руку","timber","Кладка",part,"Проверить");
            case "timber","concrete","composite","steel","masonry" -> row("wedge","Клин",part,"Преграда","repair_kit","Ремонт");
        }
    }

    private void row(String a,String A,String b,String B,String c,String C){
        var x=ManualIndex.item(a);var y=ManualIndex.item(b);var z=ManualIndex.item(c);
        if(x.isEmpty() || y.isEmpty() || z.isEmpty())return;
        samples.add(new Sample(x,A,a));samples.add(new Sample(y,B,b));samples.add(new Sample(z,C,c));
    }

    interface Select {boolean apply(int x,int y,int w,int h,String hint,int i);}
    static void print(GuiGraphics g,ItemStack icon,int x,int y,int size){
        var p=g.pose();
        p.pushPose();
        p.translate(x,y,0);
        // Keep Z unchanged so the image still sits on the drawing,
        // under the tooltips and under the device's metal trim.
        // Scale the projection only. Tilting the normals dims the model at zoom.
        p.last().pose().scale(size/16f,size/16f,1);
        g.renderFakeItem(icon,0,0);
        p.popPose();
    }
    int show(GuiGraphics g,Font f,int x,int y,int w,int pageHeight,Select select){
        if(samples.isEmpty())return 0;
        boolean large=focus>=0;
        int tile=large?Math.clamp(pageHeight-74,64,116):pageHeight<220?27:family?42:36;
        int height=tile+22,cell=(w-10)/3;
        Folio.board(g,x,y,w,height);
        int start=large?focus:0,end=large?focus+1:samples.size();
        for(int i=start;i<end;i++){
            int u=large?x+5:x+5+i*cell,cw=large?w-10:cell;
            var sample=samples.get(i);
            String name=sample.sample.getHoverName().getString();
            boolean hot=select.apply(u,y+2,cw,height-4,large?"Свернуть":name+" · "+(family || sample.ref.equals(key)?"Рассмотреть":"Открыть страницу"),i);
            if(hot)g.fill(u+2,y+4,u+cw-2,y+height-4,0x2933c699);
            if(!large && i!=0){
                g.fill(u,y+5,u+1,y+height-5,0x6aede2b8);
                if(!family)g.drawString(f,"›",u-1,y+tile/2,GOLD,false);
            }
            int cx=u+cw/2;
            if(large || cw>86){
                g.fill(u+6,y+6,u+16,y+7,hot?GOLD:IRON);
                g.fill(u+6,y+7,u+7,y+13,hot?GOLD:IRON);
                g.drawString(f,large?"–":family?"+":Integer.toString(i+1),u+cw-12,y+6,hot?GOLD:MINT,false);
            }
            g.fill(cx-tile/2,y+tile+4,cx+tile/2,y+tile+5,0x70122023);
            print(g,sample.sample,cx-tile/2,y+4,tile);
            String label=large?sample.legend+"  ·  "+name:sample.legend;
            Dials.line(g,f,label,u+4,y+height-13,cw-8,hot?GOLD:PALE,true);
        }
        return height+6;
    }
}
