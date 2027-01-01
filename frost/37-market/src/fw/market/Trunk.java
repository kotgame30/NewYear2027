package fw.market;

import fw.market.Consignments.Ticket;
import fw.market.ShopCatalog.Goods;
import fw.market.ShopCatalog.Offer;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Navigation dies with the visit. Stock, quotes and reservations live in the world journal. */
final class Trunk {
    static final String GONE="Уже купили. Списано 0.";
    private static final int INK=0x302b28, GREEN=0x155345, RUST=0x82421a, RED=0x923728;
    private static final class Visit {
        Offer selection;
        boolean attempted,orders;
        int ordersOffset,lots;
    }
    private final Map<ServerPlayer,Visit> viewers=new LinkedHashMap<>();
    private final Foma actor;
    Trunk(Foma f){actor=f;}
    boolean busy(){return !viewers.isEmpty();}
    void close(){
        viewers.values().forEach(v->v.attempted=true);
        for(var p:List.copyOf(viewers.keySet()))Page.close(p);
        viewers.clear();
    }
    void open(ServerPlayer p,boolean rear){
        if(!actor.available(p)||Page.busy(p))return;
        viewers.put(p,new Visit());
        actor.voice.open(actor,p,rear);
        list(p,"",false);
    }
    private void leave(ServerPlayer p){
        var visit=viewers.remove(p);
        if(visit!=null)actor.voice.close(actor,p,visit.attempted);
    }
    private int left(Offer o){
        return Shops.remaining(Ledger.data().getCompound("shops"),"",Shops.active(),o);
    }
    // Each lot keeps its actual spot, even when sold out. A copper request is a
    // sample on the buying slip, barter displays the product you take away.
    private static int shelf(Offer o){
        if(o.swap())return 4;
        if(o.demand())return 5;
        return switch(o.group()){
            case "pool/STOCK/road" -> 0;
            case "pool/STOCK/glove" -> 6;
            case "pool/STOCK/rounds" -> 3;
            case "pool/STOCK/rare" -> 2;
            default -> 1;
        };
    }
    private static Goods laidOut(Offer o){return o.swap()?o.receive():o.goods();}
    private Map<Offer,Integer> rack(){
        var places=new LinkedHashMap<Offer,Integer>();
        for(var o:Shops.offers(actor)){
            if(!OfferRules.publicStock(o))continue;
            int k=shelf(o);
            if(!places.containsValue(k))places.put(o,k);
        }
        return places;
    }
    void display(){
        var items=new ItemStack[7];Arrays.fill(items,ItemStack.EMPTY);
        for(var entry:rack().entrySet())if(left(entry.getKey())>0)items[entry.getValue()]=laidOut(entry.getKey()).sample();
        actor.cargo(items);
    }

    private Page page(ServerPlayer p,String title,Bag bag){
        var visit=viewers.get(p);
        long shift=actor.shift();
        return new Page("foma","Фома  ·  "+title,bag.funds()).bind(
            ()->visit!=null&&viewers.get(p)==visit&&actor.shift()==shift&&actor.available(p),
            ()->{if(viewers.get(p)==visit)leave(p);},false);
    }

    private Page slip(ServerPlayer p,String label,Bag bag){
        var page=page(p,label,bag);page.skin("waybill");
        page.text(41,17,89,label,0xffdb89);
        page.text(17,37,106,"У тебя "+bag.balance()+" мон.",INK);
        return page;
    }
    private void tabs(Page u,ServerPlayer p,Ticket ticket,boolean back){
        Runnable book=()->orders(p,"",false);
        u.button(12,211,81,20,"Багажник",()->{
            if(visible(p).isEmpty())Page.close(p);else list(p,"",false);
        });
        if(back)u.button(98,211,83,20,ticket==null?"Все заказы":"Назад",book);
        else u.button(98,211,83,20,"Условия",()->terms(p,book));
        u.button(113,32,65,17,Shops.time(),"Смена, торг и личный заказ",()->terms(p,book));
    }
    private void terms(ServerPlayer p,Runnable back){
        viewers.get(p).orders=true;
        var u=slip(p,"У Фомы",Bag.of(p));
        u.text(17,54,164,"До смены · "+Shops.time(),GREEN);
        u.wrap(17,67,164,3,"Общий запас. Первым оплатил — первым забрал. Переезд товар не пополняет.");
        u.text(17,103,164,"Торг · "+Bargain.left(p,actor.shift())+" из "+Bargain.PATIENCE,RUST);
        u.wrap(17,116,164,4,"Торгуемся за всё сразу. Слишком дерзко — минус две попытки. Скидка не даёт бронь.");
        u.text(17,160,164,"Личный заказ",GREEN);
        u.wrap(17,173,164,3,"Со следующей смены на любой стоянке. До выдачи аванс можно вернуть целиком.");
        if(StockNotes.any(true)){
            u.primary(13,211,62,20,"Назад",back);
            u.button(78,211,102,20,"Нет в продаже",()->StockNotes.open(p,true,()->terms(p,back)));
        }else u.primary(13,211,167,20,"Назад",back);
        u.hint("Смена идёт в активной игре.");
        u.show(p);
    }

