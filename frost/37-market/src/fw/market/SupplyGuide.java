package fw.market;

import fw.market.ShopCatalog.Offer;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** Local advice only. A transaction still needs an open page at that particular resident. */
final class SupplyGuide {
    private static final int INK=0x493728, GREEN=0x165740, RUST=0x814722;
    private static final String[] TABS={"Электроника","Механика","Настои","Ферма"};

    static boolean available() {
        return Shops.settlement().values().stream().flatMap(List::stream).anyMatch(Offer::repeatable);
    }

    static void show(ServerPlayer p,String face,Runnable back,Runnable swap) {
        open(p,switch (face) {case "crow"->0;case "beaver"->1;case "walrus"->3;default->2;},back,swap);
    }

    private static void open(ServerPlayer p,int part,Runnable back,Runnable swap) {
        Map<Supply,Offer> offers=new EnumMap<>(Supply.class);
        Shops.settlement().values().forEach(rows->rows.forEach(o->{if(o.repeatable())offers.put(o.supply(),o);}));
        if (offers.isEmpty()) {back.run();return;}
        boolean brews=offers.containsKey(Supply.WART)||offers.containsKey(Supply.SAND);
        boolean kelp=offers.containsKey(Supply.KELP);
        if(part==3&&!kelp)part=brews?2:0;
        if(part==2&&!brews)part=0;
        var bag=Bag.of(p);
        var u=new Page("letter","Обмен  ·  "+TABS[part],"Сырьё за товар    ·    без монет");
        u.skin("letter");
        int width=372/(2+(kelp?1:0)+(brews?1:0)),next=0;
        for(int i=0;i<TABS.length;i++){
            if(i==2&&!brews||i==3&&!kelp)continue;
            int target=i,x=16+next++*width;
            Runnable select=()->open(p,target,back,swap);
            if(i==part) u.primary(x,43,width-4,19,TABS[i],select);
            else u.button(x,43,width-4,19,TABS[i],select);
        }
        switch(part) {
            case 0 -> {
                order(u,bag,69,"Ворон",offers.get(Supply.QUARTZ));
                step(u,110,"create:electron_tube","Лампа","Кварц и 8 пыли редстоуна дают розовый кварц. Натри наждачкой и положи над железным листом.");
                step(u,150,"create:crushing_wheel","Своя добыча","7 ламп, 7 латунных корпусов и 7 верстаков дают 21 сборщик для пары колёс. Кварц из диорита дают колёса, жёрнов не подойдёт.");
            }
            case 1 -> {
                order(u,bag,69,"Бобёр",offers.get(Supply.BURNER));
                step(u,110,"create:mechanical_press","Холодный пресс","Положи железные слитки под пресс и крути рукоятку. Отнеси листы Бобру. Пустой корпус ему не нужен.");
                step(u,150,"create:brass_sheet","Подогрев","Под чашей поставь горелку, дай ей уголь. Смешай по слитку меди и цинка при 32 об/мин. Получишь два слитка латуни. Прокатка даст два листа.");
            }
            case 3 -> {
                order(u,bag,69,"Морж",offers.get(Supply.KELP));
                step(u,110,"minecraft:kelp","Посадка","Поставь росток под водой на дно. Срежь верхушку, а нижний стебель оставь расти.");
                step(u,150,"minecraft:dried_kelp","Сушка","Высуши ламинарию в печи. На производстве из неё делают ремни, а у причала её меняют на еду.");
            }
            default -> {
                order(u,bag,69,"Морж",offers.get(Supply.SAND));
                order(u,bag,110,"Йети",offers.get(Supply.WART));
                step(u,150,"minecraft:sugar","Стремительность","Посади один нарост. Второй смешай с водой в горячей чаше, затем добавь сахар. Разлей зелье стремительности по бутылочкам.");
            }
        }
        u.button(16,193,112,21,"Назад",back);
        if(swap!=null)u.primary(134,193,250,21,"Обмен в этой лавке",swap);
        else u.text(142,200,238,"Обмен на месте, без монет и очереди.",GREEN);
        u.hint("Эти обмены можно повторять. Запас общий только у товаров за монеты.");
        u.show(p);
    }

    private static void order(Page u,Bag bag,int y,String name,Offer o) {
        u.note(16,y,368,37,"personal");
        if(o==null) {u.text(28,y+14,332,name+"   ·   Поставка недоступна",INK);return;}
        int have=bag.count(o.goods().sample());
        u.bigIcon(23,y+8,21,o.goods().id(),o.line());
        u.text(50,y+7,176,name+"   ·   "+o.goods().label(),INK);
        u.text(50,y+21,161,"С собой "+have+" из "+o.goods().amount(),have>=o.goods().amount()?GREEN:RUST);
        u.bigIcon(224,y+8,21,o.receive().id(),o.line());
        u.text(252,y+7,126,o.receive().label(),GREEN);
        u.text(252,y+21,126,"Можно повторить",INK);
    }

    private static void step(Page u,int y,String icon,String title,String body) {
        u.panel(16,y,368,37);
        u.bigIcon(23,y+8,21,icon,title);
        u.wrap(51,y+5,327,3,body);
    }
}
