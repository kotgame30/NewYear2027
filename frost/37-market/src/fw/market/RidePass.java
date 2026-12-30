package fw.market;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Consent belongs to the current rider, seat and leg. It is never saved or inherited. */
final class RidePass {
    private final Foma f;
    private final Map<UUID,Integer> seats=new HashMap<>();
    private long asked;
    private long answerBy;
    RidePass(Foma f){this.f=f;}
    void seated(){answerBy=Ledger.now()+140;}
    long answerBy(){return answerBy;}
    boolean deciding(Gelik car){return Ledger.now()<answerBy&&unready(car);}
    void request(ServerPlayer p,Gelik car,int slot){
        if(slot<1||slot>3||p.getVehicle()!=car||car!=Gelik.cabin(f)||car.seat(p)!=slot||f.inTransit())return;
        // The same physical click can arrive twice. Accepting a leg is not a toggle.
        if(seats.containsKey(p.getUUID()))return;
        if(!Journey.accepting()||!f.rideOffered()||!Market.ready(p)||f.dispute.banned(p)||
            f.dispute.down||f.life.restricted(p)||p.isSleeping())return;
        if(seats.isEmpty())asked=Ledger.now();
        seats.put(p.getUUID(),slot);
        f.rideState(slot,true);
        f.routine.notice(p);
        f.voice.joined(f,p);
    }
    void forget(Entity e){
        Integer slot=seats.remove(e.getUUID());
        if(slot!=null)f.rideState(slot,false);
    }
    private boolean accepted(Entity rider,Gelik car){
        return rider instanceof ServerPlayer p&&Market.active(p)&&!f.dispute.banned(p)&&
            car.seat(p)>0&&seats.getOrDefault(p.getUUID(),-1)==car.seat(p);
    }
    boolean unready(Gelik car){
        return car.getPassengers().stream().anyMatch(r->!accepted(r,car));
    }
    void unloadOthers(){
        var car=Gelik.cabin(f);
        if(car!=null)for(var rider:List.copyOf(car.getPassengers()))
            if(!accepted(rider,car))rider.stopRiding();
    }
    boolean booked(){return !seats.isEmpty();}
    boolean waiting(){return booked()&&Ledger.now()-asked>=40;}
    void clear(){
        for(int i:seats.values())f.rideState(i,false);
        seats.clear();answerBy=0;
    }
}
