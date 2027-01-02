package fw.market;

import fw.market.ShopCatalog.Offer;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** A pocket list built only from the loaded stock. Prices belong to each counter. */
final class SupplyGuide {
    private static final int INK=0x493728,GREEN=0x165740,RUST=0x814722;
    private static final String[] TABS={"Электрика","Котельная","Настои","Ферма"};
    private static final Supply[][] ROWS={{Supply.QUARTZ},{Supply.BURNER,Supply.ASH},{Supply.RODS,Supply.WART,Supply.SAND},{Supply.KELP}};

    static boolean available(){
        return Shops.settlement().values().stream().flatMap(List::stream).anyMatch(Offer::repeatable);
    }
    static void show(ServerPlayer p,String face,Runnable back,Runnable swap){
        open(p,switch(face){case "crow","sable"->0;case "beaver"->1;case "walrus"->3;default->2;},back,swap);
    }
    private static void open(ServerPlayer p,int part,Runnable back,Runnable swap){
        Map<Supply,List<Offer>> offers=new EnumMap<>(Supply.class);
        Shops.settlement().values().forEach(rows->rows.forEach(o->{
            if(o.repeatable()&&OfferRules.visible(p,o))offers.computeIfAbsent(o.supply(),k->new ArrayList<>()).add(o);
        }));
        var tabs=new ArrayList<Integer>();
        for(int i=0;i<ROWS.length;i++)if(Arrays.stream(ROWS[i]).anyMatch(offers::containsKey))tabs.add(i);
        if(tabs.isEmpty()){back.run();return;}
        if(!tabs.contains(part))part=tabs.getFirst();
        var bag=Bag.of(p);
        var u=new Page("letter","Путевая накладная","Сырьё за товар    ·    без монет");
        u.skin("letter");
        int width=372/tabs.size(),x=16;
        for(int target:tabs){
            Runnable select=()->open(p,target,back,swap);
            if(target==part)u.primary(x,43,width-4,19,TABS[target],select);
            else u.button(x,43,width-4,19,TABS[target],select);
            x+=width;
        }
        int y=68;
        for(var service:ROWS[part])if(offers.containsKey(service)){
            var list=offers.get(service);
            list.sort(Comparator.comparingInt(o->o.goods().amount()));
            order(u,bag,p,y,list);y+=40;
        }
        if(part==0){
            step(u,y,"create:electron_tube","Кварц и восемь щепоток редстоуна дают розовый кварц. Натри наждачкой, добавь железный лист.");
            step(u,y+40,"create:crushing_wheel","В дробильных колёсах диорит отдаёт кварц. На пару колёс нужен 21 механический сборщик.");
        }else if(part==1){
            step(u,y,"create:brass_ingot","Пресс работает и без нагрева. Горелка уже с ифритом. Дай уголь и смешай медь с цинком в чаше при 32 об/мин.");
        }else if(part==3){
            step(u,y,"minecraft:kelp","Посади на дне. Срезай макушку, оставляя нижний стебель. Морж обменяет сухие листья на припасы.");
            step(u,y+40,"create:belt_connector","Два ряда по три сушёных листа на верстаке дают ремень для передачи вращения.");
        }
        u.button(16,193,118,21,"Назад",back);
        if(swap!=null)u.primary(140,193,244,21,"Обмен в этой лавке",swap);
        u.show(p);
    }
    private static void order(Page u,Bag bag,ServerPlayer p,int y,List<Offer> list){
        var o=list.getFirst();
        var s=o.supply();
        int remaining=s.allowance(Ledger.data().getCompound("shops"),p.getStringUUID(),Shops.active());
        u.note(16,y,368,37,"personal");
        u.bigIcon(23,y+8,21,o.receive().id(),o.line());
        u.text(50,y+7,155,o.receive().label(),INK);
        u.text(50,y+21,155,remaining==0?"Пополнение · "+Shops.time():s.quota()>0?"Для тебя · "+remaining+" из "+s.quota():"Можно повторять",remaining==0?RUST:GREEN);
        for(int i=0;i<list.size()&&i<2;i++){
            var row=list.get(i);var goods=row.goods();int top=y+3+i*15;
            var role=ShopRole.values().stream().filter(r->row.id().startsWith(r.face+".")).findFirst().orElseThrow();
            int have=bag.count(goods.sample());
            u.icon(206,top,goods.id(),goods.name()+" · в сумке "+have);
            u.text(225,top+3,156,role.name+" · "+goods.label(),have>=goods.amount()?GREEN:RUST);
        }
    }
    private static void step(Page u,int y,String icon,String body){
        u.panel(16,y,368,37);
        u.bigIcon(23,y+8,21,icon,body);u.wrap(51,y+5,327,3,body);
    }
}
