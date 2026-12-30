package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import static frostdeath.Contraband.*;

/** Write-ahead intent inside the source record. No player inventory or second merchandise list here. */
record Invoice(Ticket ticket,String alias,int points,Map<Integer,Integer> items,Map<Integer,Integer> sold,boolean restore,
               CompoundTag request) {
    Invoice(Ticket ticket,String alias,int points,Map<Integer,Integer> items,Map<Integer,Integer> sold,boolean restore) {
        this(ticket,alias,points,items,sold,restore,new CompoundTag());
    }
    Invoice withOrder(Order order,Preview price){
        var intent=new CompoundTag();
        intent.putInt("version",order.version());intent.putInt("contribution",order.contribution());
        intent.put("basket",Dispatch.quantities(order.items()));
        intent.put("receive",Dispatch.quantities(price.receive()));
        intent.put("sold",Dispatch.quantities(price.sold()));
        intent.put("remaining",Dispatch.quantities(price.owner()));
        return new Invoice(ticket,alias,points,items,sold,restore,intent);
    }
    Invoice relocated(Map<Integer,Integer> physical){
        if(!sold.isEmpty())throw new IllegalStateException("Reservation must belong to a buyer");
        return new Invoice(ticket,alias,points,physical,Map.of(),restore,request);
    }
    static boolean same(CompoundTag row,Order order){
        var intent=row.getCompound("request");
        return !intent.isEmpty()&&row.getString("action").equals(order.action().name())&&
            intent.getInt("version")==order.version()&&intent.getInt("contribution")==order.contribution()&&
            Dispatch.quantities(intent.getList("basket",Tag.TAG_COMPOUND)).equals(order.items());
    }
    static Receipt receipt(CompoundTag row,UUID lot,boolean collectible){
        return receipt(row,lot,collectible,result(row));
    }
    static Receipt receipt(CompoundTag row,UUID lot,boolean collectible,Result r){
        var intent=row.getCompound("request");
        return new Receipt(r,lot,Action.valueOf(row.getString("action")),intent.getInt("version"),!intent.isEmpty(),
            r.committed()?Dispatch.quantities(intent.getList("receive",Tag.TAG_COMPOUND)):Map.of(),
            r.committed()?Dispatch.quantities(intent.getList("sold",Tag.TAG_COMPOUND)):Map.of(),
            r.committed()?Dispatch.quantities(intent.getList("remaining",Tag.TAG_COMPOUND)):Map.of(),collectible);
    }
    CompoundTag tag(){
        var v=new CompoundTag();
        v.putUUID("operation",ticket.operation());v.putUUID("actor",ticket.actor());v.putString("action",ticket.action().name());
        v.putString("alias",alias);v.putString("site",ticket.site());v.putInt("points",points);
        v.putInt("debit",ticket.debit());v.putInt("credit",ticket.credit());v.putInt("work",ticket.work());
        v.put("receive",Dispatch.quantities(items));v.put("sold",Dispatch.quantities(sold));v.putBoolean("restore",restore);
        if(!request.isEmpty())v.put("request",request.copy());
        return v;
    }
    static Invoice read(CompoundTag v){
        var ticket=new Ticket(v.getUUID("operation"),v.getUUID("actor"),Action.valueOf(v.getString("action")),
            v.getInt("debit"),v.getInt("credit"),v.getInt("work"),v.getString("site"));
        return new Invoice(ticket,v.getString("alias"),v.getInt("points"),
            Dispatch.quantities(v.getList("receive",Tag.TAG_COMPOUND)),
            Dispatch.quantities(v.getList("sold",Tag.TAG_COMPOUND)),v.getBoolean("restore"),v.getCompound("request").copy());
    }
    boolean billable(){return ticket.credit()!=0||ticket.debit()!=0||ticket.work()!=0;}
    Map<Integer,Integer> debit(){
        var both=new LinkedHashMap<>(items);
        sold.forEach((s,n)->both.merge(s,n,Math::addExact));
        return both;
    }
    Result record(Lot lot,State status,String note,UUID parcel){
        lot.policy.remove("pending");
        var list=lot.policy.getList("operations",Tag.TAG_COMPOUND);
        var row=tag();
        row.putString("state",status.name());row.putString("note",note);
        if(parcel!=null)row.putUUID("right",parcel);
        list.add(row);lot.policy.put("operations",list);
        return result(row);
    }
    static Result result(CompoundTag row){
        boolean waiting=!row.contains("state");
        var state=waiting?State.WAITING:State.valueOf(row.getString("state"));
        boolean completed=state==State.OK||state==State.HELD;
        return new Result(state,waiting?"Сверяем квитанцию. Повторно платить не нужно.":row.getString("note"),
            row.getUUID("operation"),row.hasUUID("right")?row.getUUID("right"):null,completed?row.getInt("points"):0,
            completed?row.getInt("debit"):0,completed?row.getInt("credit"):0,completed?row.getInt("work"):0);
    }
    static CompoundTag find(Lot lot,UUID operation){
        var p=lot.policy;
        if(p.contains("pending")&&operation.equals(p.getCompound("pending").getUUID("operation")))return p.getCompound("pending");
        var entries=p.getList("operations",Tag.TAG_COMPOUND);
        for(int i=entries.size()-1;i>=0;i--){
            var v=entries.getCompound(i);
            if(operation.equals(v.getUUID("operation")))return v;
        }
        return null;
    }
}
