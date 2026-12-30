package fw.market;

import fw.market.ShopCatalog.Offer;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;

/** A read-only view over the same active offers, limits and carried stacks as the counter. */
final class Demand {
    private Demand() {}
    private static final int ALL=0, READY=1, PARTIAL=2, BUY=3;
    private static final String[] TABS={"Все","Могу сдать","Почти готово","На что хватит"};
    private static final int GREEN=Board.GREEN, RED=Board.RED, INK=0x422f23, AMBER=0x733514;
    private record Row(ShopRole role,Offer offer,int left,int have,boolean room,int total) {
        int need(){return offer.goods().amount();}
        int missing(){return Math.max(0,need()-have);}
        boolean ready(){return missing()==0&&room;}
        boolean partial(){return have>0&&missing()>0;}
        double completion(){return (double)Math.min(have,need())/need();}
        String seller(){return role.name+" · "+role.place;}
        String status(){return offer.personal()?"Личный · 1":"Общий · ещё "+left;}
        String count(){return have+"/"+need();}
        String icon(){return offer.goods().id();}
        String payout(){return (offer.sell()?"−":"+")+total+" мон.";}
    }
    private static Row row(ServerPlayer p,Bag bag,ShopRole role,Offer offer,long shift){
        if(!OfferRules.visible(p,offer))return null;
        int left=Shops.remaining(Ledger.data().getCompound("shops"),p.getStringUUID(),shift,offer);
        if(left<=0)return null;
        int price=OfferRules.total(p,offer,1);
        int have=bag.count(offer.goods().sample());
        // A full bag can still work when handing in a stack frees the slot for the payout.
        boolean room=(!offer.sell()&&have<offer.goods().amount()) || Shops.exchange(Bag.of(p),offer,1,price)==null;
        return new Row(role,offer,left,have,room,price);
    }
    private static Row current(ServerPlayer p,long shift,String id){
        if(Shops.active()!=shift)return null;
        for(var e:Shops.settlement().entrySet())for(var offer:e.getValue()){
            if(!offer.id().equals(id)||offer.swap())continue;
            return row(p,Bag.of(p),e.getKey(),offer,shift);
        }
        return null;
    }
    static void open(ServerPlayer p){list(p,ALL,0,"");}

