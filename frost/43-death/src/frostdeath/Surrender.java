package frostdeath;

import java.util.*;
import net.minecraft.world.item.ItemStack;

/** All three ways to leave a fire use this predicate and the same frozen coin split.
 * No general-purpose inventory and no issuance through the till. */
final class Surrender {
    private Surrender(){}
    static boolean current(Lot lot){return lot.policy.getInt("loot_revision")>=28&&!Dispatch.raid(lot);}
    static int sealed(Lot lot){return current(lot)&&Dispatch.active(lot)?lot.policy.getInt("bundle_coins"):0;}
    static boolean money(Lot l,int k){
        var s=l.stock(k);
        return !s.isEmpty()&&s.getCount()<=64&&ItemStack.isSameItemSameComponents(s,Assay.coinShape());
    }
    static int total(Lot l,Terms t){
        int count=0;
        for(var e:t.rows().entrySet())if(e.getValue().money()&&money(l,e.getKey()))count+=l.stock(e.getKey()).getCount();
        return count;
    }
    static void plan(Lot l,Terms t,Rules rules,int percent){
        int m=Math.min(total(l,t),Math.min(rules.pocketCoins()+rules.deliveryCoins(),rules.coins()))*percent/100;
        int quick=Math.min(rules.pocketCoins(),m);
        l.policy.putInt("loot_revision",28);
        l.policy.putInt("limit_coins",quick);
        l.policy.putInt("bundle_coins",m-quick);
    }
    static boolean selectable(Lot l,Assay q){
        if(Dispatch.raid(l))return true;
        if(q.money())return false;
        if(l.policy.getBoolean("magazine"))return auto(l,q);
        return q.special()?Dispatch.spent(l)==0:q.cost()<=Dispatch.budget(l);
    }
    static boolean cargo(Lot l){
        if(!Dispatch.active(l))return false;
        if(Satchel.fixed(l))return !Satchel.cargo(l).isEmpty();
        var t=Dispatch.terms(l);
        if(sealed(l)>0&&total(l,t)>=sealed(l))return true;
        if(Satchel.choosing(l)&&Satchel.canPack(l,t))return true;
        for(var e:t.rows().entrySet())
            if(selectable(l,e.getValue())&&!l.stock(e.getKey()).isEmpty())return true;
        return false;
    }
    static boolean useful(Lot l){
        if(cargo(l))return true;
        if(Dispatch.phase(l)!=Dispatch.READY)return false;
        for(int k:Dispatch.terms(l).rows().keySet())if(Quick.available(l,k)>0)return true;
        return false;
    }
    /** Close the instant window, moving only physical surplus to the owner's record.
     * Carrying a backpack with a fractional coin stack must not duplicate the pocket. */
    static void closeFast(Lot l,Lot mine){
        if(!current(l)||Dispatch.phase(l)!=Dispatch.READY)return;
        int left=sealed(l);
        var terms=Dispatch.terms(l);
        Map<Integer,Integer> surplus=new LinkedHashMap<>();
        for(var e:terms.rows().entrySet()){
            int k=e.getKey();
            if(!e.getValue().money())continue;
            if(!money(l,k))throw new IllegalStateException("Nonstandard change in escrow");
            var s=l.stock(k);
            int keep=Math.min(s.getCount(),left);left-=keep;
            if(keep<s.getCount()){
                int n=s.getCount()-keep;
                mine.append(s.copyWithCount(n),Pockets.inside(k)?Outfit.Place.loose():Outfit.origin(l,k));
                surplus.put(k,n);
            }
        }
        if(left!=0)throw new IllegalStateException("Missing change in escrow");
        if(!surplus.isEmpty())Dispatch.freeze(l,Remainder.debit(l,surplus));
        l.policy.putBoolean("fast_closed",true);
    }
    static boolean auto(Lot l,Assay q){
        return current(l)&&(q.money()||l.policy.getBoolean("magazine")&&q.key().equals("tacz:ammo@tacz:762x39"));
    }
    static Map<Integer,Integer> automatic(Lot l){
        var forced=new LinkedHashMap<Integer,Integer>();
        if(!current(l)||!Dispatch.hauled(l))return forced;
        int cash=0,ammo=0;
        for(var e:Dispatch.terms(l).rows().entrySet())if(auto(l,e.getValue())){
            int k=e.getKey(),count=l.stock(k).getCount();
            if(e.getValue().money()){
                if(!money(l,k))throw new IllegalStateException("Wrong coin");
                cash+=count;
            }else ammo+=count;
            forced.put(k,count);
        }
        if(cash!=sealed(l)||ammo!=(l.policy.getBoolean("magazine")?7:0))
            throw new IllegalStateException("Seal mismatch");
        return forced;
    }
}
