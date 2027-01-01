package fw.market.api;

import java.util.*;

/**
 * Optional JVM boundary for a trusted logical server plugin. Compile only.
 * Never load this class from common/client registration in an optional adapter.
 * All quantities are whole coins/items. No UI strings or player NBT.
 */
public interface CashDesk {
    int API = 1;

    /** Returns null during startup, after stop or off the server thread. */
    static CashDesk find(Object server) {
        try {
            return (CashDesk)Class.forName("fw.market.MarketCash").getMethod("find",Object.class).invoke(null,server);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    int version();
    String tariff();
    enum Action { SELL, MIXED, REDEEM, BUY, WORK }
    enum Proof { ACCEPTED, REJECTED, PENDING, ABSENT, HELD, CONFLICT }

    record Product(String key, String grade, int points, int portion, int wear, boolean supply) {}
    record Price(int sell, int redeem, int publicCost, int sellPortions) {}
    /** Family and row are opaque lot-local identifiers. Sale rows = ONLY units sold. */
    record Line(int row, int family, Product product, int count, Price price) {}
    /** The final field binds a private reservation including non-monetary lines.
     * Use a server-generated, persistent random UUID. Never send the private basket. */
    record Ticket(UUID operation, UUID actor, Action action, int debit, int credit, int work, String site,
                  UUID lot, int revision, List<Line> lines, String tariff, int contribution, String clock,
                  long limitTicks, int workSeconds, UUID reservation) {
        public Ticket {
            lines = lines.stream().sorted(Comparator.comparingInt(Line::row)).toList();
        }
    }

    /** null means no price. A sell of zero still permits an explicitly priced return. */
    Price quote(Product product);
    Proof transact(Ticket ticket);
    Proof status(Ticket ticket);
    Proof finish(Ticket ticket);
    Proof cancel(Ticket ticket);
    Proof deadline(Ticket ticket);

    /** Check immediately before granting, after money has settled on this server thread. */
    boolean ready(UUID actor);
    /** Re-check inventory room. Grant and persist on the same thread before returning. */
    void granted(UUID actor);
    int available(UUID actor);
    int held(UUID actor);
}