    private static String label(Goods goods,int lots){
        int count=goods.amount()*lots;
        return count==1?goods.name():count+" × "+goods.name();
    }
    private static String category(Offer o){
        if(o.swap())return "Обмен";
        if(o.demand())return "Фома ищет";
        return switch(o.group()){
            case "pool/STOCK/road"->"В дорогу";
            case "pool/STOCK/rounds"->"Патроны";
            case "pool/STOCK/rare"->"Редкий привоз";
            case "pool/STOCK/glove"->"Из бардачка";
            default->"Груз";
        };
    }
    private List<Offer> visible(ServerPlayer p){
        return Shops.offers(actor).stream().filter(o->OfferRules.visible(p,o)).toList();
    }
    void list(ServerPlayer p,String note,boolean error){
        var visit=viewers.get(p);
        if(visit==null)return;
        var rows=visible(p);
        Offer next=visit.selection;
        if(next==null||!rows.contains(next))next=rows.stream().filter(o->left(o)>0).findFirst().orElse(rows.isEmpty()?null:rows.getFirst());
        if(next==null){orders(p,note,error);return;}
        int lots=Math.max(1,Bargain.quotedLots(p,actor.shift(),next,left(next)));
        manifest(p,next,lots,note,error);
    }
    private void detail(ServerPlayer p,Offer o,int lots,String error){
        manifest(p,o,lots,error,!error.isEmpty());
    }
    private void manifest(ServerPlayer p,Offer o,int lots,String note,boolean error){
        var visit=viewers.get(p);
        if(visit==null)return;
        if(!actor.available(p)){Page.close(p);return;}
        var rows=visible(p);
        if(!rows.contains(o)){
            visit.selection=null;list(p,"Предложение изменилось. Ничего не списано.",true);return;
        }
        long shift=actor.shift();
        int remaining=left(o);
        if(lots<1||remaining>0&&lots>remaining){detail(p,o,1,shortfall(remaining));return;}
        visit.selection=o;visit.lots=lots;visit.orders=false;
        var ticket=Consignments.ticket(p,shift);
        var bag=Bag.of(p);
        int owned=bag.count(o.goods().sample()),need=o.goods().amount()*lots;
        int base=OfferRules.total(p,o,lots);
        var reply=Bargain.quote(Ledger.data(),p,shift,o,lots);
        // Both outcomes bind checkout to the quoted price. The form distinguishes the original bid.
        boolean hasQuote=reply!=null&&reply.price()>0, gone=remaining==0;
        boolean counter=hasQuote&&"bid_counter".equals(reply.event());
        int total=hasQuote?reply.price():base, attempts=Bargain.left(p,shift);
        boolean enough=o.sell()?bag.balance()>=total:owned>=need;
        String blocked=!gone&&enough?Shops.exchange(Bag.of(p),o,lots,total):null;
        Page u=page(p,"Багажник",bag);u.skin("tailgate");
        int offset=rows.indexOf(o)/7*7;
        var places=rack();
        var field=u.form();
        field.addProperty("offer",o.id());field.addProperty("lots",lots);
        field.addProperty("next",Shops.time());
        field.addProperty("stock",remaining);field.addProperty("capacity",o.limit());
        field.addProperty("item",laidOut(o).id());
        field.addProperty("name",label(laidOut(o),lots));
        field.addProperty("category",category(o));
        field.addProperty("detail",o.line());
        field.addProperty("balance",bag.balance());
        field.addProperty("pocket",bag.loose());
        field.addProperty("owned",owned);
        field.addProperty("wanted",need);
        field.addProperty("cost",total);
        field.addProperty("bidLeft",attempts);
        field.addProperty("was",hasQuote?base:o.price()*lots);
        field.addProperty("kind",o.sell()?"stock":o.swap()?"swap":"order");
        field.addProperty("asks",o.swap()?label(o.goods(),lots):"");
        field.addProperty("askedItem",o.swap()?o.goods().id():"");
        field.addProperty("agreed",hasQuote&&!counter);
        field.addProperty("counterBid",counter?reply.bid():0);
        field.addProperty("ready",ticket!=null&&ticket.ready(shift));
        field.addProperty("personal",ticket!=null);
        field.addProperty("reservable",o.advance()>0&&ticket==null);
        field.addProperty("complete",!error&&note.startsWith("Готово"));
        field.addProperty("error",error);
        field.addProperty("note",note);
        field.addProperty("answer",reply==null?"":reply.text());
        field.addProperty("empty",rows.stream().noneMatch(r->left(r)>0));
        for(int i=offset;i<Math.min(offset+7,rows.size());i++){
            var option=rows.get(i);int count=left(option);
            int quoted=Bargain.quotedLots(p,shift,option,count),amount=Math.max(1,quoted);
            String tip=category(option)+" · "+label(laidOut(option),amount)+"\n"+
                (option.swap()?"Отдать · "+label(option.goods(),amount):
                    (option.sell()?"Цена ":"Заработок ")+OfferRules.agreed(p,option,shift,amount)+
                    " мон."+(quoted>1?" за "+quoted+" п.":""))+
                "\n"+(count==0?"Разобрали":count+" из "+option.limit()+" партий")+"\n"+option.line();
            u.leaf("sample","rack"+places.getOrDefault(option,-1),laidOut(option).id(),tip,option.equals(o)?1:0,count,
                ()->detail(p,option,amount,""));
        }
        String book=ticket==null?"Именной привоз":ticket.ready(shift)?"Забрать своё":"Мой заказ";
        Runnable orders=()->orders(p,"",false);
        u.leaf(ticket==null?"button":"primary","private",book,ticket==null?"Закажи личную партию к следующей смене.":
            "Отдельный груз · "+ticket.offer().goods().label(),0,0,orders);
        if(rows.size()>7){
            int index=offset+7<rows.size()?offset+7:0;
            u.leaf("button","more","Ещё","Другая часть груза",0,0,()->detail(p,rows.get(index),1,""));
        }
        u.leaf("button","terms",Shops.time(),"До смены. Общий запас, условия торга и заказа.",0,0,()->terms(p,()->list(p,"",false)));
        if(!gone){
            u.leaf("button","less","−","Убрать партию",0,0,!gone&&lots>1?()->detail(p,o,lots-1,""):null);
            u.leaf("button","plus","+","Ещё партия",0,0,lots<remaining?()->detail(p,o,lots+1,""):null);
            u.leaf("button","all","Все","Весь оставшийся запас",0,0,lots<remaining?()->detail(p,o,remaining,""):null);
        }
        boolean flexible=!o.swap()&&!gone&&!hasQuote&&attempts>0&&Bargain.margin(actor,p,o,remaining,lots)>0;
        if(flexible){
            u.input(0,0,48,16,"bid","","Сумма",7);
            u.leaf("button","ask","Предложить","Своя цена за всю покупку. Монеты останутся у тебя.",0,0,()->{
                visit.attempted=true;
                String problem=Bargain.ask(actor,p,shift,o,lots,u.value("bid").strip());
                detail(p,o,lots,problem==null?"":problem);
            });
        }
        String source=o.sell()?Shops.debit(bag,total):"";
        String info=gone?"Разобрали":!enough?"Не хватает "+(o.sell()?(total-bag.balance())+" мон.":
            (need-owned)+" шт. для сдачи"):blocked!=null?(blocked.equals(Shops.FULL)?"Освободи ячейку":blocked):"";
        field.addProperty("warning",info);
        field.addProperty("source",source);
        String action=o.sell()?"Купить":o.swap()?"Обменять":"Сдать";
        // A sold-out lot can preview an alternative, never accept a deposit.
        if(gone){
            Offer other=null;
            for(int i=1;i<rows.size();i++){
                var test=rows.get((rows.indexOf(o)+i)%rows.size());
                if(left(test)>0){other=test;break;}
            }
            var alternative=other;
            if(o.advance()>0&&ticket==null)u.leaf("primary","reserve","Заказать лично","Условия и срок привоза",0,0,()->invoice(p,o,null,false,"",false));
            else if(alternative!=null)u.leaf("button","reserve","Следующий товар",laidOut(alternative).label(),0,0,
                ()->detail(p,alternative,Math.max(1,Bargain.quotedLots(p,shift,alternative,left(alternative))),""));
            else u.leaf("button","reserve","Закрыть книжку","Аванс и личный заказ сохраняются.",0,0,()->Page.close(p));
        }else u.leaf("primary","checkout",action+(o.swap()?" · "+lots+" п.":" за "+total+" мон."),
            o.swap()?"Отдать "+label(o.goods(),lots):o.sell()?source:"Монеты в инвентарь",0,0,
            enough&&blocked==null?()->settle(p,o,shift,lots,total,source):null);
        u.hint(error?note:!note.isEmpty()?note:gone?"Запас общий. Пополнение через "+Shops.time()+".":
            hasQuote?"Цена только для тебя. До покупки товар остаётся на общей полке.":o.line());
        u.show(p);
    }

