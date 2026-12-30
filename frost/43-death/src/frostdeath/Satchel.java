package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;

/**
 * Death 30. A signed bag is a subset of the original Lot, never another inventory.
 * Between the fire and the desk every remaining unit is either cargo or a pledge.
 * Stable handles survive compaction, including moving a pocket out of a returned bag.
 */
final class Satchel {
    private Satchel(){}
    static boolean current(Lot l){return l!=null&&l.policy.getInt("loot_revision")==30&&!Dispatch.raid(l);}
    static boolean choosing(Lot l){return current(l)&&Dispatch.phase(l)==Dispatch.READY;}
    static boolean fixed(Lot l){return current(l)&&(Dispatch.hauled(l)||Dispatch.ground(l));}
    // Neither a signed PvP bag nor an ordinary withdrawal needs another
    // selection at the counter. Special claims still have their own procedure.
    static boolean direct(Lot l){
        if(fixed(l))return true;
        if(l==null||!Dispatch.raid(l)||!Dispatch.hauled(l)||!l.policy.hasUUID("vault_id"))return false;
        var rows=Dispatch.terms(l).rows();
        return !rows.isEmpty()&&rows.values().stream().noneMatch(Assay::special);
    }
    /** Public to the courier only. A vault lot contains just the actual withdrawal.
     * A PvP lot can also contain a private pledge, which must never be shown here. */
    static Map<Integer,Integer> manifest(Lot l){
        if(fixed(l))return cargo(l);
        if(!Dispatch.raid(l))return Map.of();
        var out=new LinkedHashMap<Integer,Integer>();
        for(int k:Dispatch.terms(l).rows().keySet()){
            var stack=l.stock(k);
            if(!stack.isEmpty())out.put(TicketRows.id(l,k),stack.getCount());
        }
        return out;
    }
    static void start(Lot l,Rules rules,int duration,int factor){
        var p=l.policy;
        p.putInt("loot_revision",30);
        p.putBoolean("single_pocket",true); // Individual ordinary items only. Old sealed roots are immutable.
        p.putBoolean("single30",factor==100&&rules.oneTrophy());
        p.putInt("share30",rules.pledgeShare());
        p.putInt("per_cargo30",rules.pledgePerCargo());
        p.putInt("haul30",duration);
        p.putLong("expires",Dispatch.priority(l)+rules.openTicks());
    }
    static boolean single(Lot l,Terms t,int k,Assay q){
        if(!current(l)||!l.policy.getBoolean("single30")||q.cost()<=t.cap()||q.supply()||
           q.free()||q.money()||q.special()||q.volume()||Pockets.inside(k)&&!l.policy.getBoolean("single_pocket"))return false;
        var s=l.stock(k);
        return !s.isEmpty()&&!Pockets.backpack(s)&&!s.has(DataComponents.CONTAINER)&&
            !s.has(DataComponents.BUNDLE_CONTENTS)&&!s.has(DataComponents.CONTAINER_LOOT)&&
            !s.has(DataComponents.BLOCK_ENTITY_DATA)&&!TrailEvents.personal(s);
    }
    static boolean canPack(Lot l,Terms t){
        if(!current(l))return false;
        for(var e:t.rows().entrySet())if(single(l,t,e.getKey(),e.getValue()))return true;
        return false;
    }
    static Set<Integer> roots(Lot l,Terms t){
        if(!current(l)||!Dispatch.active(l))return t.roots();
        var roots=new LinkedHashSet<Integer>();
        t.rows().forEach((k,q)->{
            if(fixed(l)||q.money()||q.cost()<=t.cap()||single(l,t,k,q))roots.add(Pockets.root(k));
        });
        return roots;
    }
    static Map<Integer,Integer> cargo(Lot l){return recorded(l,"cargo30");}
    static Map<Integer,Integer> pledge(Lot l){return recorded(l,"pledge30");}
    private static Map<Integer,Integer> recorded(Lot l,String field){
        return Dispatch.quantities(l.policy.getList(field,Tag.TAG_COMPOUND));
    }
    private static Map<Integer,Integer> handles(Lot l,Map<Integer,Integer> quantities){
        var result=new LinkedHashMap<Integer,Integer>();
        quantities.forEach((k,n)->{
            if(result.put(TicketRows.id(l,k),n)!=null)throw new IllegalStateException("Duplicate bag row");
        });
        return result;
    }
    static void check(Lot l,Terms t){
        var cargo=cargo(l);var deposit=pledge(l);
        if(cargo.isEmpty())throw new IllegalStateException("Empty bag");
        int cash=0;
        for(var e:t.rows().entrySet()){
            int k=e.getKey(),id=TicketRows.id(l,k);
            int n=cargo.getOrDefault(id,0),d=deposit.getOrDefault(id,0);
            if(n+d!=l.stock(k).getCount()||d!=0&&!CounterTerms.ORDER.contains(e.getValue().key()))
                throw new IllegalStateException("Wrong bag contents");
            if(e.getValue().money()){
                if(!Surrender.money(l,k)||d!=0)throw new IllegalStateException("Wrong change");
                cash+=n;
            }
            cargo.remove(id);deposit.remove(id);
        }
        if(!cargo.isEmpty()||!deposit.isEmpty()||cash!=Surrender.sealed(l)||Remainder.positions(l).size()!=t.rows().size())
            throw new IllegalStateException("Incomplete bag");
    }

