package fw.theatre;

import java.util.List;
import static fw.theatre.Duel.*;

/** The bird owns its movement, depth switches and contacts. No damage callback drives the clock. */
public final class Ringleader {
    private static final int RISE = 17, STAGGER = 26, RECOVER = 22;
    private static final double PERCH_Z = -4, PERCH_Y = 5, SIDE = 7.65;
    private final Duel duel;
    private String clip = "beam";
    private int age = -1, target = -1, window, cycle, nextDive = 37, dives, comboStep;
    private int direction = 1, lastDiveTarget = -1, lastCutTarget = -1;
    private int dropTicks = 16;
    private boolean grounded, encore;
    private double x, z = PERCH_Z, y = PERCH_Y, zoneX, zoneZ, fromX, fromZ, endX, endZ, perchX;
    private float yaw;
    private Cell detour;
    private int searchAt;

    Ringleader(Duel duel) { this.duel = duel; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public String clip() { return clip; }
    public int age() { return Math.max(age, 0); }
    public int targetId() { return target; }
    public double zoneX() { return zoneX; }
    public double zoneZ() { return zoneZ; }
    public int cycle() { return cycle; }
    public int dropTicks() { return dropTicks; }
    public int window() { return window; }
    public int impactTick() {
        return switch (clip) {
            case "dive" -> 25;
            case "slash" -> 14;
            case "backhand" -> 16;
            case "thrust" -> 23;
            default -> -1;
        };
    }
    public double radius() {
        return switch (clip) {
            case "dive" -> 2.45;
            case "slash" -> 2.05;
            case "backhand" -> 2.15;
            case "thrust" -> 1.90;
            default -> 0;
        };
    }
    public boolean attack() { return impactTick() >= 0; }
    public boolean contact() { return attack() && age == impactTick(); }
    public boolean warning() { return attack() && age < impactTick(); }
    public boolean open() { return openTicks() > 0; }
    public int openTicks() {
        return switch (clip) {
            case "stagger" -> STAGGER - age;
            case "recover" -> RECOVER - age;
            default -> 0;
        };
    }
    int detachTicks() { return grounded && clip.equals("rise") ? RISE - age : 20; }

    private void enter(String name) {
        clip = name;
        age = 0;
        detour = null;
        searchAt = duel.time();
        if (open()) window++;
    }

    void step(List<Target> players, Board board, List<Hit> hits) {
        age++;
        switch (clip) {
            case "beam" -> patrol(players, board);
            case "dive" -> {
                if (age <= impactTick()) {
                    double t = Math.clamp((age - 6) / 19.0, 0, 1);
                    double oldX = x, oldZ = z, oldY = y;
                    airPath(t);
                    // Recheck the swept body. A new obstacle can cancel a dive, never shift its mark.
                    if (!ray(board, oldX, oldZ, x, z)) {
                        x = oldX; z = oldZ; y = oldY;
                        abortDive();
                    } else if (contact() && ray(board::visible, fromX, fromZ, zoneX, zoneZ)) {
                        impact(players, board, hits, 2, 12f, x, z, zoneX, zoneZ, radius());
                    }
                } else if (age >= 32) ascend();
            }
            case "rise" -> {
                airPath(1 - age / (double) RISE);
                if (age == RISE) {
                    if (grounded) {
                        grounded = false;
                        duel.rethread();
                    }
                    direction = x < 0 ? 1 : -1;
                    enter("beam");
                }
            }
            case "drop" -> {
                airPath(age / (double) dropTicks);
                if (age == dropTicks) enter("stagger");
            }
            case "stagger" -> {
                if (age == STAGGER) {
                    // Latch the combo here. Crossing half HP cannot change a signalled attack.
                    encore = duel.phase2();
                    comboStep = 0;
                    enter("chase");
                }
            }
            case "chase" -> pursue(players, board);
            case "slash", "backhand", "thrust" -> shears(players, board, hits);
            case "recover" -> { if (age == RECOVER) ascend(); }
            default -> throw new IllegalStateException(clip);
        }
    }

    private void patrol(List<Target> players, Board board) {
        // The beam consists of three real supports: |x| <= 2 and 5 <= |x| <= 8.
        double a = Math.abs(x);
        boolean supported = a <= 2 || a >= 5;
        if (supported && duel.exposed() && dives > 0) {
            grounded = true;
            cycle++;
            target = -1;
            // Announce the same point the feet will touch. Act II moves the duel
            // across the stage and gives six extra ticks to reach the new mark.
            dropTicks = duel.phase2() ? 22 : 16;
            double mark = duel.phase2() ? (cycle % 2 == 0 ? -3.5 : 3.5) : 0;
            zoneX = endX = board.clear(mark, 0) ? mark : 0;
            zoneZ = endZ = 0;
            perchX = x;
            yaw = face(endX - x, endZ - z);
            enter("drop");
            return;
        }

        Target choice = null;
        if (supported && duel.time() >= nextDive && duel.canBook(25)) {
            for (Target p : players) {
                if (!ray(board::visible, x, z, p.x(), p.z())
                        || !ray(board, x, z, clampX(p.x()), clampZ(p.z()))) continue;
                if (choice == null || choice.id() == lastDiveTarget && p.id() != lastDiveTarget)
                    choice = p;
            }
        }
        if (choice != null) {
            target = lastDiveTarget = choice.id();
            zoneX = choice.x(); zoneZ = choice.z();
            fromX = perchX = x; fromZ = z;
            endX = clampX(zoneX); endZ = clampZ(zoneZ);
            yaw = face(zoneX - x, zoneZ - z);
            dives++;
            nextDive = duel.time() + (duel.phase2() ? 77 : 109) + (dives % 3) * 9;
            enter("dive");
            return;
        }
        target = -1;
        x = Math.clamp(x + direction * .198, -SIDE, SIDE);
        if (Math.abs(x) >= SIDE) direction = -direction;
        yaw = face(direction, .62);
        double hop = Math.clamp((Math.abs(x) - 2) / 3, 0, 1);
        y = PERCH_Y + 2.88 * hop * (1 - hop);
    }

    // t=0 at the perch, t=1 on the floor. First clear the beam lip, then descend.
    // Even a target directly underneath the beam can be approached without clipping through it.
    private void airPath(double t) {
        double sideZ = PERCH_Z + Math.copySign(1.42, endZ - PERCH_Z);
        double clear = Math.min(1, t / .22);
        double drop = Math.clamp((t - .22) / .64, 0, 1);
        double travel = Math.clamp((t - .16) / .84, 0, 1);
        if (Math.abs(endX) > 9.1) travel = Math.min(travel, Math.clamp((t-.39)/.61, 0, 1));
        double passBelow = Math.abs(endZ - PERCH_Z) < 1.25
                ? Math.clamp((t - .75) / .25, 0, 1) : travel;
        x = perchX + (endX - perchX) * travel;
        z = PERCH_Z + (sideZ - PERCH_Z) * clear + (endZ - sideZ) * passBelow;
        y = PERCH_Y * (1 - drop);
        if (t >= 1) { x = endX; y = 0; z = endZ; }
    }

    private void abortDive() {
        // Retrace the already cleared section, starting at its actual height.
        int elapsed = Math.max(0, age - 7);
        enter("rise");
        age = Math.clamp((int)Math.round(RISE * (1 - elapsed / 19.0)), 0, RISE - 1);
    }

    private void ascend() {
        endX = x; endZ = z;
        perchX = (cycle + dives) % 2 == 0 ? -6.9 : 6.9;
        if (grounded) {
            dives = 0;
            nextDive = duel.time() + RISE + 37;
        }
        target = -1;
        yaw = face(perchX - x, PERCH_Z - z);
        enter("rise");
    }

    private void pursue(List<Target> players, Board board) {
        Target goal = null;
        double best = Double.POSITIVE_INFINITY;
        for (Target p : players) {
            double cost = Math.hypot(p.x() - x, p.z() - z);
            if (p.id() == target) cost -= 1.4;
            if (p.id() == lastCutTarget) cost += 2.3;
            if (cost < best) { best = cost; goal = p; }
        }
        if (goal == null || age > 92) { enter("recover"); return; }
        if (target != goal.id()) { target = goal.id(); detour = null; searchAt = duel.time(); }
        double dx = goal.x() - x, dz = goal.z() - z, d = Math.hypot(dx, dz);
        if (d > .001) yaw = face(dx, dz);

        // First half: slash plus return cut, sometimes a delayed thrust instead.
        // Second half: lead with the long stab and chase into a two-swing crosscut.
        String next = encore
                ? (comboStep == 0 ? "thrust" : comboStep == 1 ? "slash" : "backhand")
                : (comboStep == 0 ? "slash" : cycle % 2 == 0 ? "thrust" : "backhand");
        if (d > 3.4 && age >= (comboStep == 0 ? 17 : 10)) next = "thrust";
        boolean thrust = next.equals("thrust");
        if (age >= (comboStep == 0 ? 6 : 3) && d <= (thrust ? 7.6 : 3.4)
                && ray(board::visible, x, z, goal.x(), goal.z())) {
            fromX = x; fromZ = z;
            zoneX = goal.x(); zoneZ = goal.z();
            double travel = d < 1.15 ? 0 : (d - 1.15) / d;
            endX = clampX(x + dx * travel); endZ = clampZ(z + dz * travel);
            if (ray(board, x, z, endX, endZ)) {
                lastCutTarget = target;
                enter(next);
                return;
            }
        }
        if (d < 1.4 && ray(board::visible, x, z, goal.x(), goal.z())) return;
        // Intercept before the lock only. A dodge made after the tell is never tracked.
        double lead = Math.min(d, 6);
        approach(board, clampX(goal.x() + Math.clamp(goal.vx() * lead, -1.4, 1.4)),
                        clampZ(goal.z() + Math.clamp(goal.vz() * lead, -1.4, 1.4)));
    }

    private void approach(Board board, double tx, double tz) {
        if (detour != null && (Math.hypot(detour.x() - x, detour.z() - z) < .1 || duel.time() >= searchAt))
            detour = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            double dx = (detour == null ? tx : detour.x()) - x;
            double dz = (detour == null ? tz : detour.z()) - z;
            double d = Math.hypot(dx, dz);
            if (d < .001) return;
            double step = Math.min(1, .31 / d);
            if (ray(board, x, z, x + dx * step, z + dz * step)) {
                x += dx * step; z += dz * step;
                yaw = face(dx, dz);
                return;
            }
            if (attempt != 0 || duel.time() < searchAt) return;
            detour = route(board, x, z, tx, tz);
            searchAt = duel.time() + (detour == null ? 10 : 24);
        }
    }

    private void shears(List<Target> players, Board board, List<Hit> hits) {
        int impact = impactTick();
        if (age <= impact) {
            int move = clip.equals("thrust") ? 6 : 4;
            double u = Math.clamp((age - impact + move) / (double) move, 0, 1);
            double px = fromX + (endX - fromX) * u, pz = fromZ + (endZ - fromZ) * u;
            if (!ray(board, x, z, px, pz)) { enter("recover"); return; }
            x = px; z = pz;
            if (contact() && ray(board::visible, fromX, fromZ, zoneX, zoneZ))
                impact(players, board, hits, 2, clip.equals("thrust") ? 12f : 11f, x, z, zoneX, zoneZ, radius());
        } else if (age >= impact + 5) {
            comboStep++;
            enter(comboStep >= (encore ? 3 : 2) ? "recover" : "chase");
        }
    }
}
