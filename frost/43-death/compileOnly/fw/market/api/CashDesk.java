package fw.market.api;

import java.util.List;
import java.util.UUID;

/**
 * Linkage declarations used only by the FrostDeath compiler.
 * This intentionally has no provider, data store, pricing or payment code.
 * The actual service, when installed, belongs to FrostMarket.
 */
public interface CashDesk {
    int API = 1;
    enum Action { SELL, MIXED, REDEEM, BUY, WORK }
    enum Proof { ACCEPTED, REJECTED, PENDING, ABSENT, HELD, CONFLICT }

    record Product(String key, String grade, int points, int portion, int wear, boolean supply) {}
    record Price(int sell, int redeem, int publicCost, int sellPortions) {}
    record Line(int row, int family, Product product, int count, Price price) {}
    record Ticket(UUID operation, UUID actor, Action action, int debit, int credit, int work,
                  String site, UUID lot, int revision, List<Line> lines, String tariff,
                  int contribution, String clock, long limitTicks, int workSeconds, UUID reservation) {}

    static CashDesk find(Object server) {
        throw new UnsupportedOperationException("Compile-only CashDesk signatures must not be installed");
    }

    int version();
    String tariff();
    Price quote(Product product);
    Proof transact(Ticket ticket);
    Proof status(Ticket ticket);
    Proof finish(Ticket ticket);
    Proof cancel(Ticket ticket);
    Proof deadline(Ticket ticket);
    boolean ready(UUID actor);
    void granted(UUID actor);
    int available(UUID actor);
}