    private static void list(ServerPlayer p,int mode,int requested,String message){
        if(!Page.atBoard(p))return;
        long shift=Shops.active();
        var rows=new ArrayList<Row>();
        var bag=Bag.of(p);
        int ready=0,partial=0;
        int balance=mode==BUY?bag.balance():0;
        for(var e:Shops.settlement().entrySet())for(var o:e.getValue()){
            if(o.swap() || o.sell()!=(mode==BUY))continue;
            var r=row(p,bag,e.getKey(),o,shift);
            if(r==null||o.sell()&&r.total>balance)continue;
            if(r.ready())ready++;
            if(r.partial())partial++;
            if(mode==READY&&!r.ready()||mode==PARTIAL&&!r.partial())continue;
            rows.add(r);
        }
        if(mode==BUY)rows.sort(Comparator.comparingInt(Row::total));
        else rows.sort(Comparator.comparing(Row::ready).reversed()
            .thenComparing(Comparator.comparingDouble(Row::completion).reversed())
            .thenComparing(r->r.role.name));
        int last=Math.max(0,(rows.size()-1)/4),page=Math.clamp(requested,0,last);
        String subtitle=mode==BUY?"По карману · "+rows.size():"Готово "+ready+" · Частично "+partial;
        var u=new Page("board","Спрос поселения",subtitle+" · Смена через "+Shops.time());
        u.skin("demand");
        int[] x={16,75,171,275,388};
        for(int i=0;i<TABS.length;i++){
            int t=i, width=x[i+1]-x[i]-4;
            Runnable select=()->list(p,t,0,"");
            if(mode==i)u.primary(x[i],43,width,19,TABS[i],select);
            else u.button(x[i],43,width,19,TABS[i],select);
        }
        if(rows.isEmpty()){
            u.panel(16,67,368,113);
            u.icon(30,83,"minecraft:paper","Заказы меняются со сменой");
            u.text(55,87,315,switch(mode){
                case READY->"Нет готовых партий";
                case PARTIAL->"Неполных партий нет";
                case BUY->"Пока не хватает монет на покупки";
                default->"Сегодня всё разобрали";
            },GREEN);
            u.wrap(31,108,334,5,switch(mode){
                case READY,PARTIAL->"Загляни во «Все». Считаем обычные вещи в карманах и второй руке. Из рюкзака сначала переложи их в инвентарь.";
                case BUY->"Можно сдать партию жителю или попросить обмен у друзей. Для обычной записки монеты не нужны.";
                default->"Предложи вещи друзьям или загляни в новую смену.";
            });
        }
        for(int i=0;i<4&&page*4+i<rows.size();i++){
            Row r=rows.get(page*4+i);
            var o=r.offer;
            int y=66+i*29;
            u.button(16,y,368,27,"",()->details(p,mode,page,shift,o.id()));
            u.icon(22,y+5,r.icon(),o.goods().label());
            u.text(44,y+4,176,o.sell()?o.goods().label():o.goods().name()+"  "+r.count(),INK);
            u.text(44,y+15,182,r.seller(),INK);
            String state=o.sell()?(r.room?"Можно купить":"Нет места"):
                r.ready()?"Могу сдать":r.missing()>0?"Не хватает "+r.missing():"Нет места";
            u.text(228,y+4,91,state,r.room?(o.sell()||r.ready()?GREEN:AMBER):RED);
            u.text(228,y+15,121,o.sell()?"Партий "+r.left:r.status(),INK);
            u.text(319,y+4,55,r.payout(),o.sell()?AMBER:GREEN);
            u.text(368,y+14,11,"›",INK);
        }
        if(StockNotes.any(false)){
            u.button(16,190,63,23,"К доске",()->Board.open(p));
            u.button(82,190,70,23,"Обновить",()->list(p,mode,page,""));
            u.button(155,190,86,23,"Нет в продаже","Технические ограничения",
                ()->StockNotes.open(p,false,()->list(p,mode,page,"")));
        }else{
            u.button(16,190,124,23,"К объявлениям",()->Board.open(p));
            u.button(144,190,88,23,"Обновить",()->list(p,mode,page,""));
        }
        u.button(245,190,41,23,"‹",page>0?()->list(p,mode,page-1,""):null);
        u.text(298,197,44,(page+1)+" / "+(last+1));
        u.button(343,190,41,23,"›",page<last?()->list(p,mode,page+1,""):null);
        Board.hint(u,message,mode==BUY?"Цена за партию · ПКМ по продавцу пустой рукой.":
            "Выбери строку. Сдача у жителя · ПКМ пустой рукой.");
        u.show(p);
    }

