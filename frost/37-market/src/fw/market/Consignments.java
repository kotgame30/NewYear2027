package fw.market;

import fw.market.ShopCatalog.Offer;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Separate reserve per buyer. Both delivery and refund consume the very same journal entry. */
final class Consignments {
    private Consignments() {}
    private static final String KEY="fomaOrders";
    private static final String STALE="Заказ изменился. Проверь квитанцию.";

    record Ticket(UUID number,Offer offer,long due,int total,int paid,long arrival) {
        int balance(){return total-paid;}
        boolean ready(long shift){return arrival>0?Ledger.now()>=arrival:shift>=due;}
        boolean missing(){return offer.goods().item()==null;}
        String eta(){
            long at=arrival>0?arrival:due*Shops.catalog.shiftTicks();
            return Math.max(0,(at-Ledger.now()+1199)/1200)+" мин";
        }
    }

    private static Ticket resolve(CompoundTag row,ServerPlayer p){
        if(!row.hasUUID("ticket"))return null;
        int paid=row.getInt("paid"),total=row.getInt("total"),amount=row.getInt("amount");
        String goods=row.getString("goods");
        if(paid<1||paid>=total||total>4096||amount<1||amount>4096||goods.isBlank())return null;
        var sample=StockNotes.knownVariant(goods)?CatalogIcon.stack(goods):net.minecraft.world.item.ItemStack.EMPTY;
        if(!sample.isEmpty()&&row.contains("sample")&&!sample.save(p.registryAccess()).equals(row.get("sample")))
            sample=net.minecraft.world.item.ItemStack.EMPTY;
        String name=row.getString("label");
        if(name.isBlank()){
            for(var group:Shops.catalog.lists().values())for(var offer:group)
                if(offer.id().equals(row.getString("offer"))&&offer.goods().id().equals(goods)){
                    name=offer.goods().name();break;
                }
            if(name.isBlank())name=goods;
        }
        // A missing stack is never a reward. The key, count and payment remain recoverable.
        var product=new ShopCatalog.Goods(sample.isEmpty()?null:sample.getItem(),amount,name,goods);
        var order=new Offer(row.getString("offer"),ShopCatalog.Kind.STOCK,product,total,null,1,0,
            "consigned","Личная партия",paid,null);
        return new Ticket(row.getUUID("ticket"),order,row.getLong("due"),total,paid,row.getLong("arrive"));
    }

    static Ticket ticket(ServerPlayer p,long shift){
        return resolve(Ledger.data().getCompound(KEY).getCompound(p.getStringUUID()),p);
    }
    static int held(UUID actor){
        return Ledger.data()==null?0:Ledger.data().getCompound(KEY).getCompound(actor.toString()).getInt("paid");
    }
    static int price(ServerPlayer p,Offer o){
        return OfferRules.pricing(p,o,1,o.advance()+1).charged();
    }

    static String deposit(ServerPlayer p,Foma f,Offer o,long shift,String source,int total){
        return Ledger.commit(p,(root,bag)->{
            if(!f.available(p) || Shops.active()!=shift || !Shops.catalog.reservations(shift).contains(o)
                ||!OfferRules.visible(p,o))return STALE;
            var quote=OfferRules.pricing(p,o,1,o.advance()+1);
            if(quote.charged()!=total)return STALE;
            var orders=root.getCompound(KEY);
            if(orders.contains(p.getStringUUID()))return "Сначала забери прежний заказ.";
            if(!source.equals(Shops.debit(bag,o.advance())) || !bag.pay(o.advance()))
                return "Проверь монеты для аванса.";
            var row=new CompoundTag();
            row.putUUID("ticket",UUID.randomUUID());
            row.putString("offer",o.id());
            row.putString("goods",o.goods().id());
            row.putInt("amount",o.goods().amount());
            row.putLong("due",shift+1);
            row.putInt("paid",o.advance());
            row.putInt("total",total);
            quote.store(row);
            row.putString("label",o.goods().name());
            row.putLong("arrive",Math.multiplyExact(shift+1,Shops.catalog.shiftTicks()));
            var sample=o.goods().sample();
            if(sample.isEmpty())return STALE;
            row.put("sample",sample.save(p.registryAccess()));
            MarketEvents.record(root,row.getUUID("ticket"),p.getUUID(),"preorder","foma",
                o.goods().id().replace('#','@'),o.goods().amount(),"hold",o.advance(),0);
            orders.put(p.getStringUUID(),row);
            root.put(KEY,orders);
            return null;
        });
    }

    static String finish(ServerPlayer p,Foma f,Ticket expected,long shift,boolean cancel,String source){
        return Ledger.commit(p,(root,bag)->{
            if(!f.available(p) || Shops.active()!=shift)return STALE;
            var orders=root.getCompound(KEY);
            Ticket order=resolve(orders.getCompound(p.getStringUUID()),p);
            if(order==null||!order.equals(expected))return STALE;
            if(cancel){
                if(!bag.credit(order.paid()))return "Освободи место для возврата аванса.";
            }else{
                if(order.missing())return "Вариант временно недоступен. Заказ и аванс сохранены.";
                if(!order.ready(shift))return "Посылка приедет в следующую смену.";
                if(!source.equals(Shops.debit(bag,order.balance())))return "Средства изменились. Проверь оплату.";
                String problem=Shops.exchange(bag,order.offer(),1,order.balance());
                if(problem!=null)return problem;
                var shops=root.getCompound("shops");
                shops.putLong("spent",shops.getLong("spent")+order.total());
                root.put("shops",shops);
                Bargain.sale(root,p,shift,null);
            }
            var price=cancel?null:MarketEvents.Pricing.read(orders.getCompound(p.getStringUUID()),order.total());
            MarketEvents.record(root,order.number(),p.getUUID(),cancel?"preorder_return":"delivered","foma",
                order.offer().goods().id().replace('#','@'),order.offer().goods().amount(),
                cancel?"return":"sink",cancel?order.paid():order.total(),price==null?0:price.listed()-order.total(),price);
            orders.remove(p.getStringUUID());
            return null;
        });
    }
}
