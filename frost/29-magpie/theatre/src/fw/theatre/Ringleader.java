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
    private double interrupted=1.;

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
                airPath(interrupted * (1 - age / (double) RISE));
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
            nextDive = duel.time() + (duel.phase2() ? 68 : 96) + (dives % 3) * 9;
            enter("dive");
            return;
        }
        target = -1;
        x = Math.clamp(x + direction * .198, -SIDE, SIDE);
        if (Math.abs(x) >= SIDE) direction = -direction;
        yaw = face(direction, 0);
        double hop = Math.clamp((Math.abs(x) - 2) / 3, 0, 1);
        y = PERCH_Y + .72 * Math.pow(Math.sin(Math.PI*hop),2);
    }

    /** One analytic track in either direction. A fixed side slip opens a corridor around
     * the lintel even if the marked point is immediately underneath the perch. The
     * horizontal easing is flat only at a stop; velocity and height are continuous. */
    static double smooth(double t) {t=Math.clamp(t,0,1); return t*t*(3-2*t);}
    static double run(double t) {
        final double s=.19;
        t=Math.clamp(t,0,1);
        return (t<s?t*t/(2*s):t>1-s?1-s-(1-t)*(1-t)/(2*s):t-s*.5)/(1-s);
    }
    static double wingX(double from,double end,double t){
        boolean outside=Math.abs(end)>8.95 && from*end>0;
        return from+(end-from)*run(outside?(t-.23)/.744:t/.974);
    }
    static double wingY(double t){
        double flare=Math.sin(Math.PI*Math.min(1,t/.27));
        return PERCH_Y*(1-smooth((t-.23)/.53))+.22*flare*flare;
    }
    static double wingZ(double end,double t){
        double distance=Math.abs(end-PERCH_Z),side=Math.copySign(1.,end-PERCH_Z);
        // Only return under the beam once the head is clear. Smooth endpoints eliminate
        // the kick at takeoff and drift on the final contact sample.
        double lip=3.12;
        double drift=distance-lip;
        double u=distance<3.12?(t-.68)/.29:(t-.08)/.90;
        double offset=lip*smooth(t/.23)+drift*run(u);
        return PERCH_Z+side*offset;
    }
    private void airPath(double t) {
        if(t>=1){x=endX;y=0;z=endZ;return;}
        x=wingX(perchX,endX,t); y=wingY(t); z=wingZ(endZ,t);
    }

    private void abortDive() {
        // Retrace precisely the already traversed curve, even between sample times.
        interrupted=Math.clamp((age-7)/19.,0,1);
        enter("rise");
    }

    /** A lethal hit is accepted only during a grounded window. Never reuse that
     * window for the fresh phase, even when two players attack in the same tick. */
    void closeAct() {
        if(grounded && open()) ascend();
    }

    private void ascend() {
        interrupted=1;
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
            // On the encore use the runner's line when committing to a thrust.
            // Reversing after the floor cue evades it. Never drag a locked mark.
            zoneX = goal.x(); zoneZ = goal.z();
            if(encore&&thrust&&d>2.25){
                double tx=clampX(zoneX+Math.clamp(goal.vx()*4.5,-1.1,1.1));
                double tz=clampZ(zoneZ+Math.clamp(goal.vz()*4.5,-1.1,1.1));
                if(Math.hypot(tx-x,tz-z)<=7.6&&ray(board,x,z,tx,tz)){
                    zoneX=tx;zoneZ=tz;dx=tx-x;dz=tz-z;d=Math.hypot(dx,dz);yaw=face(dx,dz);
                }
            }
            // Give the shears their own space. Keep the centre of the attack
            // exactly where it was announced, with no tracking after lock.
            double travel = d < 1.89 ? 0 : (d - 1.89) / d;
            endX = clampX(x + dx * travel); endZ = clampZ(z + dz * travel);
            if (ray(board, x, z, endX, endZ)) {
                lastCutTarget = target;
                enter(next);
                return;
            }
        }
        if (d < 2.27 && ray(board::visible, x, z, goal.x(), goal.z())) {
            // A player can stand on the drop mark or close the gap during
            // a punish. Step back before the next tell, never push a player
            // or walk through an obstacle, and always leave the lock intact.
            if (d < 1.90) {
                double retreat=Math.min(.293,1.90-d);
                double ux=d>.001?dx/d:-Math.sin(Math.toRadians(yaw));
                double uz=d>.001?dz/d: Math.cos(Math.toRadians(yaw));
                double px=clampX(x-ux*retreat),pz=clampZ(z-uz*retreat);
                if (ray(board,x,z,px,pz)&&ray(board::visible,px,pz,goal.x(),goal.z())) {
                    x=px;z=pz;
                }
            }
            return;
        }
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
            double step = Math.min(1, (encore ? .366 : .328) / d);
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
