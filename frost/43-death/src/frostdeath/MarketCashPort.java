package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import fw.market.api.CashDesk;

/** This is the only class with a compileOnly dependency on FrostMarket API 1. */
final class MarketCashPort implements CashPort {
    private final CashDesk desk;
    private MarketCashPort(CashDesk desk){this.desk=desk;}
    static CashPort find(MinecraftServer server){
        CashDesk cash=CashDesk.find(server);
        return cash!=null&&cash.version()==CashDesk.API?new MarketCashPort(cash):null;
    }
    public String tariff(){return desk.tariff();}
    public Contraband.Price quote(Contraband.Product p){
        var price=desk.quote(new CashDesk.Product(p.key(),p.grade(),p.points(),p.portion(),p.wear(),p.supply()));
        return price==null?null:new Contraband.Price(price.sell(),price.redeem(),price.publicCost(),price.sellPortions());
    }
    private static CashDesk.Ticket ticket(Invoice invoice){
        var t=invoice.ticket();
        var seal=invoice.request().getCompound("cash28");
        var rows=new ArrayList<CashDesk.Line>();
        for(var entry:seal.getList("lines",Tag.TAG_COMPOUND)){
            var line=(CompoundTag)entry;
            var product=new CashDesk.Product(line.getString("key"),line.getString("grade"),line.getInt("points"),
                line.getInt("portion"),line.getInt("wear"),line.getBoolean("supply"));
            var price=new CashDesk.Price(line.getInt("sell"),line.getInt("redeem"),line.getInt("public"),line.getInt("packs"));
            rows.add(new CashDesk.Line(line.getInt("row"),line.getInt("family"),product,line.getInt("count"),price));
        }
        return new CashDesk.Ticket(t.operation(),t.actor(),CashDesk.Action.valueOf(t.action().name()),t.debit(),t.credit(),
            t.work(),t.site(),seal.getUUID("lot"),seal.getInt("revision"),rows,seal.getString("tariff"),
            invoice.request().getInt("contribution"),seal.getString("clock"),seal.getLong("limit"),
            seal.getInt("seconds"),seal.getUUID("reservation"));
    }
    public Reply call(Invoice invoice,Step step){
        CashDesk.Ticket t=ticket(invoice);
        var r=switch(step){
            case START->desk.transact(t);
            case CHECK->desk.status(t);
            case FINISH->desk.finish(t);
            case CANCEL->desk.cancel(t);
            case DEADLINE->desk.deadline(t);
        };
        return r==null?Reply.PENDING:Reply.valueOf(r.name());
    }
    public boolean ready(UUID actor){return desk.ready(actor);}
    public void granted(UUID actor){desk.granted(actor);}
    public int available(UUID actor){return desk.available(actor);}
}
