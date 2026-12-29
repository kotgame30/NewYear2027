package frostdeath;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.minecraft.nbt.*;

/** Instant grants are a debit of the original quote. Counters live on the lot, not on a player or menu. */
final class Quick {
    private Quick(){}
    static String category(Assay q,ItemStack s){
        if(!q.trade()||q.special())return "";
        if(q.money()&&ItemStack.isSameItemSameComponents(s,Assay.coinShape()))return "coins";
        if(q.key().startsWith("tacz:ammo@tacz:")||s.is(Items.ARROW)||s.is(Items.SPECTRAL_ARROW))return "ammo";
        if(q.key().matches("minecraft:potion@minecraft:(strong_|long_)?(healing|regeneration)"))return "aid";
        if(s.has(DataComponents.FOOD)&&q.supply()&&q.cost()<=2&&!s.is(Items.ROTTEN_FLESH)&&
                !s.is(Items.POISONOUS_POTATO)&&!s.is(Items.PUFFERFISH)&&!s.is(Items.SPIDER_EYE))return "food";
        return "";
    }
    static int limit(Lot l){
        int cap=Dispatch.terms(l).cap();
        int n=l.policy.getInt("quick_share");
        return n==0?0:Math.min(cap,Math.max(1,cap*n/100));
    }
    static int available(Lot l,int slot){
        if(Dispatch.phase(l)!=Dispatch.READY||Dispatch.raid(l))return 0;
        var q=Dispatch.terms(l).rows().get(slot);
        if(q==null||l.policy.getBoolean("magazine")&&!q.money())return 0;
        var s=l.stock(slot);
        String kind=category(q,s);
        if(kind.isEmpty())return 0;
        int n=Math.min(s.getCount(),l.policy.getInt("limit_"+kind)-l.policy.getInt("taken_"+kind));
        if(!q.money())n=Math.min(n,Math.max(0,limit(l)-Dispatch.spent(l))/q.cost()*q.portion());
        return Math.max(0,n);
    }
    static int total(Lot l,Map<Integer,Integer> items){
        if(items.isEmpty()||Dispatch.phase(l)!=Dispatch.READY||Dispatch.raid(l))return -1;
        Map<String,Integer> perClass=new HashMap<>();
        Map<Integer,Integer> units=new LinkedHashMap<>();
        var terms=Dispatch.terms(l);
        for(var e:items.entrySet()){
            int k=e.getKey(),n=e.getValue();
            if(n<=0||n>available(l,k))return -1;
            var q=terms.rows().get(k);
            var kind=category(q,l.stock(k));
            if(perClass.merge(kind,n,Integer::sum)+l.policy.getInt("taken_"+kind)>l.policy.getInt("limit_"+kind))return -1;
            if(!q.money())units.put(k,n);
        }
        int cost=units.isEmpty()?0:terms.total(units,l::stock);
        return cost<0||Dispatch.spent(l)+cost>limit(l)?-1:cost;
    }
    static void take(Lot next,Map<Integer,Integer> chosen,int cost,UUID actor,long now){
        if(cost<0||cost!=total(next,chosen))throw new IllegalArgumentException("Invalid fast withdrawal");
        var p=next.policy;
        var t=Dispatch.terms(next);
        chosen.forEach((k,n)->{
            String name="taken_"+category(t.rows().get(k),next.stock(k));
            p.putInt(name,n+p.getInt(name));
        });
        p.putInt("quick_cost",Dispatch.spent(next)+cost);
        Dispatch.event(next,now,"quick",actor);
        var log=p.getList("route",Tag.TAG_COMPOUND);
        var row=log.getCompound(log.size()-1);
        row.putInt("cost",cost);row.put("units",Dispatch.quantities(chosen));
        LossNotes.record(next,next,chosen,"quick");
        TrailEvents.units(next,next,null,actor,"goods.received",chosen,"quick");
        Pockets.settle(next,chosen);
        var live=t.live(next);
        Dispatch.freeze(next,live);
        if(!Surrender.useful(next))Dispatch.release(next,now,next.empty()?"quick_empty":"quick_only",false);
    }
}
