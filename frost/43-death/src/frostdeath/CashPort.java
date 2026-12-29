package frostdeath;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import static frostdeath.Contraband.*;

/** No optional classes in the signatures of the core. Re-discover the service after server start. */
interface CashPort {
    enum Step { START, CHECK, FINISH, CANCEL, DEADLINE }
    enum Reply { ACCEPTED, REJECTED, PENDING, ABSENT, HELD, CONFLICT }
    String tariff();
    Price quote(Product product);
    Reply call(Invoice invoice,Step step);
    boolean ready(UUID actor);
    void granted(UUID actor);
    int available(UUID actor);

    static boolean installed(){return ModList.get().isLoaded("frostmarket");}
    static CashPort get(MinecraftServer server){
        if(!server.isSameThread()||!installed())return null;
        try{return MarketCashPort.find(server);}
        catch(LinkageError|RuntimeException ex){return null;}
    }
    static boolean allow(MinecraftServer server,UUID who){
        if(!installed())return true;
        var link=get(server);
        // Old optional releases with no cash API own no generation-based cash journal.
        if(link==null)return !hasApi();
        try{return link.ready(who);}catch(RuntimeException|LinkageError failure){return false;}
    }
    private static boolean hasApi(){
        try{Class.forName("fw.market.api.CashDesk",false,CashPort.class.getClassLoader());return true;}
        catch(ClassNotFoundException e){return false;}
        catch(LinkageError e){return true;}
    }
    static void received(MinecraftServer server,UUID who){
        var link=get(server);
        if(link!=null)try{link.granted(who);}catch(RuntimeException|LinkageError failure){
            // Notification only. The physical transfer has already been persisted. Never reissue.
            System.err.println("[FrostDeath] Unable to refresh the market view.");
        }
    }
}
