package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import static frostdeath.Contraband.*;

/** Server appraisal at the customer's last review. The only persisted prices belong to accepted
 * operations, never to browsing. Nothing here is an inventory or creates physical currency. */
final class CounterTerms {
    private CounterTerms(){}
    static final List<String> ORDER=List.of("minecraft:diamond","minecraft:emerald","minecraft:gold_ingot",
        "minecraft:iron_ingot","create:precision_mechanism","frostbases:servo");

    /** Prefer the declared family, never the first slot in a chest. A custom name is not a shield.
     * Damage, enchantments and unrecognised variants are not fungible. */
    static boolean ordinary(ItemStack s){
        for(var e:s.getComponentsPatch().entrySet())if(e.getKey()!=DataComponents.CUSTOM_NAME&&
            e.getKey()!=DataComponents.REPAIR_COST)return false;
        return !s.isDamageableItem()&&!s.isEmpty()&&!TrailEvents.personal(s);
    }

    static Map<Integer,Integer> owners(TradeBook b,Preview result){
        if(Satchel.fixed(b.lot))return Satchel.pledge(b.lot);
        Map<Integer,Integer> selected=new LinkedHashMap<>();
        if(!Surrender.current(b.lot)||b.buyer||b.vault||b.lot.policy.getBoolean("magazine"))return selected;
        int budget=result.spent(); // quick food, loose change and unused points never contribute
        for(String key:ORDER){
            var matching=new ArrayList<Line>();
            for(var row:b.shown.values()){
                int k=b.handles.get(row.id());
                var q=b.terms.rows().get(k);
                if(!q.key().equals(key)||q.special()||q.free()||row.price()==null||
                    result.owner().getOrDefault(row.id(),0)==0||!ordinary(b.lot.stock(k)))continue;
                matching.add(row);
            }
            if(matching.isEmpty())continue;
            // Group split stacks before rounding. Take only full point entitlements.
            matching.sort(Comparator.comparingInt((Line row)->Pockets.inside(b.handles.get(row.id()))?1:0)
                .thenComparingInt(row->b.lot.stock(b.handles.get(row.id())).has(DataComponents.CUSTOM_NAME)?1:0)
                .thenComparingInt(Line::id));
            var first=matching.getFirst();
            if(first.points()<=0||first.points()>budget)continue;
            int units=(budget/first.points())*first.portion(),used=0;
            for(var row:matching){
                if(row.family()!=first.family()||units==0)continue;
                int n=Math.min(units,result.owner().get(row.id()));
                if(n>0){selected.put(row.id(),n);units-=n;used+=n;}
            }
            budget-=((used+first.portion()-1)/first.portion())*first.points();
        }
        return selected;
    }

    static CompoundTag rates(TradeBook b){
        var result=new CompoundTag();
        if(b.partner instanceof Reception rx)result.putString("tariff",rx.tariff());
        var lines=new ListTag();
        for(var row:b.shown.values())if(row.price()!=null){
            var tag=new CompoundTag();
            int k=b.handles.get(row.id());
            var p=TradeBook.product(b.lot.stock(k),b.terms.rows().get(k));
            var q=row.price();
            tag.putInt("row",row.id());tag.putInt("family",row.family());
            tag.putString("key",p.key());tag.putString("grade",p.grade());
            tag.putInt("points",p.points());tag.putInt("portion",p.portion());
            tag.putInt("wear",p.wear());tag.putBoolean("supply",p.supply());
            tag.putInt("sell",q.sell());tag.putInt("redeem",q.redeem());
            tag.putInt("public",q.publicCost());tag.putInt("packs",q.sellPortions());
            lines.add(tag);
        }
        result.put("prices",lines);return result;
    }

    static CompoundTag review(TradeBook b,Preview v){
        var result=rates(b);
        result.put("payable",Dispatch.quantities(owners(b,v)));
        return result;
    }

