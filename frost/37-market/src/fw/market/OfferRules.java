package fw.market;

import com.google.gson.JsonObject;
import fw.market.ShopCatalog.Offer;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** Optional pre-purchase conditions. A paid consignment never consults today's gate. */
record OfferRules(String phase,String flag,String access,String clock,long after,long before) {
    private static final Map<String,OfferRules> gates=new LinkedHashMap<>();
    static void reset(){gates.clear();}
    static void read(String id,JsonObject json){
        var gate=new OfferRules(key(json,"phase"),key(json,"flag"),key(json,"access"),key(json,"clock"),
            number(json,"after"),number(json,"before"));
        if(gate.before!=0&&gate.before<=gate.after)throw new IllegalArgumentException("Invalid window");
        if(!gate.empty())gates.put(id,gate);
    }
    private static String key(JsonObject json,String k){
        if(!json.has(k))return "";
        String value=json.get(k).getAsString();
        if(!value.matches("[a-z0-9._:/-]{1,80}"))throw new IllegalArgumentException("Invalid condition");
        return value;
    }
    private static long number(JsonObject json,String k){
        if(!json.has(k))return 0;
        long value=Long.parseLong(json.get(k).getAsString());
        if(value<0)throw new IllegalArgumentException("Invalid time");
        return value;
    }
    private boolean empty(){return phase.isEmpty()&&flag.isEmpty()&&access.isEmpty()&&clock.isEmpty()&&after==0&&before==0;}
    static boolean visible(ServerPlayer p,Offer o){
        var g=gates.get(o.id());
        if(!o.sell()&&MarketEvents.personal(p,o.goods().id()))return false;
        return g==null||MarketEvents.allowed(p,g.phase,g.flag,g.access,g.clock,g.after,g.before);
    }
    static boolean publicStock(Offer o){return !gates.containsKey(o.id());}
    static int floor(int amount){return Math.max(1,(amount*66+99)/100);}
    static MarketEvents.Pricing pricing(ServerPlayer p,Offer offer,int lots,int reserve){
        int base=Math.multiplyExact(offer.price(),lots);
        if(!offer.sell())return new MarketEvents.Pricing(base,"",base,base);
        return MarketEvents.quote(p,offer.id().split("\\.",2)[0],offer.id(),offer.goods().id(),
            offer.goods().amount()*lots,base,Math.max(reserve,floor(base)));
    }
    static int total(ServerPlayer p,Offer offer,int lots){
        return pricing(p,offer,lots,0).charged();
    }
    static int agreed(ServerPlayer p,Offer o,long shift,int lots){
        return agreed(p,o,shift,lots,total(p,o,lots));
    }
    static int agreed(ServerPlayer p,Offer o,long shift,int lots,int asking){
        var promise=Bargain.quote(Ledger.data(),p,shift,o,lots,asking);
        return promise==null||promise.price()<=0?asking:promise.price();
    }
}
