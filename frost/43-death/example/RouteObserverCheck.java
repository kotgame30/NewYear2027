package example;

import frostdeath.TrailEvents.Fact;
import java.util.HashMap;
import java.util.UUID;

/** Deterministic contract exercise. Map is a test double, not a persistent skill store. */
public final class RouteObserverCheck {
    private static Fact fact(int version,long event,String name,String outcome){
        return new Fact(version,new UUID(0,event),new UUID(0,42),new UUID(0,43),new UUID(0,44),
            name,"pvp","",1,outcome);
    }
    public static void main(String[] args){
        var store=new HashMap<UUID,RouteObserver.Receipt>();
        for(int pass=0;pass<2;pass++){
            var reader=new RouteObserver(row->store.putIfAbsent(row.event(),row));
            reader.accept(fact(1,1,"cargo.picked","pickup"));
            reader.accept(fact(1,2,"work.stage","final"));
            reader.accept(fact(1,3,"work.finished","held"));
            reader.accept(fact(1,4,"cargo.delivered","accepted"));
            reader.accept(fact(1,4,"cargo.delivered","accepted"));
            reader.accept(fact(1,5,"goods.received","counter"));
            reader.accept(fact(1,6,"work.finished","accepted"));
            reader.accept(fact(1,7,"raid.delivered","accepted"));
            reader.accept(fact(2,8,"cargo.delivered","accepted"));
        }
        if(store.size()!=3||store.values().stream().map(RouteObserver.Receipt::type).distinct().count()!=3)
            throw new AssertionError("incorrect replay");
        System.out.println("OK · three business facts, two subscriptions, one result per id");
    }
}