    private static String shortfall(int left){
        return left==0?GONE:"Осталось партий · "+left+". Выбери заново. Списаний нет.";
    }

    private void settle(ServerPlayer p,Offer o,long shift,int lots,int total,String source){
        var mine=viewers.get(p);
        if(mine==null)return;
        mine.attempted=true;
        String failure=Shops.trade(p,actor,o,shift,lots,total,source);
        if(failure!=null){if(Shops.FULL.equals(failure))actor.voice.full(actor,p);list(p,failure,true);return;}
        display();
        String sale=o.swap()?"swap":o.demand()?"order":o.group().equals("pool/STOCK/rare")&&total>=4?
            "valuable":left(o)==0?"last":"stock";
        if(o.sell()&&o.goods().id().equals("frostmarket:grand_box"))sale="parcel";
        actor.voice.sale(actor,p,sale,lots);
        if(o.swap())Page.stamp(p);
        String receipt=o.sell()?"−"+total+" мон. · +"+(o.goods().amount()*lots)+" шт.":
            o.swap()?"Обмен · +"+(o.receive().amount()*lots)+" шт.":"+"+total+" мон.";
        list(p,"Готово  ·  "+receipt,false);
        for(var other:List.copyOf(viewers.keySet())){
            if(other==p)continue;
            if(!actor.available(other)){Page.close(other);continue;}
            var visit=viewers.get(other);
            if(visit.orders)continue;
            if(o.equals(visit.selection) && left(o)<visit.lots){
                visit.attempted=true;
                list(other,shortfall(left(o)),true);
            }else if(visit.selection==null)list(other,"",false);
            else detail(other,visit.selection,visit.lots,"");
        }
    }

