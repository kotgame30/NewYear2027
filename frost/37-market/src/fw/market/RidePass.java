package fw.market;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Consent belongs to one uninterrupted ride, not to the car or account.
 * Through riders keep their own belts at intermediate stops. Nothing survives
 * leaving the seat, a disconnect, an aborted run or a server restart. */
final class RidePass {
    private final Foma f;
    private record Belt(int slot,int end){}
    private final Map<UUID,Belt> seats=new HashMap<>();
    private long asked;
    private long answerBy;
    RidePass(Foma f){this.f=f;}
    static final int THINK=220;
    void seated(){answerBy=Ledger.now()+(Journey.linked()?THINK:140);}
    long answerBy(){return answerBy;}
    boolean deciding(Gelik car){return Ledger.now()<answerBy&&unready(car);}
    void request(ServerPlayer p,Gelik car,int slot){request(p,car,slot,-1,-1);}
    void request(ServerPlayer p,Gelik car,int slot,int from,int end){
        if(slot<1||slot>3||p.getVehicle()!=car||car!=Gelik.cabin(f)||car.seat(p)!=slot||f.inTransit())return;
        // The same physical click can arrive twice. Accepting a leg is not a toggle.
        if(seats.containsKey(p.getUUID()))return;
        if(!Journey.accepting()||!f.rideOffered()||!Market.ready(p)||f.dispute.banned(p)||
            f.dispute.down||Life.restricted(p)||Journey.linked()&&!Dispatch.permitted(p)||p.isSleeping())return;
        if(Journey.linked()){
            if(end<0){from=Journey.origin();end=Journey.nextBay();}
            if(!Journey.choose(f,from,end))return;
        }else if(end>=0)return;
        if(seats.isEmpty())asked=Ledger.now();
        seats.put(p.getUUID(),new Belt(slot,end));
        f.ticket(slot,end);
        f.rideState(slot,true);
        f.routine.notice(p);
        f.voice.joined(f,p);
    }
    private void release(Belt belt){
        f.rideState(belt.slot,false);
        f.ticket(belt.slot,-1);
    }
    void forget(Entity e){
        Belt b=seats.remove(e.getUUID());
        if(b!=null)release(b);
    }
    private boolean accepted(Entity rider,Gelik car){
        Belt b=seats.get(rider.getUUID());
        return b!=null&&rider instanceof ServerPlayer p&&Market.active(p)&&!f.dispute.banned(p)&&
            p.getVehicle()==car&&car.seat(p)==b.slot;
    }
    boolean unready(Gelik car){
        return car.getPassengers().stream().anyMatch(r->!accepted(r,car));
    }
    // Only after a full stop, an actual call and time to get out. Never
    // dislodge a through traveller or someone still choosing a destination.
    void makeRoom(Gelik car){
        if(deciding(car))return;
        for(var rider:List.copyOf(car.getPassengers()))
            if(car.seat(rider)>0&&!accepted(rider,car)){car.disembark(rider);return;}
    }
    void unloadOthers(){
        var car=Gelik.cabin(f);
        if(car!=null)for(var rider:List.copyOf(car.getPassengers()))
            if(!accepted(rider,car))car.disembark(rider);
    }
    boolean booked(){return !seats.isEmpty();}
    boolean waiting(){return booked()&&Ledger.now()-asked>=40;}
    int farthest(int start){
        int goal=start;
        for(var b:seats.values())if(b.end>=0&&Math.abs(b.end-start)>Math.abs(goal-start))goal=b.end;
        return goal;
    }
    void arrived(int at){
        for(var it=seats.values().iterator();it.hasNext();){
            var b=it.next();
            if(b.end==at||b.end<0){release(b);it.remove();}
        }
        // Time to step out, share the boarding platform and board the next leg.
        asked=Ledger.now()+95;
        answerBy=Ledger.now()+THINK;
    }
    void clear(){
        for(var b:seats.values())release(b);
        seats.clear();answerBy=0;
    }
}
