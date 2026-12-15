package groundwork;

import java.util.List;
import java.util.UUID;

/** One opening. The server calls step exactly once per active survival tick. */
final class SignalRound {
    static final int TIME = 18 * 20, SOLO = 4 * 20, PAIR = 2 * 20;
    static final int CENTRE = 2, INNER = 4, OUTER = 8, HEIGHT = 3;
    enum Zone { CENTRE, RING, OUTSIDE }
    enum Result { WAIT, SOLO, PAIR, TIMEOUT }
    record Candidate(UUID id, Zone zone) {}

    static Zone zone(double horizontalSquared, double dy) {
        if (Math.abs(dy) > HEIGHT) return Zone.OUTSIDE;
        if (horizontalSquared <= CENTRE * CENTRE) return Zone.CENTRE;
        if (horizontalSquared >= INNER * INNER && horizontalSquared <= OUTER * OUTER) return Zone.RING;
        return Zone.OUTSIDE;
    }

    private UUID caller, answer;
    private int solo, pair, left = TIME;
    private boolean done;
    UUID caller() { return caller; }
    UUID answer() { return answer; }
    int solo() { return solo; }
    int pair() { return pair; }
    int left() { return left; }

    // Occupied places cannot be stolen just by entering the zone. UUID settles same-tick ties.
    private static UUID seat(List<Candidate> players, Zone zone, UUID owner) {
        UUID first = null;
        for (Candidate p : players) {
            if (p.zone != zone) continue;
            if (p.id.equals(owner)) return owner;
            if (first == null || p.id.compareTo(first) < 0) first = p.id;
        }
        return first;
    }

    Result step(List<Candidate> crouching) {
        if (done) throw new IllegalStateException("Signal already resolved");
        UUID next = seat(crouching, Zone.CENTRE, caller);
        UUID other = seat(crouching, Zone.RING, answer);
        if (next == null || !next.equals(caller)) {
            solo = 0;
            pair = 0;
        }
        if (other == null || !other.equals(answer)) pair = 0;
        caller = next;
        answer = other;
        if (caller != null) {
            solo++;
            if (answer != null) pair++;
        }
        // A late or intermittent answer must never keep the caller from finishing alone.
        left--;
        Result result = pair >= PAIR ? Result.PAIR : solo >= SOLO ? Result.SOLO :
            left == 0 ? Result.TIMEOUT : Result.WAIT;
        done = result != Result.WAIT;
        return result;
    }
}