    /** Each physical coin is assigned at most once even across several partial stacks. */
    record Offer(Map<Integer,Integer> pocket,Map<Integer,Integer> delivery){}
    static Offer offer(Lot l,Terms t){
        var now=new LinkedHashMap<Integer,Integer>();var later=new LinkedHashMap<Integer,Integer>();
        int quick=l.policy.getInt("limit_coins"),pay=Surrender.sealed(l);
        var food=new LinkedHashMap<String,Integer>();
        var units=new LinkedHashMap<Assay,Integer>();
        int budget=Quick.limit(l);
        for(var e:t.rows().entrySet()){
            int k=e.getKey();var q=e.getValue();var s=l.stock(k);
            if(q.money()){
                if(!Surrender.money(l,k))throw new IllegalStateException("Wrong coin");
                int a=Math.min(quick,s.getCount()),b=Math.min(pay,s.getCount()-a);
                if(a>0)now.put(k,a);
                if(b>0)later.put(k,b);
                quick-=a;pay-=b;continue;
            }
            String kind=Quick.category(q,s);
            if(kind.isBlank()||!q.supply())continue;
            int already=units.getOrDefault(q,0),used=food.getOrDefault(kind,0);
            int max=(budget+q.price(already))/q.cost()*q.portion()-already;
            int n=Math.min(Math.min(s.getCount(),l.policy.getInt("limit_"+kind)-used),max);
            if(n<1)continue;
            now.put(k,n);units.put(q,n+already);food.put(kind,used+n);
            budget-=q.price(n+already)-q.price(already);
        }
        if(quick>0||pay>0)throw new IllegalStateException("Missing change");
        return new Offer(now,later);
    }

