package frostdeath;

import java.util.*;
import net.minecraft.server.MinecraftServer;
import static frostdeath.Contraband.*;

/** Physical service independent of its future actor and of the optional till. */
final class Reception implements Partner {
    final Shipping road;
    private Site point;
    Reception(Shipping road,Site site){this.road=road;point=site;}
    void move(Site to){
        if(!point.key().equals(to.key()))throw new IllegalArgumentException("Different logical site");
        point=to;road.site=to;
    }
    public Site site(){return point;}
    public boolean available(MinecraftServer s){
        return !road.move.blocked()&&s==road.game.server&&road.enabled&&s.isSameThread()&&road.store.ready();
    }
    public Price quote(Product product){
        var link=CashPort.get(road.game.server);
        return link==null?null:link.quote(product);
    }
    String tariff(){
        var link=CashPort.get(road.game.server);
        try{return link==null?"":Objects.requireNonNullElse(link.tariff(),"");}
        catch(RuntimeException|LinkageError ex){return "";}
    }
    boolean openFor(UUID who,String service){
        return !tariff().isBlank()&&TrailEvents.offer(road,who,service);
    }
    /** The seven public fields are a lookup, never settlement authority. Fetch the signed
     * per-operation conditions directly from the durable lot. No inferred value from a total. */
    private Proof resolve(Ticket ticket,CashPort.Step step){
        var server=road.game.server;
        if(!server.isSameThread()||!point.key().equals(ticket.site()))return Proof.PENDING;
        var l=road.desk.reserved(ticket.operation());
        if(l==null||!Dispatch.pending(l))return Proof.PENDING;
        var invoice=Invoice.read(l.policy.getCompound("pending"));
        if(!invoice.ticket().equals(ticket))return Proof.PENDING;
        var seal=invoice.request().getCompound("cash28");
        if(!seal.hasUUID("lot")||!seal.getUUID("lot").equals(l.id)||!seal.hasUUID("reservation")||
            seal.getInt("revision")!=invoice.request().getInt("version"))return Proof.PENDING;
        var link=CashPort.get(server);
        if(link==null)return Proof.PENDING;
        var job=l.policy.getCompound("job28");
        if(job.getBoolean("done"))step=CashPort.Step.FINISH;
        else if(job.getBoolean("cancel"))step=CashPort.Step.CANCEL;
        CashPort.Reply reply;
        try{reply=link.call(invoice,step);}
        catch(LinkageError|RuntimeException failed){return Proof.PENDING;}
        if(reply==CashPort.Reply.HELD&&ticket.work()>0){
            road.workshop.held(l,invoice);
            return Proof.PENDING;
        }
        if(reply==CashPort.Reply.CONFLICT)road.workshop.conflict(l);
        return switch(reply){
            case ACCEPTED->Proof.ACCEPTED;
            case ABSENT->Proof.ABSENT;
            case REJECTED->Proof.REJECTED;
            default->Proof.PENDING;
        };
    }
    public Proof transact(Ticket ticket){return resolve(ticket,CashPort.Step.START);}
    public Proof status(Ticket ticket){return resolve(ticket,CashPort.Step.CHECK);}
    public Proof deadline(Ticket ticket){return resolve(ticket,CashPort.Step.DEADLINE);}
}