    private void orders(ServerPlayer p,String note,boolean error){
        Visit visit=viewers.get(p);
        if(visit==null)return;
        long shift=actor.shift();
        Ticket ticket=Consignments.ticket(p,shift);
        visit.orders=true;
        if(ticket!=null){invoice(p,ticket.offer(),ticket,false,note,error);return;}
        List<Offer> rows=Shops.catalog.reservations(shift).stream().filter(o->OfferRules.visible(p,o)).toList();
        if(visit.ordersOffset>=rows.size())visit.ordersOffset=0;
        if(rows.size()==1){invoice(p,rows.getFirst(),null,false,note,error);return;}
        Page u=slip(p,"Привоз",Bag.of(p));
        tabs(u,p,null,false);
        if(rows.isEmpty())u.wrap(17,76,162,5,"Пока везти нечего. Новый список будет в следующую смену.");
        int end=Math.min(rows.size(),visit.ordersOffset+5);
        for(int i=visit.ordersOffset;i<end;i++){
            Offer o=rows.get(i);
            int y=53+26*(i-visit.ordersOffset);
            int price=Consignments.price(p,o);
            u.icon(16,y+4,o.goods().id(),o.goods().label()+"\n"+o.line());
            u.text(36,y+3,141,o.goods().amount()+" × "+o.goods().name(),INK);
            u.text(36,y+14,95,"Аванс "+o.advance()+" + ещё "+(price-o.advance()),RUST);
            u.primary(132,y+11,47,13,"Всего "+price,o.goods().label()+"\n"+o.line(),()->invoice(p,o,null,false,"",false));
        }
        if(!note.isEmpty())u.text(15,191,165,note,error?RED:GREEN);
        else if(rows.size()>5){
            u.text(17,191,82,(visit.ordersOffset/5+1)+" / "+((rows.size()+4)/5),GREEN);
            u.button(101,185,77,18,end==rows.size()?"В начало":"Дальше",()->{
                visit.ordersOffset=end==rows.size()?0:end;
                orders(p,"",false);
            });
        }else u.text(17,191,164,"Отдельно от общего груза",GREEN);
        u.hint("Личный привоз.");
        u.show(p);
    }