    record Plan(Map<Integer,Integer> pocket,Map<Integer,Integer> goods,Map<Integer,Integer> delivery,
                Map<Integer,Integer> deposit,Map<Integer,Integer> free,int cost){}
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Invalid field selection");}
    /** Positive keys are physical rows for the garage. ~key is optional instant food/aid/ammo.
     * Both parts of the fixed change are reconstructed, never read from a client. */
    static Plan quote(Lot l,Map<Integer,Integer> request,Contraband.Partner till){
        require(choosing(l)&&request.size()<=Wire.BASKET);
        Terms t=Dispatch.terms(l);
        var offer=offer(l,t);
        var pocket=new LinkedHashMap<Integer,Integer>();
        offer.pocket.forEach((k,n)->{if(t.rows().get(k).money())pocket.put(k,n);});
        var goods=new LinkedHashMap<Integer,Integer>();
        for(var e:new TreeMap<>(request).entrySet()){
            int addr=e.getKey(),k=addr<0?~addr:addr,n=e.getValue();
            var q=t.rows().get(k);
            require(q!=null&&q.trade()&&!q.money()&&!q.special()&&!q.free()&&n>0&&n<=l.stock(k).getCount());
            if(q.volume())require(addr>=0&&n==1&&SpecialStock.recorded(l.stock(k)));
            if(addr<0){
                require(n<=offer.pocket.getOrDefault(k,0));
                pocket.put(k,n);
            }else goods.put(k,n);
        }
        var delivery=new LinkedHashMap<>(offer.delivery);
        delivery.putAll(goods);
        require(!pocket.isEmpty()||!delivery.isEmpty());
        if(!pocket.isEmpty())require(Quick.total(l,pocket)>=0);
        int cost=goods.isEmpty()?0:t.total(goods,l::stock);
        require(cost>=0);
        if(cost>t.cap()){
            require(goods.size()==1);
            int k=goods.keySet().iterator().next();
            require(goods.get(k)==1&&single(l,t,k,t.rows().get(k)));
        }
        var used=new LinkedHashMap<>(pocket);
        delivery.forEach((k,n)->used.merge(k,n,Math::addExact));
        used.forEach((k,n)->require(n<=l.stock(k).getCount()));
        var deposit=pledge(l,t,goods,used,till);
        deposit.forEach((k,n)->used.merge(k,n,Math::addExact));
        var free=new LinkedHashMap<Integer,Integer>();
        for(int k:Remainder.positions(l)){
            int left=l.stock(k).getCount()-used.getOrDefault(k,0);
            require(left>=0);
            if(left>0)free.put(k,left);
        }
        return new Plan(pocket,goods,delivery,deposit,free,cost);
    }

    // Only durable assets count. Food, pocket cash and stacks of cheap parts cannot inflate collateral.
    static int ceiling(Lot l,int assets,int selected){
        return (int)Math.min((long)assets*l.policy.getInt("share30")/100,
                             (long)selected*l.policy.getInt("per_cargo30")/100);
    }
    private static Map<Integer,Integer> pledge(Lot l,Terms t,Map<Integer,Integer> goods,
                                               Map<Integer,Integer> used,Contraband.Partner till){
        var result=new LinkedHashMap<Integer,Integer>();
        var valuable=new LinkedHashMap<Integer,Integer>();
        goods.forEach((k,n)->{if(!t.rows().get(k).supply())valuable.put(k,n);});
        if(valuable.isEmpty())return result;
        int budget=ceiling(l,t.assets(),t.total(valuable,l::stock));
        for(var key:CounterTerms.ORDER){
            if(budget==0)break;
            var family=new LinkedHashMap<Assay,List<Integer>>();
            for(var e:t.rows().entrySet()){
                int k=e.getKey();var q=e.getValue();
                if(!q.key().equals(key)||q.supply()||q.money()||q.cost()>budget)continue;
                var s=l.stock(k);
                if(s.getCount()<=used.getOrDefault(k,0)||!CounterTerms.ordinary(s)||TradeBook.price(till,s,q)==null)continue;
                family.computeIfAbsent(q,unused->new ArrayList<>()).add(k);
            }
            for(var e:family.entrySet()){
                var q=e.getKey();int units=0,limit=budget/q.cost()*q.portion();
                e.getValue().sort(Comparator.comparingInt((Integer k)->Pockets.inside(k)?1:0)
                    .thenComparingInt(k->l.stock(k).has(DataComponents.CUSTOM_NAME)?1:0).thenComparingInt(k->k));
                for(int k:e.getValue()){
                    int n=Math.min(limit-units,l.stock(k).getCount()-used.getOrDefault(k,0));
                    if(n>0){result.put(k,n);units+=n;}
                }
                budget-=q.price(units);
            }
        }
        return result;
    }

