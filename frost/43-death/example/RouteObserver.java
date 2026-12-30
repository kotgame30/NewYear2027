package example;

import frostdeath.TrailEvents;
import java.util.UUID;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;

/** Optional server-side observation only. The caller implements local persistence.
 * No game rules, point amounts, rewards or money transitions are defined here.
 */
public final class RouteObserver implements Consumer<TrailEvents.Fact> {
    public enum Success { DELIVERY, RAID_DELIVERY, SHIFT }
    public record Receipt(UUID event,UUID operation,UUID cargo,UUID actor,Success type){}
    @FunctionalInterface
    public interface Ledger {
        /** Store this event and update the local projection together, keyed by event.
         * A duplicate must do nothing. Never synchronously call back into the trade.
         */
        void acceptOnce(Receipt record);
    }
    private final Ledger store;
    public RouteObserver(Ledger store){this.store=Objects.requireNonNull(store);}

    /** Invoke after server startup if FrostDeath is active. Close before the world stops. */
    public AutoCloseable start(MinecraftServer server){
        return TrailEvents.subscribe(server,this,true);
    }

    @Override public void accept(TrailEvents.Fact f){
        if(f.version()!=TrailEvents.API||!"accepted".equals(f.result()))return;
        var kind=switch(f.name()){
            case "cargo.delivered" -> Success.DELIVERY;
            case "raid.delivered" -> Success.RAID_DELIVERY;
            case "work.finished" -> Success.SHIFT;
            default -> null;
        };
        if(kind!=null)store.acceptOnce(new Receipt(f.id(),f.operation(),f.source(),f.actor(),kind));
    }
}
