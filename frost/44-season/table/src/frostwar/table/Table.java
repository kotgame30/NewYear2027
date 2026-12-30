package frostwar.table;

import java.security.SecureRandom;
import java.util.*;

/** One table on the server thread. The host owns the world, connections, and return journal.
 * Frames are unicast. Never send this object or the full roster of frames to a client. */
public final class Table {
    public enum Game { MAFIA, SHELTER }
    public enum State { PLAY, WAITING, RESULTS, RETURN, ABORT }
    public record Guest(UUID id, String name) {
        public Guest {
            Objects.requireNonNull(id);
            if (name == null || name.isBlank() || name.length() > 32 ||
                !name.matches("[\\p{L}\\p{N}_-]+")) throw new IllegalArgumentException("profile name");
        }
    }
    public record Frame(UUID token, int phase, int revision, int secondsLeft,
                        State state, int reconnectLeft, Round.View view) {}
    private static final SecureRandom RNG = new SecureRandom();
    private final UUID token = UUID.randomUUID();
    private final Map<UUID,Integer> seats = new HashMap<>();
    private final Round round;
    private State state = State.PLAY;
    private int phase, ticks, grace = 90 * 20;
    private final int[] revisions = new int[6];
    private boolean returnSent;
    // Keep an immutable view for every other seat until the following server tick.
    // The host sends the new record only on its normal clock sync, just like a tally.
    private String[] duringClicks;

    public Table(Game game, List<Guest> guests) { this(game, guests, RNG.nextLong()); }

    Table(Game game, List<Guest> guests, long seed) {
        var list = List.copyOf(guests);
        if (list.size() != 6) throw new IllegalArgumentException("six seats");
        var names = new ArrayList<String>();
        var seen = new HashSet<String>();
        for (Guest g : list) {
            if (seats.put(g.id(),names.size()) != null || !seen.add(g.name().toLowerCase(Locale.ROOT)))
                throw new IllegalArgumentException("duplicate seat");
            names.add(g.name());
        }
        round = switch (game) {
            case MAFIA -> new Mafia(names, seed);
            case SHELTER -> new Shelter(names, seed);
        };
        ticks = round.seconds() * 20;
    }
    public State state() { return state; }
    public boolean returning() { return state == State.RETURN || state == State.ABORT; }

    /** Empty for observers, foreign or already returned players. */
    public Optional<Frame> frame(UUID authenticated) {
        Integer seat = seats.get(authenticated);
        if (seat == null || returning()) return Optional.empty();
        var v = round.view(seat);
        if (duringClicks != null && !v.log().equals(duringClicks[seat]))
            v = new Round.View(v.heading(), v.publicText(), v.privateText(), v.options(), duringClicks[seat]);
        if (state == State.WAITING)
            v = new Round.View(v.heading(), v.publicText(), v.privateText(), List.of(), v.log());
        return Optional.of(new Frame(token,phase,revisions[seat],(ticks+19)/20,state,
            state == State.WAITING ? (grace+19)/20 : 0,v));
    }

    /** Use server connection UUID. The other three parameters echo the signed-in player's last frame.
     * Revision is private to the sender so that a click cannot disclose another participant's action. */
    public boolean choose(UUID authenticated, UUID session, int expectedPhase, int expectedRevision, String key) {
        Integer seat = seats.get(authenticated);
        if (seat == null || state != State.PLAY || !token.equals(session) || expectedPhase != phase ||
                revisions[seat] != expectedRevision || key == null || key.length() > 32) return false;
        var before = round.view(seat);
        if (before.options().stream().noneMatch(o -> o.key().equals(key))) return false;
        if (!round.choose(seat, key)) return false;
        String log = round.view(seat).log();
        if (!before.log().equals(log)) {
            if (duringClicks == null) {
                duringClicks = new String[6];
                Arrays.fill(duringClicks, before.log());
            }
            duringClicks[seat] = log;
        }
        revisions[seat]++;
        return true;
    }

    /** Exactly once per server tick even if game time is frozen. Pass connected participants inside the lodge. */
    public void tick(Set<UUID> present) {
        duringClicks = null;
        if (returning()) return;
        if (state == State.RESULTS) {
            if (--ticks == 0) state = State.RETURN;
            return;
        }
        if (!present.containsAll(seats.keySet())) {
            if (state != State.WAITING) {
                state = State.WAITING;
                for (int i=0; i<6; i++) revisions[i]++;
            }
            if (--grace == 0) abort();
            return;
        }
        state = State.PLAY;
        if (--ticks > 0) return;
        round.advance();
        phase++;
        Arrays.fill(revisions, 0);
        if (round.finished()) {
            state = State.RESULTS;
            ticks = 20 * 20;
        } else ticks = 20 * round.seconds();
    }

    public void abort() { if (!returning()) state = State.ABORT; }
    /** One notification, not a commit. Keep a pending return in the host until the existing
     * per-player restore journal has acknowledged all returns, including offline players. */
    public boolean takeReturn() {
        if (!returning() || returnSent) return false;
        returnSent = true;
        return true;
    }
}
