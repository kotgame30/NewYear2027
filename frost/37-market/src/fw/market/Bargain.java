package fw.market;

import fw.market.ShopCatalog.Offer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Per-player, per-shift bargaining. A reply is a signed-off price for one exact lot, never a transfer. */
final class Bargain {
    private Bargain() {}
    static final int PATIENCE=3;
    private static final String CLIENTS="fomaClients";
    record Reply(int bid,int price,String event) {
        String text(){
            return switch(event){
                case "bid_accept" -> "Фома принял твою цену · "+price+" мон.";
                case "bid_counter" -> "Встречная цена · "+price+" мон.   (ты предложил "+bid+")";
                case "bid_rude" -> "Слишком большая разница · до двух попыток потрачено";
                default -> "Фома отклонил "+bid+" мон. Можно по бирке.";
            };
        }
    }

    private static CompoundTag client(CompoundTag root,ServerPlayer p){
        return root.getCompound(CLIENTS).getCompound(p.getStringUUID());
    }
    private static CompoundTag book(CompoundTag root,ServerPlayer p,long shift){
        var clients=root.getCompound(CLIENTS);
        var row=clients.getCompound(p.getStringUUID());
        if(!row.contains("shift")||row.getLong("shift")!=shift){
            row.putLong("shift",shift);
            row.putInt("used",0);
            row.put("quotes",new CompoundTag());
        }
        clients.put(p.getStringUUID(),row);
        root.put(CLIENTS,clients);
        return row;
    }
    private static int patience(CompoundTag row,long shift){
        return row.getLong("shift")==shift?Math.max(0,PATIENCE-row.getInt("used")):PATIENCE;
    }
    static int left(ServerPlayer p,long shift){return patience(client(Ledger.data(),p),shift);}
    private static String key(Offer o,int lots){return o.id()+"/"+lots;}
    static Reply quote(CompoundTag root,ServerPlayer p,long shift,Offer o,int lots){
        return quote(root,p,shift,o,lots,OfferRules.total(p,o,lots));
    }
    static Reply quote(CompoundTag root,ServerPlayer p,long shift,Offer o,int lots,int asking){
        var row=client(root,p);
        if(row.getLong("shift")!=shift)return null;
        var tag=row.getCompound("quotes").getCompound(key(o,lots));
        if((tag.contains("asking")?tag.getInt("asking"):o.price()*lots)!=asking
            || tag.getInt("price")!=o.price() || tag.getInt("amount")!=o.goods().amount()
            || !o.goods().id().equals(tag.getString("goods")) || !o.kind().name().equals(tag.getString("kind")))return null;
        return new Reply(tag.getInt("bid"),tag.getInt("final"),tag.getString("event"));
    }
    static boolean promised(CompoundTag root,ServerPlayer p,long shift,Offer o,int lots,int price){
        Reply r=quote(root,p,shift,o,lots);
        return r!=null && price>0 && price==r.price();
    }

    // At most PATIENCE keys. Restore the buyer's own negotiated quantity after Esc or a new encounter.
    static int quotedLots(ServerPlayer p,long shift,Offer o,int stock){
        if(o.swap()||stock<1)return 0;
        var root=Ledger.data();
        int best=0;
        String prefix=o.id()+"/";
        for(String k:client(root,p).getCompound("quotes").getAllKeys()){
            if(!k.startsWith(prefix))continue;
            int lots;
            try{lots=Integer.parseInt(k.substring(prefix.length()));}
            catch(NumberFormatException ignored){continue;}
            if(lots<=best||lots>stock)continue;
            Reply reply=quote(root,p,shift,o,lots);
            if(reply!=null&&reply.price()>0)best=lots;
        }
        return best;
    }

    static int margin(Foma f,ServerPlayer p,Offer o,int stock,int lots){
        int trust=Math.min(3,client(Ledger.data(),p).getInt("visits"));
        int scarcity=o.limit()==1?11:stock*2<=o.limit()?7:0;
        int room=26+2*trust+3*f.attitude(p)+3*Math.min(3,lots-1)-scarcity-Math.min(8,o.price()/5*3);
        int base=OfferRules.total(p,o,lots);
        int whole=base*Math.clamp(room,0,34)/100;
        // A 12% concession on a scarce five-coin item rounded down to zero forever.
        // Permit one whole coin for a neutral buyer, without inflating the settlement's orders.
        if(whole==0&&o.sell()&&base>=5&&room>=12)whole=1;
        return o.sell()?Math.max(0,Math.min(whole,base-OfferRules.floor(o.price()*lots))):whole;
    }

    static String ask(Foma f,ServerPlayer p,long shift,Offer o,int lots,String input){
        if(lots<1||lots>o.limit())return Trunk.GONE;
        int base=OfferRules.total(p,o,lots);
        if(o.swap() || !input.matches("[1-9][0-9]{0,6}"))return "Введи целую сумму в монетах за все партии.";
        int bid=Integer.parseInt(input);
        int gap=o.sell()?base-bid:bid-base;
        if(gap<=0)return o.sell()?"Предложи меньше "+base+" мон.":"Запроси больше "+base+" мон.";
        String failure=Ledger.update(root->{
            if(!f.available(p) || Shops.active()!=shift || !Shops.offers(f).contains(o)||!OfferRules.visible(p,o))return "Смена закончилась.";
            int stock=Shops.remaining(root.getCompound("shops"),p.getStringUUID(),shift,o);
            if(lots<1 || lots>stock)return Trunk.GONE;
            var client=book(root,p,shift);
            Reply old=quote(root,p,shift,o,lots);
            if(old!=null && old.price()>0)return "Фома уже назвал последнюю цену.";
            if(old!=null && old.bid()==bid)return "Фома на это уже ответил.";
            if(patience(client,shift)<=0)return "Торг закончился до следующей смены.";

            // Same goods, stock and relationship always produce the same reply. No reconnect lottery.
            int margin=margin(f,p,o,stock,lots);
            if(margin==0)return "Фома торгует этой партией только по бирке.";
            int price=0;
            String event;
            if(gap*100L>base*60L)event="bid_rude";
            else if(gap<=margin){price=bid;event="bid_accept";}
            else if(margin>0 && gap*100L<=base*52L){
                price=o.sell()?base-margin:base+margin;
                event="bid_counter";
            }else event="bid_refuse";

            var tag=new CompoundTag();
            tag.putString("event",event);
            tag.putString("goods",o.goods().id());
            tag.putString("kind",o.kind().name());
            tag.putInt("price",o.price());tag.putInt("asking",base);
            tag.putInt("amount",o.goods().amount());
            tag.putInt("bid",bid);
            tag.putInt("final",price);
            client.getCompound("quotes").put(key(o,lots),tag);
            client.putInt("used",Math.min(PATIENCE,client.getInt("used")+(event.equals("bid_rude")?2:1)));
            return null;
        });
        if(failure==null)f.voice.bargain(f,p,key(o,lots),gap,base,quote(Ledger.data(),p,shift,o,lots).event(),left(p,shift));
        return failure;
    }

    static void sale(CompoundTag root,ServerPlayer p,long shift,Offer o){
        var client=book(root,p,shift);
        // Splitting one purchase into tiny individual payments cannot farm loyalty.
        if(!client.contains("last") || client.getLong("last")!=shift){
            client.putLong("last",shift);
            client.putInt("visits",Math.min(3,client.getInt("visits")+1));
        }
        if(o!=null){
            var quotes=client.getCompound("quotes");
            quotes.getAllKeys().removeIf(k->k.startsWith(o.id()+"/"));
        }
    }
}
