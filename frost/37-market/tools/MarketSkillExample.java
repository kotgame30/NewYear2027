package example.skills;

import fw.market.MarketEvents;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * Example adapter for a server that has FrostMarket. No mod entry point.
 * Call bind once, after the market starts (e.g. ServerStartedEvent at LOWEST).
 * The owning mod supplies the save file and an implementation of Journal.
 */
public final class MarketSkillExample {
    public static final String SKILL = "example:quartermaster";

    public interface Journal {
        boolean learned(UUID actor, String skill);
        long lastSequence();

        /**
         * In one durable transaction, deduplicate fact.id(), record any skill
         * use and advance lastSequence to fact.sequence(). Store this per world.
         * Do not change money or items here. Return false to retry from the
         * same cursor on the next drain, including after a restart.
         */
        boolean commit(MarketEvents.Fact fact, int coinsSavedByThisSkill);
    }

    private MarketSkillExample() {}

    public static void bind(MinecraftServer server, Journal journal) {
        // There is one Conditions provider for the server. In a real pack
        // merge this method into the existing permission and skill provider.
        MarketEvents.rules(server, new MarketEvents.Conditions() {
            @Override
            public MarketEvents.Benefit benefit(UUID actor, MarketEvents.Terms terms) {
                // A pure query, also called while displaying a quote.
                // Example only. The market enforces the minimum for the lot.
                int off = terms.source().equals("foma") && journal.learned(actor, SKILL) ? 1 : 0;
                return new MarketEvents.Benefit(SKILL, off);
            }
        });
        // The callback is a wakeup. Drain in order in case an earlier
        // transaction was committed while the consumer was offline.
        MarketEvents.listen(server, "example:skills", event -> drain(server, journal));
        drain(server, journal);
    }

    /** Also call periodically on the server thread to catch up a backlog. */
    public static void drain(MinecraftServer server, Journal journal) {
        for (var fact : MarketEvents.since(server, journal.lastSequence(), 64)) {
            boolean sale = fact.name().equals("frostmarket:purchase")
                        || fact.name().equals("frostmarket:delivered");
            int saved = 0;
            if (sale && fact.result().equals("sink")) {
                // fact.price() is final. fact.discount() may include bargaining.
                // A preorder hold is not a purchase. Delivery has its own id.
                var price = MarketEvents.pricing(server, fact.id());
                if (price.isPresent() && SKILL.equals(price.get().skill())) {
                    saved = price.get().skillSavings();
                }
            }
            if (!journal.commit(fact, saved)) break;
        }
    }
}