    static boolean liveCash(Shipping road,UUID player){
        return CashPort.allow(road.game.server,player)&&(!(road.partner instanceof Reception rx)||!rx.tariff().isBlank());
    }
    static String pack(Shipping road,ServerPlayer player,Lot l,Map<Integer,Integer> request){
        var actor=player.getUUID();
        if(!road.valid(player,l)||!choosing(l)||!Dispatch.allowed(l,actor,road.clock.now())||actor.equals(l.owner)||
           !Sites.accessible(player,l.place)||player.containerMenu!=player.inventoryMenu||
           !player.inventoryMenu.getCarried().isEmpty()||Campaign.frozen(road.game.server))
            return "Подойди к огню и проверь право на добычу.";
        if(!liveCash(road,actor))return "Касса недоступна. Все вещи остались у огня.";
        final Plan plan;
        try{plan=quote(l,request,road.partner);}
        catch(IllegalArgumentException ex){return "Этот набор не помещается. Сними лишнее и повтори.";}
        boolean carry=!plan.delivery.isEmpty();
        if(carry&&road.bags(actor).size()>=road.rules.bags())return "Все крепления заняты. Сними или передай один мешок.";
        var image=new Packing(player);
        for(var e:plan.pocket.entrySet()){
            int k=e.getKey(),n=e.getValue();
            if(image.insert(Pockets.foreign(l,k),n,-1)!=n)
                return "Освободи место в инвентаре. Всё осталось у огня.";
        }
        var store=road.store;var next=store.edit(l);long now=road.clock.now();
        var p=next.policy;
        if(!plan.pocket.isEmpty()){
            LossNotes.record(next,l,plan.pocket,"quick");
            TrailEvents.units(next,l,null,actor,"goods.received",plan.pocket,"quick");
            Dispatch.event(next,now,"quick",actor);
        }
        Lot personal=null;
        if(carry){
            // Handles are recorded *before* a returned shell moves a selected pocket to a loose slot.
            p.put("cargo30",Dispatch.quantities(handles(l,plan.delivery)));
            p.put("pledge30",Dispatch.quantities(handles(l,plan.deposit)));
            p.putInt("price30",plan.cost);
            var remove=new LinkedHashMap<>(plan.pocket);
            if(!plan.free.isEmpty()){
                personal=Remainder.award(store,l,l.owner,l.ownerName(),plan.free);
                Dispatch.release(personal,now,"protected",false);
                plan.free.forEach((k,n)->remove.merge(k,n,Math::addExact));
            }
            var prices=Remainder.debit(next,remove);
            p.putBoolean("fast_closed",true);p.putLong("packed_at",now);
            p.putLong("expires",now+p.getInt("haul30"));
            p.putLong("latest",Math.max(Dispatch.until(next),now+Math.min(180*60*20L,
                p.getInt("haul30")+(long)p.getInt("extension")*p.getInt("extension_limit"))));
            Dispatch.setCarrier(next,actor,now,"pickup");
            Dispatch.freeze(next,prices);
            check(next,prices);
        }else{
            Pockets.settle(next,plan.pocket);
            Dispatch.release(next,now,"quick_only",false);
        }
        if(!liveCash(road,actor))return "Касса не ответила. Ничего не списано.";
        road.clock.save();
        var changes=personal==null?new Lot[]{next}:new Lot[]{next,personal};
        Exposure.commit(player);
        store.commit(player,image,changes);
        if(carry)road.game.follow(player,l.id);
        var owner=road.game.server.getPlayerList().getPlayer(l.owner);
        boolean rest=personal!=null||!carry&&!next.empty();
        if(owner!=null&&rest)road.game.follow(owner,personal!=null?personal.id:next.id);
        road.note(l.owner,(rest?"Остаток можно забрать у огня. ":"")+
            (carry?"Груз в пути. Вернёшь мешок — получишь своё бесплатно.":"Припасы забрали на месте."));
        road.refreshLoads();
        Contact.SLING.only(player,.81f);
        return "";
    }
}
