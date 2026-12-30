package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;

/** One live stage, one physical authority. Both a seal and an unlocked sack are keys to
 * a Death, never Minecraft ItemStacks. Personal and paid shelves never become public. */
final class Dispatch {
    static final int PERSONAL=0, READY=1, CARRIED=2, RETURN=3, GROUND=4, BUYBACK=5, PUBLIC=6, BIND=7, PAID=8, VAULT_PENDING=9;
    private Dispatch(){}
    static int phase(Lot l){return l.policy.getInt("stage");}
    static boolean active(Lot l){return phase(l)==READY||hauled(l)||ground(l);}
    static boolean ground(Lot l){return phase(l)==GROUND;}
    static boolean hauled(Lot l){return phase(l)==CARRIED;}
    static boolean counter(Lot l){return switch(phase(l)){case RETURN,BUYBACK,PUBLIC,BIND,PAID -> true;default -> false;};}
    static boolean free(Lot l){return phase(l)==RETURN||phase(l)==PAID;}
    static boolean sale(Lot l){return phase(l)==BUYBACK||phase(l)==PUBLIC;}
    static boolean raid(Lot l){return l.policy.getBoolean("vault");}
    static boolean pending(Lot l){return l.policy.contains("pending");}
    static long until(Lot l){return l.policy.getLong("expires");}
    static long priority(Lot l){return l.policy.getLong("priority");}
    static long left(Lot l,long now){return Math.max(0,until(l)-now);}
    static int spent(Lot l){return l.policy.getInt("quick_cost");}
    static int budget(Lot l){return Math.max(0,terms(l).cap()-spent(l));}
    static UUID uid(Lot l,String key){return l.policy.hasUUID(key)?l.policy.getUUID(key):null;}
    static boolean holder(Lot l,UUID who){
        return active(l)&&who!=null&&who.equals(uid(l,"holder"));
    }
    static boolean allowed(Lot l,UUID who,long now){
        if(!active(l)||pending(l)||now>=until(l)||who==null)return false;
        return ground(l)||holder(l,who)||phase(l)==READY&&now>=priority(l);
    }
    static boolean student(Lot l,UUID who){
        return l.policy.contains("training_owner")&&l.policy.hasUUID("student")&&l.policy.getUUID("student").equals(who);
    }
    static boolean knows(Lot l,UUID who){
        if(phase(l)==PUBLIC||phase(l)==VAULT_PENDING)return false;
        return who.equals(l.owner)||holder(l,who)||student(l,who)||phase(l)==BIND&&who.equals(uid(l,"applicant"));
    }
    static Set<Integer> locked(Lot l){return active(l)?Satchel.roots(l,terms(l)):Set.of();}
    static Terms terms(Lot l){return Terms.read(l.policy.getCompound("terms"));}
    static boolean personal(Lot l){return phase(l)==PERSONAL||free(l)||active(l)&&l.policy.getInt("sealed")<l.stacks();}
    static boolean anchor(Lot l){return phase(l)==PERSONAL||phase(l)==READY||ground(l)||hauled(l)&&personal(l);}
    static boolean sameCourier(Lot l,UUID who){return hauled(l)&&holder(l,who);}
    static void event(Lot lot,long now,String name,UUID actor){
        var log=lot.policy.getList("route",Tag.TAG_COMPOUND);
        var row=new CompoundTag();
        row.putLong("tick",now);row.putString("event",name);
        if(actor!=null)row.putUUID("who",actor);
        log.add(row);lot.policy.put("route",log);
        lot.policy.putString("last_event",name);
        TrailEvents.change(lot,name,actor);
    }
    static void schedule(Lot l,Rules r,long now,int hold,boolean vault){
        var p=l.policy;
        p.putInt("route_format",2);
        p.putLong("started",now);
        p.putLong("priority",now+(vault?0:r.priority()));
        p.putLong("expires",now+hold);
        p.putInt("extension",r.interception());
        p.putInt("extension_limit",r.bonuses());
        p.putLong("latest",now+Math.min(180*60*20,hold+r.interception()*r.bonuses()));
        for(String kind:List.of("food","aid","ammo","coins")){
            int n=switch(kind){case "food"->r.food();case "aid"->r.aid();case "ammo"->r.ammo();default->r.coins();};
            p.putInt("limit_"+kind,n);
        }
        p.putInt("quick_share",r.quickShare());
    }
    static void begin(Lot lot,Rates rates,UUID winner,long now){begin(lot,rates,winner,now,100);}
    static void begin(Lot l,Rates rates,UUID winner,long now,int percent){
        if(winner==null||l.empty()||l.owner.equals(winner))return;
        var t=Terms.forLot(rates,l);
        int cap=t.cap()*percent/100;
        t=t.withCap(cap);
        l.policy.putInt("factor",percent);
        l.policy.putInt("full_budget",Terms.baseCap(rates,t));
        l.policy.putUUID("winner",winner);
        l.policy.putLong("killed",now);
        // The last hit is a fact even when nothing fits into the resulting budget.
        TrailEvents.add(l,null,winner,"combat.confirmed","",1,"fatal");
        // A demonstration P09 claim is a separate procedure. Never dismantle a real gun.
        boolean field=t.rows().values().stream().noneMatch(Assay::special);
        if(!field&&!t.affordable(t.cap()))return;
        schedule(l,rates.route,now,rates.hold(),false);
        Surrender.plan(l,t,rates.route,percent);
        l.policy.putInt("stage",READY);
        if(field)Satchel.start(l,rates.route,rates.hold(),percent);
        if(!t.affordable(t.cap())&&!Satchel.canPack(l,t)){setShelf(l,PERSONAL);return;}
        freeze(l,t);
        l.policy.putUUID("holder",winner);
        if(!Surrender.useful(l)){setShelf(l,PERSONAL);return;}
        event(l,now,"granted",winner);
    }
    static void freeze(Lot l,Terms t){
        l.policy.put("terms",t.save());
        l.policy.putInt("sealed",Satchel.roots(l,t).size());
    }
    static void transferPriority(Lot l,UUID victor,long now){
        if(victor!=null&&now<priority(l))l.policy.putUUID("holder",victor);
        else l.policy.remove("holder");
        event(l,now,victor==null?"opened":"passed",victor);
    }
    static void ground(Lot l,UUID death,UUID killer,long now,String reason){
        var p=l.policy;
        p.putInt("stage",GROUND);
        p.remove("holder");p.remove("left");p.remove("lost_at");p.remove("training_courier");
        p.remove("challenger");p.remove("drop_death");p.remove("exit_pos");
        if(death!=null&&killer!=null){
            p.putUUID("challenger",killer);p.putUUID("drop_death",death);
        }
        event(l,now,reason,killer);
    }
    static void carry(Lot l,long now){carry(l,l.policy.getUUID("holder"),now);}
    static boolean carry(Lot l,UUID who,long now){
        var p=l.policy;
        if(!allowed(l,who,now)||hauled(l)||who.equals(l.owner)||!Surrender.cargo(l))throw new IllegalStateException("Invalid pickup");
        int before=bonusCount(l);
        if(ground(l)&&who.equals(uid(l,"challenger"))&&p.hasUUID("drop_death")&&!participant(l,who)
            &&before<p.getInt("extension_limit")&&until(l)<p.getLong("latest")){
            var earned=p.getCompound("awarded");
            if(!earned.contains(who.toString())&&p.getInt("extension")>0){
                earned.putUUID(who.toString(),p.getUUID("drop_death"));
                p.put("awarded",earned);
                p.putLong("expires",Math.min(p.getLong("latest"),until(l)+p.getInt("extension")));
                event(l,now,"bonus",who);
            }
        }
        if(ground(l)&&who.equals(uid(l,"challenger"))&&p.hasUUID("drop_death")&&bonusCount(l)==before)
            TrailEvents.add(l,null,who,"cargo.intercepted","",1,"no_extension");
        setCarrier(l,who,now,"pickup");
        return bonusCount(l)>before;
    }
    // The durable route is also the membership record, including saves made before this rule.
    // Finding a hidden parcel or accepting it from a friend counts as carrying it once.
    static boolean participant(Lot l,UUID who){
        if(who.equals(l.owner)||who.equals(uid(l,"winner"))||who.equals(uid(l,"first_carrier")))return true;
        for(var item:l.policy.getList("route",Tag.TAG_COMPOUND)){
            var e=(CompoundTag)item;
            if(e.hasUUID("who")&&who.equals(e.getUUID("who"))&&switch(e.getString("event")){
                case "pickup","handoff","vault_take","passed","granted","bonus" -> true;
                default -> false;
            })return true;
        }
        return false;
    }
    static int bonusCount(Lot l){return l.policy.getCompound("awarded").size();}
    static void setCarrier(Lot l,UUID who,long now,String action){
        var p=l.policy;
        p.remove("challenger");p.remove("drop_death");p.remove("left");p.remove("lost_at");p.remove("exit_pos");
        p.remove("training_courier");
        if(!p.hasUUID("first_carrier")){
            UUID first=who;
            for(var item:p.getList("route",Tag.TAG_COMPOUND)){
                var e=(CompoundTag)item;
                if(e.hasUUID("who")&&Set.of("pickup","handoff","vault_take").contains(e.getString("event"))){
                    first=e.getUUID("who");break;
                }
            }
            p.putUUID("first_carrier",first);
        }
        p.putInt("stage",CARRIED);p.putUUID("holder",who);
        event(l,now,action,who);
    }
    static void release(Lot l,long now,String reason,boolean atCounter){
        event(l,now,reason,l.owner);
        setShelf(l,atCounter?RETURN:PERSONAL);
    }
    static void setShelf(Lot l,int phase){
        l.policy.putInt("stage",phase);
        for(String key:List.of("holder","expires","sealed","terms","challenger","drop_death","left","lost_at","exit_pos","training_courier"))
            l.policy.remove(key);
    }
    static void receipt(Lot l,long now,UUID nonce,int cost,Map<Integer,Integer> items){
        l.policy.putUUID("stamp",nonce);
        var payer=l.policy.getUUID("holder");l.policy.putUUID("collector",payer);
        l.policy.putInt("spent",cost);
        l.policy.put("delivered",quantities(items));
        event(l,now,"settled",payer);
        setShelf(l,RETURN);
    }
    static ListTag quantities(Map<Integer,Integer> items){
        var out=new ListTag();
        items.forEach((slot,qty)->{
            var take=new CompoundTag();take.putInt("slot",slot);take.putInt("qty",qty);
            out.add(take);
        });
        return out;
    }
    static Map<Integer,Integer> quantities(ListTag tags){
        Map<Integer,Integer> result=new LinkedHashMap<>();
        for(var element:tags){
            var row=(CompoundTag)element;
            int k=row.getInt("slot"),n=row.getInt("qty");
            if(k<0||n<=0||result.put(k,n)!=null)throw new IllegalStateException("Invalid committed quantities");
        }
        return result;
    }
    // The Corpse mod packs the additional inventory densely. Move the frozen price, never reappraise.
    static void compact(Lot l){
        if(!l.policy.contains("terms"))return;
        var t=terms(l);
        var map=new LinkedHashMap<Integer,Assay>();
        int[] translated=new int[l.size()];
        int skipped=0;
        for(int i=0;i<translated.length;i++){
            boolean empty=l.item(i).isEmpty();
            translated[i]=empty?-1:i-skipped;
            if(i>=41&&empty)skipped++;
        }
        var handles=new LinkedHashMap<Integer,Integer>();
        t.rows().forEach((slot,price)->{
            int parent=Pockets.root(slot);
            if(parent>=translated.length)throw new IllegalStateException("Unknown sealed slot");
            int dest=translated[parent];
            if(dest>=0&&!l.stock(slot).isEmpty()){
                map.put(Pockets.rebase(slot,dest),price);handles.put(slot,Pockets.rebase(slot,dest));
            }
        });
        TicketRows.compact(l,handles);
        if(skipped>0||map.size()!=t.rows().size())freeze(l,t.withRows(map));
    }
    static void validate(Lot l) {
        if(phase(l)<0||phase(l)>VAULT_PENDING)throw new IllegalStateException("Unknown route");
        if(!active(l)&&!sale(l)&&phase(l)!=VAULT_PENDING)return;
        var t=terms(l);
        if(active(l)&&((hauled(l)&&!l.policy.hasUUID("holder"))||hauled(l)&&holder(l,l.owner)||until(l)<=0||
                Satchel.roots(l,t).size()!=l.policy.getInt("sealed")||spent(l)<0||spent(l)>t.cap()||
                !t.affordable(t.cap())&&!Satchel.canPack(l,t)))
            throw new IllegalStateException("Invalid carrier or budget");
        if(Satchel.fixed(l))Satchel.check(l,t);
        if(sale(l)&&t.rows().isEmpty()&&!l.empty())throw new IllegalStateException("No goods on shelf");
        t.rows().forEach((i,q)->{
            if(l.stock(i).isEmpty()||!q.icon().equals(Service.icon(l.stock(i))))throw new IllegalStateException("Invalid route stock");
        });
    }
}
