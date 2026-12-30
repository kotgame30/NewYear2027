package frostdeath;

import java.util.*;
import net.minecraft.world.item.ItemStack;

/** Split on detached copies. A surviving rucksack keeps its real pockets until the owner takes
 * the shell or the personal term ends. Never list or charge for the sealed contents. */
final class Remainder {
    private Remainder(){}
    static List<Integer> positions(Lot l){
        List<Integer> all=new ArrayList<>();
        for(int i=0;i<l.size();i++){
            var stack=l.item(i);
            if(stack.isEmpty())continue;
            all.add(i);
            if(Pockets.backpack(stack))for(boolean tools:new boolean[]{false,true}){
                var slots=TravelBags.contents(stack,tools);
                for(int j=0;j<slots.size();j++)if(!slots.get(j).isEmpty())all.add(Pockets.key(i,tools,j));
            }
        }
        return all;
    }
    /** Preserve filters for the real owner, scrub them for every other recipient. */
    static Lot award(Ledger store,Lot from,UUID winner,String alias,Map<Integer,Integer> chosen){
        boolean own=winner.equals(from.owner);
        var out=from.split(store,winner,alias,own?"Оплаченные вещи":"Выдача на приёмке");
        Dispatch.setShelf(out,Dispatch.PAID);
        for(var e:new TreeMap<>(chosen).entrySet()){
            int k=e.getKey(),n=e.getValue();
            int root=Pockets.root(k);
            var original=from.stock(k);
            if(n<1||n>original.getCount())throw new IllegalStateException("Invalid entitlement");
            if(own&&Pockets.inside(k)&&chosen.containsKey(root))continue;
            Outfit.Place at=own&&!Pockets.inside(k)?Outfit.origin(from,k):Outfit.Place.loose();
            ItemStack item;
            if(own&&Pockets.backpack(original)){
                item=original.copy();
                for(boolean tools:new boolean[]{false,true}){
                    var slots=TravelBags.contents(original,tools);
                    if(slots.isEmpty())continue;
                    var retained=new ArrayList<ItemStack>();
                    for(int j=0;j<slots.size();j++)
                        retained.add(slots.get(j).copyWithCount(chosen.getOrDefault(Pockets.key(k,tools,j),0)));
                    if(!net.minecraft.world.item.ItemStack.listMatches(slots,retained))TravelBags.replace(item,tools,retained);
                }
            }else item=(own?original:Pockets.foreign(from,k)).copyWithCount(n);
            out.append(item,at);
        }
        return out;
    }
    /** Carry the snapshot price to loose slots when the shell was taken. */
    static Terms debit(Lot l,Map<Integer,Integer> all){
        var original=Dispatch.terms(l);
        var moved=Pockets.settle(l,all);
        var handles=new LinkedHashMap<Integer,Integer>();
        var shifted=new LinkedHashMap<Integer,Assay>();
        original.rows().forEach((k,q)->{
            int dest=moved.getOrDefault(k,k);
            if(!l.stock(dest).isEmpty()){shifted.put(dest,q);handles.put(k,dest);}
        });
        TicketRows.move(l,handles);
        return original.withRows(shifted);
    }
    static void price(Lot l,Terms snapshot,long personal,long duration){
        if(l.empty()){Dispatch.setShelf(l,Dispatch.RETURN);return;}
        var rows=new LinkedHashMap<Integer,Assay>();
        for(int k:positions(l)){
            var stack=l.stock(k);
            var q=snapshot.rows().get(k);
            rows.put(k,q==null||q.cost()>snapshot.cap()||q.special()||q.money()?Assay.privateUnit(stack):q);
        }
        if(rows.values().stream().allMatch(Assay::free)){
            Dispatch.setShelf(l,Dispatch.RETURN);return;
        }
        Dispatch.setShelf(l,Dispatch.BUYBACK);
        Dispatch.freeze(l,snapshot.withRows(rows));
        l.policy.putLong("buy_until",Math.addExact(personal,duration));
    }
    static void afterPurchase(Lot l,Terms terms){
        if(l.empty()||terms.rows().values().stream().allMatch(Assay::free))Dispatch.setShelf(l,Dispatch.RETURN);
        else Dispatch.freeze(l,terms);
    }
    /** Detach only the units behind an unresolved receipt. Preserve the old ID for status(op)
     * and place everything else back at the same price and deadline in the same commit. */
    static List<Lot> reserve(Ledger store,Lot source,Invoice order,long now){
        if(!Dispatch.sale(source)||!Dispatch.pending(source)||source.policy.getBoolean("partial_reserve"))
            throw new IllegalStateException("Reservation stage");
        var other=new LinkedHashMap<Integer,Integer>();
        for(int k:positions(source)){
            int n=source.stock(k).getCount()-order.items().getOrDefault(k,0);
            if(n<0)throw new IllegalStateException("Overdrawn reservation");
            if(n>0)other.put(k,n);
        }
        var held=store.edit(source);
        held.policy.putBoolean("partial_reserve",true);
        Dispatch.event(held,now,"pending_units",order.ticket().actor());
        if(other.isEmpty())return List.of(held);
        var registry=store.server.registryAccess();
        var tag=source.encode(registry);
        tag.putInt("number",store.next(source.owner));tag.putInt("revision",0);
        tag.getCompound("death").putUUID("Id",UUID.randomUUID());
        var policy=tag.getCompound("policy");
        for(String key:List.of("pending","operations","partial_reserve","delivered","stamp","collector",
                "p09_id","p09_owner","p09_revision","route","facts28","removed28","job28","winner","killed","raider","holder"))policy.remove(key);
        policy.putUUID("source",source.root());
        var rest=Lot.read(registry,tag);
        afterPurchase(rest,debit(rest,order.items()));
        Dispatch.event(rest,now,"unreserved",source.owner);
        Dispatch.freeze(held,debit(held,other));
        // When an unselected bag remains on the shelf its reserved contents now occupy loose slots.
        held.compact();
        var picked=new LinkedHashMap<Integer,Integer>();
        for(int k:positions(held))picked.put(k,held.stock(k).getCount());
        if(picked.size()!=order.items().size()||picked.values().stream().mapToInt(i->i).sum()!=
            order.items().values().stream().mapToInt(i->i).sum())throw new IllegalStateException("Reservation count");
        held.policy.put("pending",order.relocated(picked).tag());
        return List.of(held,rest);
    }
    /** A protected weapon does not belong to a timed shelf, even for zero coins. */
    static Lot freeSamples(Ledger store,Lot l,long now){
        if(!Dispatch.sale(l))return null;
        var keep=new LinkedHashMap<Integer,Integer>();
        for(int k:positions(l))if(Legend.sample(l.stock(k)))keep.put(k,1);
        if(keep.isEmpty())return null;
        var personal=award(store,l,l.owner,l.ownerName(),keep);
        Dispatch.release(personal,now,"unclaimed_sample",true);
        afterPurchase(l,debit(l,keep));
        return personal;
    }
    /** Seal the boundary once. Remove all protected units, even if hidden inside a pack.
     * If the shell itself is free, the ordinary units become loose lots; no cherry-picking its price. */
    static List<Lot> publish(Ledger store,Lot owned,long now){
        var next=store.edit(owned);
        var t=Dispatch.terms(next);
        Map<Integer,Integer> free=new LinkedHashMap<>();
        t.rows().forEach((k,q)->{if(q.free())free.put(k,next.stock(k).getCount());});
        var result=new ArrayList<Lot>();
        if(!free.isEmpty()){
            var personal=award(store,next,next.owner,next.ownerName(),free);
            Dispatch.release(personal,now,"protected",true);
            result.add(personal);
            t=debit(next,free);
        }
        Dispatch.setShelf(next,Dispatch.PUBLIC);
        Dispatch.freeze(next,t);
        Dispatch.event(next,now,"public",null);
        result.add(next);
        return result;
    }
}
