package frostdeath;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** One transient strap binding per revision, never an item or a key to another player's receipt. */
final class StrapIndex {
    record Ref(UUID lot,int revision){}
    record Open(UUID token,List<Ref> order){}
    private final Map<UUID,Open> screens=new HashMap<>();
    private final Shipping road;
    StrapIndex(Shipping road){this.road=road;}
    void clear(UUID who){screens.remove(who);}
    void sync(ServerPlayer p,List<Lot> lots,boolean pulse){
        UUID who=p.getUUID();
        var last=screens.get(who);
        if(lots.isEmpty()){
            if(screens.remove(who)!=null)Wire.send(p,new Wire.Harness(Wire.NONE,List.of()));
            return;
        }
        var keys=lots.stream().limit(3).map(l->new Ref(l.id,l.revision)).toList();
        if(last!=null&&keys.equals(last.order())){
            if(pulse){
                var clocks=lots.stream().limit(3).map(l->ParcelPage.ticks(Dispatch.left(l,road.clock.now()))).toList();
                Wire.send(p,new Wire.Watch(last.token(),clocks));
            }
            return;
        }
        var view=new Open(UUID.randomUUID(),keys);
        screens.put(who,view);
        var loads=new ArrayList<Wire.Load>();
        for(var l:lots.stream().limit(3).toList()){
            var byKind=new LinkedHashMap<Assay,Integer>();
            // A raid lot already contains the withdrawn stock. PvP lots may also
            // hold a private pledge, so only expose their signed cargo quantities.
            if(Dispatch.raid(l)){
                Dispatch.terms(l).rows().forEach((k,q)->{
                    var stack=l.stock(k);
                    if(!stack.isEmpty())byKind.merge(q,stack.getCount(),Math::addExact);
                });
            }else if(Satchel.fixed(l)){
                var goods=Satchel.cargo(l);
                Dispatch.terms(l).rows().forEach((k,q)->{
                    int n=goods.getOrDefault(TicketRows.id(l,k),0);
                    if(n>0)byKind.merge(q,n,Math::addExact);
                });
            }
            var icons=byKind.entrySet().stream().limit(8).map(e->
                new Wire.Unit(e.getKey().displayIcon(),e.getKey().name(),e.getValue())).toList();
            loads.add(new Wire.Load(ParcelPage.ticks(Dispatch.left(l,road.clock.now())),byKind.size(),icons));
        }
        Wire.send(p,new Wire.Harness(view.token(),loads));
    }
    void open(ServerPlayer p,Wire.Intent r){
        if(!Campaign.present(p))return;
        var m=screens.get(p.getUUID());
        if(m==null||!r.page().equals(m.token())||!r.basket().isEmpty()||r.amount()!=0||r.row()<0||r.row()>=m.order().size())return;
        var ref=m.order().get(r.row());var l=road.store.get(ref.lot());
        if(l==null||l.revision!=ref.revision()||!Dispatch.sameCourier(l,p.getUUID()))return;
        if(Dispatch.pending(l))road.game.close(p,"Сначала дождись ответа кассы.");
        else if(road.here(p))road.show(p,l,"");
        else road.offer(p,l);
    }
}