    private void invoice(ServerPlayer p,Offer o,Ticket ticket,boolean cancel,String note,boolean error){
        var visit=viewers.get(p);
        long shift=actor.shift();
        boolean booked=ticket!=null, ready=booked&&ticket.ready(shift);
        visit.orders=true;
        int total=booked?ticket.total():Consignments.price(p,o);
        int paid=booked?ticket.paid():o.advance(),due=booked?ticket.balance():paid;
        Bag bag=Bag.of(p);
        String source=Shops.debit(bag,due);
        String blocked=booked&&ticket.missing()?"Вариант недоступен. Право сохранено.":ready&&!cancel&&bag.balance()>=due?Shops.exchange(Bag.of(p),o,1,due):null;
        Page u=slip(p,cancel?"Возврат":booked?"Мой заказ":"Привоз",bag);
        tabs(u,p,ticket,cancel||!booked&&Shops.catalog.reservations(shift).stream().filter(k->OfferRules.visible(p,k)).limit(2).count()>1);
        u.bigIcon(17,56,24,o.goods().id(),o.goods().label()+"\n"+o.line());
        u.wrap(46,55,132,3,label(o.goods(),1));
        u.text(17,86,163,"Всего "+total+"  ·  "+(booked?"Внесено ":"Аванс ")+paid+" мон.",INK);
        u.text(17,99,163,"При выдаче "+(total-paid)+" мон.",GREEN);
        String status=cancel?"Вернуть аванс?":ready?"Можно забирать":booked?
            "В пути · ещё "+ticket.eta():"Через "+Shops.time()+" активной игры";
        u.text(17,117,163,status,cancel?RED:GREEN);
        String rules=cancel?"Фома освободит место. Весь аванс вернётся в кошелёк или инвентарь.":
            "Ждёт на любой стоянке. До выдачи аванс можно вернуть.";
        u.wrap(17,130,162,3,rules);
        if(!note.isEmpty())u.text(17,163,162,note,error?RED:GREEN);
        else if(!cancel && (!booked || ready))
            u.text(17,163,162,blocked!=null?blocked:bag.balance()<due?"Не хватает "+(due-bag.balance())+" мон.":
                "Останется "+(bag.balance()-due)+" мон.",blocked!=null||bag.balance()<due?RED:GREEN);
        if(!booked){
            u.primary(15,181,164,19,"Внести аванс · "+paid+" мон.",source,bag.balance()>=due?()->{
                visit.attempted=true;
                String fault=Consignments.deposit(p,actor,o,shift,source,total);
                if(fault==null)actor.voice.react(actor,p,"deposit");
                orders(p,fault==null?"Аванс принят · "+paid+" мон.":fault,fault!=null);
            }:null);
        }else if(cancel){
            u.primary(15,181,164,19,"Отменить и вернуть "+paid+" мон.",()->finish(p,ticket,shift,true,""));
        }else{
            u.button(15,181,72,19,"Отменить",()->invoice(p,o,ticket,true,"",false));
            u.primary(90,181,89,19,ready?"Забрать за "+due+" мон.":"В пути",ready?source:status,
                ready&&bag.balance()>=due&&blocked==null?()->finish(p,ticket,shift,false,source):null);
        }
        u.hint(booked?"Заказ и цена сохраняются между стоянками.":"Аванс входит в сумму.");
        u.show(p);
    }

    private void finish(ServerPlayer p,Ticket ticket,long shift,boolean cancel,String source){
        viewers.get(p).attempted=true;
        String fault=Consignments.finish(p,actor,ticket,shift,cancel,source);
        if(fault!=null){if(Shops.FULL.equals(fault))actor.voice.full(actor,p);orders(p,fault,true);return;}
        if(!cancel)actor.voice.react(actor,p,"collect");
        list(p,cancel?"Аванс возвращён · +"+ticket.paid()+" мон.":
            "Забрано · −"+ticket.balance()+" мон.",false);
    }
}