    private static void details(ServerPlayer p,int mode,int page,long shift,String id){
        if(!Page.atBoard(p))return;
        var r=current(p,shift,id);
        if(r==null){
            list(p,mode,page,Shops.active()!=shift?"Смена закончилась. Показываем новый список.":
                "Партию уже разобрали. Твои вещи на месте.");
            return;
        }
        var o=r.offer;
        var g=o.goods();
        if(o.sell()&&Bag.of(p).balance()<r.total){
            list(p,mode,page,"При себе уже меньше монет. Список обновлён.");
            return;
        }
        Runnable back=()->list(p,mode,page,"");
        var u=new Page("board",o.sell()?"Покупка у жителя":"Заказ поселения",r.seller()+" · Смена через "+Shops.time());
        u.panel(16,44,368,39);
        u.icon(24,55,r.icon(),g.label());
        u.text(47,51,239,g.label(),INK);
        u.text(47,65,240,o.sell()?"Осталось партий "+r.left:
            "При себе "+r.count()+(r.missing()>0?" · не хватает "+r.missing():" · партия собрана"),GREEN);
        u.text(296,51,80,r.payout(),o.sell()?AMBER:GREEN);
        if(!o.sell())u.text(296,65,80,o.personal()?"Личный":"Общий · "+r.left,INK);
        u.wrap(20,89,360,2,o.line());
        u.wrap(20,114,360,2,Shops.conditions(o,r.left));
        boolean plain=!g.id().contains("#")&&Cash.blocked(g.sample())==null;
        boolean ask=!o.sell()&&r.missing()>0&&plain;
        String note=o.sell()?(r.room?"Покупка у прилавка. Деньги останутся у тебя до подтверждения.":
            "Монет достаточно, но покупка не помещается. Освободи место в инвентаре перед оплатой."):
            !r.room?"Освободи место в инвентаре для оплаты заказа.":
            o.personal()?"Личная поставка одна на всё поселение.":
            "Другой игрок может сдать раньше. В новой смене спрос меняется.";
        u.wrap(20,138,360,2,note);
        u.text(20,165,361,ask?"Записка без залога. Партию у жителя она не закрепляет.":
            o.sell()?"Предложение не забронировано.":example(p,shift,r),AMBER);
        u.button(16,190,72,23,"Назад",back);
        if(ask){
            String existing=Board.existingRequest(p,g.id());
            if(existing!=null){
                u.primary(94,190,290,23,"Открыть мою записку",()->Board.view(p,existing,null));
            }else{
                boolean secure=BoardOrders.canRequest(g,r.missing());
                u.primary(94,190,secure?157:290,23,"Попросить у игроков",
                    ()->request(p,r,mode,page,shift,false));
                if(secure)u.button(256,190,128,23,"Заказ с оплатой",
                    ()->request(p,r,mode,page,shift,true));
            }
        }else if(Wayfinder.available()&&SiteBook.visible(r.role.face)){
            u.primary(94,190,290,23,"Куда идти · "+r.seller(),"Направление от площади",
                ()->Wayfinder.show(p,r.role.face,()->details(p,mode,page,shift,id)));
        }else u.text(104,197,278,!r.room?"Нет места · проверь инвентарь":r.seller()+" · ПКМ",r.room?GREEN:RED);
        u.hint("К прилавку · ПКМ пустой рукой или Shift + ПКМ с вещью.");
        u.show(p);
    }

    /** One example purchasable with this payout alone, preferring the same counter. */
    private static String example(ServerPlayer p,long shift,Row r){
        var offers=Shops.settlement();
        var shops=Ledger.data().getCompound("shops");
        ShopRole seller=null;
        Offer best=null;int bestPrice=0;
        for(var e:offers.entrySet())for(var o:e.getValue()){
            if(!o.sell()||!OfferRules.visible(p,o)||Shops.remaining(shops,p.getStringUUID(),shift,o)<=0)continue;
            int price=OfferRules.total(p,o,1);
            if(price>r.total)continue;
            boolean local=e.getKey()==r.role;
            if(best==null||local&&seller!=r.role||local==(seller==r.role)&&price>bestPrice){
                best=o;bestPrice=price;
                seller=e.getKey();
            }
        }
        return best==null?"Нужны обычные вещи. Рюкзак не учитывается.":
            "На выручку · "+best.goods().label()+" · "+seller.name+" · "+bestPrice+" мон.";
    }

    private static void request(ServerPlayer p,Row before,int mode,int page,long shift,boolean secured){
        if(!Page.atBoard(p))return;
        var r=current(p,shift,before.offer.id());
        if(!before.equals(r)){details(p,mode,page,shift,before.offer.id());return;}
        Board.request(p,r.offer,r.missing(),shift,secured);
    }

    static boolean changed(ServerPlayer p,long shift,String id,int missing){
        Row r=current(p,shift,id);
        return r==null||r.missing()!=missing;
    }
}
