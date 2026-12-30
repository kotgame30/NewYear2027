package fw.season;

import fw.market.MarketEvents;
import java.util.List;
import net.minecraft.server.MinecraftServer;

/** Optional API 1 consumer. Never installs Conditions or writes the shop's ledger. */
final class MarketTap {
    private MarketTap() {}
    static void bind(MinecraftServer server,Runnable wake) {
        MarketEvents.listen(server,"frostseason:receipts",ignored -> wake.run());
    }
    static List<Season.Receipt> page(MinecraftServer server,long cursor) {
        return MarketEvents.since(server,cursor,64).stream().map(f -> {
            boolean ok=f.version()==1 && f.count()>0 && f.price()>0 && "sink".equals(f.result()) &&
                ("frostmarket:purchase".equals(f.name()) || "frostmarket:delivered".equals(f.name()));
            return new Season.Receipt(f.id(),f.actor(),ok?Season.Source.MARKET:null,f.sequence());
        }).toList();
    }
}
