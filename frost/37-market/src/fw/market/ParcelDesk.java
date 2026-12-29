package fw.market;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import static fw.market.Resident.*;
import fw.market.Legacy.Supply;

/** Build a private, ephemeral manifest out of the original configured stock.
 * The customer can compare several exact lots before a single cash decision.
 * The NPC shows just an anonymous tag on his scale to spectators. */
final class ParcelDesk {
    private ParcelDesk(){}
    static void open(ServerPlayer p, Entity npc){
        sheet(p,npc,Legacy.pantryStock(),0,List.of(),"",false);
    }
    private static void sheet(ServerPlayer p,Entity npc,List<Supply> goods,int page,List<Supply> order,String issue,boolean received){
        Bag b=Bag.of(p);
        var u=new Page("grinch",received?"Гринч  ·  Выдано":"Гринч  ·  Посылка",b.funds());
        u.skin("letter");
        String name=Cash.plain(p.getGameProfile().getName());
        var form=u.form();form.addProperty("station","parcel");
        form.addProperty("wrapped",received);form.addProperty("lots",order.size());
        long due=order.stream().mapToLong(Supply::price).sum();
        int total=Math.toIntExact(Math.min(Integer.MAX_VALUE,due));
        boolean enough=due<=b.balance()&&due>0;
        var debit=enough?Shops.debit(b,total):"";
        int pages=Math.max(1,(goods.size()+3)/4);
        int start=page*4;
        u.text(23,48,135,"Со склада",INK);
        if(pages>1)u.button(157,42,57,20,(page+1)+" / "+pages+"  ›","Другие припасы",received?null:
            ()->sheet(p,npc,goods,(page+1)%pages,order,"",false));
        for(int i=0;i<4&&start+i<goods.size();i++){
            int y=66+24*i;
            Supply item=goods.get(start+i);boolean pick=order.contains(item);
            u.icon(23,y+2,Cash.icon(item.item()),item.description());
            u.text(45,y+1,134,item.manifest(),pick?GREEN:INK);
            u.text(45,y+11,131,item.price()+" мон.",INK);
            Runnable change=()->{
                List<Supply> edit=new ArrayList<>(order);
                if(pick)edit.remove(item);else if(edit.size()<4)edit.add(item);
                sheet(p,npc,goods,page,List.copyOf(edit),"",false);
            };
            u.button(184,y,26,20,received?pick?"✓":"":pick?"−":"+",(pick?"Убрать":"Вложить")+" · "+item.name(),
                !received&&(pick||order.size()<4)?change:null);
        }
        u.text(235,50,136,received?"Выдано лично":"Получатель",INK);
        u.text(235,63,137,name,GREEN);
        if(order.isEmpty())u.wrap(235,94,129,4,"В одной посылке до четырёх разных припасов.",INK);
        for(int i=0;i<order.size();i++){
            var item=order.get(i);int y=78+18*i;
            u.icon(234,y,Cash.icon(item.item()),item.description()+"\n"+item.price()+" мон.");
            u.text(256,y+4,111,item.manifest(),INK);
        }
        u.text(236,156,135,(received?"Оплачено  ":"Итого  ")+due+" мон.",received||enough||order.isEmpty()?GREEN:RED);
        String note=received?"Посылка в инвентаре. Бирку оставил себе.":!issue.isEmpty()?issue:
            order.isEmpty()?"Бечёвка и бирка за мой счёт.":enough?debit:"Не хватает "+(due-b.balance())+" мон.";
        u.text(21,174,355,note,received?GREEN:issue.isEmpty()&&(enough||order.isEmpty())?INK:RED);
        u.button(16,190,103,23,"Припасы",()->Legacy.pantry(p,npc,page,"",false));
        if(received){
            u.button(130,190,108,23,"В лавку",()->Shops.open(p,npc));
            u.primary(244,190,139,23,"Готово",()->Page.close(p));
        }else{
            u.button(124,190,85,23,"Очистить",order.isEmpty()?null:()->sheet(p,npc,goods,page,List.of(),"",false));
            u.primary(215,190,169,23,"Забрать за "+due+" мон.",!enough?null:()->{
                var reason=Legacy.purchase(p,npc,order,total,debit,true);
                sheet(p,npc,goods,page,order,reason==null?"":reason,reason==null);
            });
        }
        u.hint(received?"Партия выдана полностью.":"Выдача в руки  ·  до оплаты заказ можно менять.");
        u.show(p);
    }
}