    static void bind(Shipping road,TradeBook b,Invoice invoice,Preview price,CompoundTag signed){
        var conditions=signed.copy();
        var ticket=invoice.ticket();
        var request=invoice.request();
        var l=b.lot;
        if(!rates(b).equals(signedRates(signed)))throw new IllegalStateException("Changed tariff");
        request.put("payable",conditions.get("payable").copy());
        if(!invoice.billable())return;
        if(!(road.partner instanceof Reception))return;
        if(conditions.getString("tariff").isBlank())throw new IllegalStateException("Missing tariff");
        var lines=new ListTag();
        var paid=b.buyer?price.receive():price.sold();
        var outstanding=new HashSet<>(paid.keySet());
        for(var e:conditions.getList("prices",Tag.TAG_COMPOUND)){
            var line=(CompoundTag)e;
            int handle=line.getInt("row");
            if(outstanding.remove(handle)){
                line.putInt("count",paid.get(handle));lines.add(line);
            }
        }
        if(!outstanding.isEmpty()||lines.isEmpty())throw new IllegalStateException("Unpriced basket");
        var seal=new CompoundTag();
        seal.putUUID("lot",l.id);seal.putUUID("reservation",UUID.randomUUID());
        seal.putInt("revision",l.revision);seal.put("lines",lines);
        seal.putString("tariff",conditions.getString("tariff"));
        boolean personal=Dispatch.phase(l)==Dispatch.BUYBACK;
        seal.putString("clock",personal?"personal":b.buyer?"none":"campaign");
        seal.putLong("limit",personal?Math.max(0,l.policy.getLong("buy_until")-road.clock.personal(l.owner)):
            b.buyer?0:Dispatch.left(l,road.clock.now()));
        seal.putInt("base",road.rules.workBase());seal.putInt("unit",road.rules.workUnit());
        seal.putInt("seconds",seconds(road.rules,ticket.work()));
        request.put("cash28",seal);
    }
    static CompoundTag signedRates(CompoundTag terms){
        var v=terms.copy();v.remove("payable");return v;
    }
    static int seconds(Rules r,int work){
        return work<=0?0:Math.addExact(r.workBase(),Math.multiplyExact(work,r.workUnit()));
    }

    /** Source has already debited the collector. Keep only the reviewed, priced units on the old
     * receipt ID. All else is immediately free, including the backpack and its remaining pockets. */
    static Lot split(Ledger store,Lot source,Terms t,Invoice invoice,long now,long personal,int duration){
        if(source.empty())return null;
        var paid=Dispatch.quantities(invoice.request().getList("payable",Tag.TAG_COMPOUND));
        if(paid.isEmpty()){Dispatch.setShelf(source,Dispatch.RETURN);return null;}
        Dispatch.freeze(source,t);
        var free=new LinkedHashMap<Integer,Integer>();
        var units=new LinkedHashMap<Integer,Integer>();
        for(int k:Remainder.positions(source)){
            int id=TicketRows.id(source,k);
            int n=t.rows().containsKey(k)?paid.getOrDefault(id,0):0;
            if(n!=0){
                if(n<0||!ORDER.contains(t.rows().get(k).key())||n>source.stock(k).getCount())
                    throw new IllegalStateException("Invalid owner remainder");
                units.put(k,n);paid.remove(id);
            }
            if(n<source.stock(k).getCount())free.put(k,source.stock(k).getCount()-n);
        }
        if(!paid.isEmpty()||units.isEmpty()||t.total(units,source::stock)>invoice.points())
            throw new IllegalStateException("Invalid owner quota");
        Lot returned=null;
        if(!free.isEmpty()){
            returned=Remainder.award(store,source,source.owner,source.ownerName(),free);
            Dispatch.release(returned,now,"protected",true);
            t=Remainder.debit(source,free);
        }
        Dispatch.setShelf(source,Dispatch.BUYBACK);
        Dispatch.freeze(source,t);
        source.policy.putLong("buy_until",Math.addExact(personal,duration));
        Dispatch.event(source,now,"buyback_ready",source.owner);
        return returned;
    }
}
