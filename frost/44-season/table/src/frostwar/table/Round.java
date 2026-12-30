package frostwar.table;

import java.util.List;

/** Server thread only. Seat ids 0..5 assigned by the trusted host.
 * No game data is sent except the returned, personalised View.
 * Strings are plain text. The client must never supply a player name, seat id or phase.
 * Night/voting and other private actions do not advance the public clock. */
public interface Round {
    record Option(String key, String label) {}
    record View(String heading, String publicText, String privateText, List<Option> options, String log) {
        public View(String heading, String publicText, String privateText, List<Option> options) {
            this(heading, publicText, privateText, options, "");
        }
        public View { options = List.copyOf(options); }
    }

    /** All seats must see identical publicText, with no pending private actions. */
    View view(int seat);
    /** Duration of the current phase in seconds, 0 when finished. */
    int seconds();
    /** Process a single player's choice from their options. Invalid input returns false.
     * Choices may be revised until the deadline unless an action is an irreversible public reveal.
     * Do not change the phase until advance(). */
    boolean choose(int seat, String key);
    /** Server timer expired. Must progress even in the absence of input. No-op after finish. */
    void advance();
    boolean finished();
}
