package frostbases;

import java.util.ArrayList;
import java.util.List;

/**
 * One tick of lossless, integer FE routing. Pure Java so branched and cyclic topologies can be
 * exercised without starting a game. No storage lives here. Callers commit only the final debits.
 */
final class PowerFlow {
    static final class Point {
        private final List<Point> links = new ArrayList<>(6);
        private Point parent;
        private int seen, pending, debit, stage, remaining;
        private boolean secondary;
        boolean renewable;
        private int[] contact;
        private Point[] adjacent;
        private int[] tentative;

        // Only switchboards need a per-contact ammeter. Positive current leaves the cabinet.
        void meter() {
            contact = new int[6];
            tentative = new int[6];
            adjacent = new Point[6];
        }
        void trace(int side, Point other) { if (adjacent != null) adjacent[side] = other; }
        private void record(Point other, int amount) {
            if (adjacent == null) return;
            for (int i = 0; i < 6; i++) if (other == adjacent[i]) tentative[i] += amount;
        }
        int reading(int side) { return contact == null ? 0 : contact[side]; }
        void tap(int side, int value) { if (contact != null) contact[side] += value; }
        private void settle(boolean commit) {
            if (contact == null) return;
            for (int i = 0; i < 6; i++) {
                if (commit) contact[i] += tentative[i];
                tentative[i] = 0;
            }
        }
        int available, taken, through;
        private int emergency, pendingEmergency;
        int fromCore;

        void clear() { links.clear(); seen = 0; if (adjacent != null) java.util.Arrays.fill(adjacent, null); }
        void join(Point p) { links.add(p); p.links.add(this); }
        List<Point> links() { return links; }
        void reset(int limit, int supply, boolean reserve) {
            if (contact != null) java.util.Arrays.fill(contact, 0);
            remaining = limit;
            secondary = reserve;
            available = supply;
            emergency = pendingEmergency = fromCore = 0;
            seen = pending = debit = stage = taken = through = 0;
        }
    }

    private final Point[] queue, touched;
    private int search, operation, changed, main, reserve, clean, safety;
    private enum Source { GENERATION, STORAGE, CORE }

    PowerFlow(int size) {
        queue = new Point[size];
        touched = new Point[size];
    }
    void begin() { operation = search = main = reserve = clean = safety = 0; }
    void add(Point p) {
        if (p.secondary) reserve += p.available;
        else main += p.available;
        if (p.renewable) clean += p.available;
    }
    // A single cable under a controller. The bank is not a new vertex,
    // a second cable or a route to another network. Its cable limit is shared.
    void offerCore(Point cable,int amount){
        if(amount<=0)return;
        if(cable.emergency!=0)throw new IllegalStateException("duplicate core tap");
        cable.emergency=amount;
        safety+=amount;
    }
    boolean supply() { return main > 0 || reserve > 0; }
    int primary() { return main; }
    int unused(boolean batteries){return main+(batteries?reserve:0);}

    /** Source and destination segments both consume bandwidth. A path is simple by construction.
     * Each pass either fulfils the request, exhausts a source or saturates a segment. */
    private int path(Point start, int want, Source source) {
        if (start.remaining <= 0) return 0;
        int first = 0, end = 1;
        Point nearest = null;
        queue[0] = start;
        start.parent = null;
        start.seen = ++search;
        while (first < end) {
            Point p = queue[first++];
            if(source==Source.CORE){
                if(p.emergency>0)return reservePath(p,want,true);
            }else if (p.secondary == (source==Source.STORAGE) && p.available > 0) {
                if (p.secondary || clean == 0 || p.renewable) return reservePath(p, want,false);
                if (nearest == null) nearest = p;
            }
            for (int i = 0; i < p.links.size(); i++) {
                Point next = p.links.get(i);
                if (next.seen == search || next.remaining <= 0) continue;
                next.parent = p;
                next.seen = search;
                queue[end++] = next;
            }
        }
        return nearest == null ? 0 : reservePath(nearest, want,false);
    }

    private int reservePath(Point p, int want, boolean emergency) {
        int n = Math.min(emergency?p.emergency:p.available, want);
        for (Point t = p; t != null; t = t.parent) n = Math.min(n, t.remaining);
        for (Point t = p; t != null; t = t.parent) {
            if (t.stage != operation) {
                t.stage = operation;
                touched[changed++] = t;
            }
            if (t.parent != null) {
                t.record(t.parent, n);
                t.parent.record(t, -n);
            }
            t.pending += n;
            t.remaining -= n;
        }
        if(emergency){
            p.pendingEmergency+=n;
            p.emergency-=n;
        }else{
            p.debit += n;
            p.available -= n;
        }
        return n;
    }

    /** Real loads may pool sources. Charging never draws from another battery.
     * For indivisible loads a shortfall rolls back the entire tentative path, including rates. */
    int deliver(Point target, int want, boolean allowReserve, boolean exact) {
        return deliver(target,want,allowReserve,exact,false);
    }
    /** Only discrete, safety-related equipment can ask for a core's final reserve. */
    int critical(Point target,int want){
        return deliver(target,want,true,true,true);
    }
    private int deliver(Point target,int want,boolean allowReserve,boolean exact,boolean critical){
        int upper = Math.min(target.remaining, main + (allowReserve ? reserve : 0)+(critical?safety:0));
        if (want <= 0 || upper <= 0 || exact && upper < want) return 0;
        int max = Math.min(want, upper);
        changed = 0;
        operation++;
        int normal = 0, backup = 0;
        while (normal < max && normal < main) {
            int amount = path(target, max - normal, Source.GENERATION);
            if (amount == 0) break;
            normal += amount;
        }
        while (allowReserve && normal + backup < max && backup < reserve) {
            int amount = path(target, max - normal - backup, Source.STORAGE);
            if (amount == 0) break;
            backup += amount;
        }
        int emergency=0;
        while(critical && normal+backup+emergency<max && emergency<safety){
            int amount=path(target,max-normal-backup-emergency,Source.CORE);
            if(amount==0)break;
            emergency+=amount;
        }
        boolean commit = !exact || normal + backup + emergency == want;
        for (int i = 0; i < changed; i++) {
            Point t = touched[i];
            if (commit) {
                t.taken += t.debit;
                t.fromCore+=t.pendingEmergency;
                if (t.renewable) clean -= t.debit;
                t.through += t.pending;
            } else {
                t.available += t.debit;
                t.emergency+=t.pendingEmergency;
                t.remaining += t.pending;
            }
            t.settle(commit);
            t.debit = t.pending = t.pendingEmergency = 0;
        }
        if (!commit) return 0;
        main -= normal;
        reserve -= backup;
        safety-=emergency;
        return normal + backup + emergency;
    }
}
