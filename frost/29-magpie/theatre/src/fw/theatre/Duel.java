package fw.theatre;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One server-thread controller per fight. Arena coordinates in blocks, velocities in blocks/tick. */
public final class Duel {
    public record Target(int id, double x, double z, double vx, double vz) {}
    public record Hit(int doll, int targetId, float damage) {}
    @FunctionalInterface public interface Board {
        boolean clear(double x, double z);
        /** Thin line of sight can reach a player's centre closer to a wall than a doll can stand. */
        default boolean visible(double x, double z) { return clear(x, z); }
        default boolean guest(Target p){ return Math.abs(p.x())<=11.25 && Math.abs(p.z())<=9.25; }
        default double pursuitX(Target target,double x){return clampX(x);}
        default double pursuitZ(Target target,double z){return clampZ(z);}
        default Cell bypass(double x,double z,double tx,double tz){return route(this,x,z,tx,tz);}
    }

    public static final int CUT_HOLD = 240;
    static final int CONTACT_GAP = 14;
    private static final double LIMIT_X = 10.45, LIMIT_Z = 8.45;
    private final Doll[] dolls = {new Doll(0, -3), new Doll(1, 3)};
    private final Ringleader boss = new Ringleader(this);
    private int time = -1, lastContact = -100;
    private boolean phase2;

    public int time() { return time; }
    public Doll doll(int i) { return dolls[i]; }
    public Ringleader boss() { return boss; }
    public void phase2(boolean active) { phase2 |= active; }
    public boolean phase2() { return phase2; }
    public int cycle() { return boss.cycle(); }
    public int window() { return boss.window(); }
    /** Both threads detached. Only boss().open() means an actual sword opening. */
    public boolean exposed() { return dolls[0].cut() && dolls[1].cut(); }
    /** Only the end of the variable-length floor fight is known in advance. */
    public int exposedTicks() { return exposed() ? boss.detachTicks() : 0; }
    void rethread() { for (Doll d : dolls) d.rethread(); }

    // Reserve the contact, not the whole animation. A cut immediately frees its reservation.
    boolean canBook(int windup) {
        if (time + windup - lastContact < CONTACT_GAP) return false;
        if (boss.attack() && Math.abs(windup - boss.impactTick() + boss.age()) < CONTACT_GAP)
            return false;
        for (Doll d : dolls)
            if (d.attacking() && Math.abs(time + windup - d.booked) < CONTACT_GAP)
                return false;
        return true;
    }

    /** Process sword input before tick. Both effects and the state change are immediate. */
    public boolean cut(int index) {
        Doll d = dolls[index];
        if (!d.canCut()) return false;
        d.start("cut");
        d.target = -1;
        d.cutAt = time + 1;
        return true;
    }

    public List<Hit> tick(List<Target> players, Board board) {
        time++;
        List<Target> valid = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (Target p : players) {
            // The dedicated theatre admits the seats too. Trials keep their exact footprint.
            if (p.id >= 0 && board.guest(p)
                    && Double.isFinite(p.vx) && Double.isFinite(p.vz) && ids.add(p.id)) valid.add(p);
        }
        for (Doll d : dolls) {
            if (d.cut() && !exposed() && time - d.cutAt >= CUT_HOLD) d.rethread();
            if (d.attacking() && !ids.contains(d.target)) d.start("idle");
        }
        List<Hit> hits = new ArrayList<>();
        // Do not aim at an upper seat or through a balcony. The dolls can pursue
        // over the stairs while the bird continues its patrol above the stage.
        List<Target> apron=valid;
        for(int i=0;i<valid.size();i++) {
            Target p=valid.get(i);
            if(Math.abs(p.x())>11.25||Math.abs(p.z())>9.25){
                if(apron==valid)apron=new ArrayList<>(valid.subList(0,i));
            }else if(apron!=valid)apron.add(p);
        }
        boss.step(apron, board, hits);
        // Joint nearest assignment with hysteresis. An ongoing swing owns its target until recovery.
        Target a = null, b = null;
        double best = Double.POSITIVE_INFINITY;
        for (Target p : valid) for (Target q : valid) {
            if (valid.size() > 1 && p.id == q.id && !dolls[0].cut() && !dolls[1].cut()) continue;
            double cost = dolls[0].cost(p) + dolls[1].cost(q);
            if (cost < best) { a = p; b = q; best = cost; }
        }
        dolls[0].step(a, valid, board, hits);
        dolls[1].step(b, valid, board, hits);
        if (boss.contact() || (dolls[0].attacking() && dolls[0].age == dolls[0].impactTick())
                || (dolls[1].attacking() && dolls[1].age == dolls[1].impactTick())) lastContact = time;
        return hits;
    }

    /** Solo rooms use the original doll score, with no bird, partner, cord or knot in the world. */
    private Doll solo;
    Doll enterSolo(int index,double x,double z) {
        if (time!=-1 || solo!=null || index<0 || index>1 || !Double.isFinite(x) || !Double.isFinite(z))
            throw new IllegalStateException("Invalid solo encounter");
        solo=dolls[index];
        solo.x=x;
        solo.z=z;
        return solo;
    }
    List<Hit> tickSolo(List<Target> players,Board board) {
        if (solo==null) throw new IllegalStateException("Missing solo actor");
        time++;
        List<Target> valid=new ArrayList<>(players.size());
        Target focus=null;
        double best=Double.POSITIVE_INFINITY;
        boolean retained=false;
        for (Target p: players) {
            if (p.id<0 || !Double.isFinite(p.x) || !Double.isFinite(p.z)
                    || !Double.isFinite(p.vx) || !Double.isFinite(p.vz)) continue;
            boolean found=false;
            for (Target q:valid) if (p.id==q.id) {found=true; break;}
            if (found)continue;
            valid.add(p);
            if (p.id==solo.target)retained=true;
            double cost=solo.cost(p);
            if (cost<best) {best=cost; focus=p;}
        }
        if (solo.attacking() && !retained) solo.start("idle");
        var hits=new ArrayList<Hit>(1);
        solo.step(focus,valid,board,hits);
        if (solo.attacking() && solo.age==solo.impactTick())lastContact=time;
        return hits;
    }

    public final class Doll {
        private final int index;
        private final boolean jump;
        private double x, z = -2.5, zoneX, zoneZ, fromX, fromZ, endX, endZ;
        private float yaw;
        private int age, target = -1, cutAt, tugStart = 13, nextAttack, swings, booked;
        private String clip = "idle";
        private Cell detour;
        private int detourUntil;
        private double flankX, flankZ;
        private int flankTarget = -1, adjustAt;
        private boolean fresh;

        private Doll(int index, double x) {
            this.index = index;
            this.jump = index == 0;
            this.x = x;
            this.nextAttack = jump ? 86 : 142;
        }
        public double x() { return x; }
        public double z() { return z; }
        public float yaw() { return yaw; }
        public String clip() { return clip; }
        public int age() { return age; }
        public int targetId() { return target; }
        public double zoneX() { return zoneX; }
        public double zoneZ() { return zoneZ; }
        public double radius() { return jump ? 1.45 : 2.10; }
        public int impactTick() { return jump ? 18 : 23; }
        public boolean cut() { return clip.equals("cut"); }
        public boolean attacking() { return clip.equals("attack"); }
        public boolean warning() { return attacking() && age < impactTick(); }
        public boolean canCut() { return target >= 0 && (warning() || clip.equals("tug") && tugStart == 13); }

        private double cost(Target p) {
            if (cut()) return 0;
            double penalty = target == p.id ? 0 : attacking() ? 1000 : 1.6;
            return Math.hypot(p.x - x, p.z - z) + penalty;
        }
        private void start(String name) {
            clip = name;
            age = 0;
            detour = null;
        }
        private void rethread() {
            start("idle");
            tugStart = time;
            fresh = true;
            flankTarget = -1;
            adjustAt = time;
            // Swap who leads the next duet. Never reset the other actor's attack on a lone reattach.
            int offset = (cycle() * 7) % 17;
            nextAttack = time + (phase2 ? (jump ? 92 : 56) : (jump ? 69 : 109)) + offset;
        }
        private void step(Target p, List<Target> players, Board board, List<Hit> hits) {
            if (cut()) { age = time - cutAt; return; }
            if (p == null) {
                if (!clip.equals("idle")) start("idle");
                target = -1;
                return;
            }
            age++;
            if (attacking()) {
                if (age < (jump ? 55 : 48)) {
                    strike(players, board, hits);
                    return;
                }
                start("idle");
            }
            if (p.id != target) detour = null;
            target = p.id;
            if (time < tugStart) { age = time; return; }
            int intro = time - tugStart;
            if (intro < (jump ? 31 : 24)) { clip = "tug"; age = intro; return; }
            if (!jump && tugStart == 13 && intro < 31) { clip = "idle"; age = intro - 24; return; }
            if (!jump && tugStart == 13 && intro < 71) { clip = "wake"; age = intro - 31; return; }

            double dx = p.x - x, dz = p.z - z, distance = Math.hypot(dx, dz);
            if (distance > 0.001) yaw = face(dx, dz);
            boolean inReach = distance <= (jump ? 4.75 : 2.75) && ray(board::visible, x, z, p.x, p.z);
            if (inReach && time >= nextAttack && canBook(impactTick())) {
                start("attack");
                flankTarget = -1;
                fresh = false;
                booked = time + impactTick();
                fromX = x;
                fromZ = z;
                double nx = -Math.sin(Math.toRadians(yaw)), nz = Math.cos(Math.toRadians(yaw));
                double travel = jump ? Math.max(0, distance - 0.8) : 0;
                endX = board.pursuitX(p,x + nx * travel);
                endZ = board.pursuitZ(p,z + nz * travel);
                double reach = Math.min(distance, travel + (jump ? 0.80 : 1.05));
                zoneX = x + nx * reach;
                zoneZ = z + nz * reach;
                // Long beat, short beat, offbeat. Deterministic and independent of player IDs.
                int variation = switch (swings++ % 3) { case 0 -> 9; case 1 -> 0; default -> 18; };
                nextAttack = time + (jump ? 56 : 53) + variation;
                return;
            }
            if (tugStart != 13 && time < nextAttack && takePosition(p, distance, board)) return;
            // Leave room for the first airborne thrust instead of walking up to the victim's feet.
            if (distance < (jump ? 2.85 : 1.65) && inReach) {
                if (!clip.equals("idle")) start("idle");
                return;
            }
            if (!clip.equals("walk")) start("walk");
            // Warden aims ahead of a running player while closing. Never retarget a telegraph.
            double lead = jump ? 0 : Math.min(12, distance * 1.8);
            move(board, board.pursuitX(p,p.x + Math.clamp(p.vx * lead, -2.6, 2.6)),
                        board.pursuitZ(p,p.z + Math.clamp(p.vz * lead, -2.6, 2.6)));
        }

        private boolean takePosition(Target p, double distance, Board board) {
            // One committed sidestep per reattachment, with a second retreat only
            // if crowded again. The point is fixed on the floor, not an orbit.
            double range = jump ? 2.78 : 1.98;
            if (flankTarget != p.id || Math.hypot(flankX - x, flankZ - z) < .05
                    || Math.hypot(flankX - p.x, flankZ - p.z) > range + 1.05) flankTarget = -1;
            if (flankTarget < 0 && time >= adjustAt && distance < (fresh ? range + .53 : range * .69)) {
                fresh = false;
                adjustAt = time + 19;
                Doll partner = dolls[1 - index];
                double away = distance < .15 ? (jump ? Math.PI : 0) : Math.atan2(z - p.z, x - p.x);
                double flank = away + (jump ? 1 : -1) * Math.PI / 3;
                double best = Double.NEGATIVE_INFINITY;
                for (int i = 0; i < 12; i++) {
                    double angle = flank + i * Math.PI / 6;
                    if (distance > .4 && Math.cos(angle - away) < -.001) continue;
                    double tx = p.x + range * Math.cos(angle), tz = p.z + range * Math.sin(angle);
                    if (Math.abs(tx) > LIMIT_X || Math.abs(tz) > LIMIT_Z) continue;
                    double allyX = partner.flankTarget >= 0 ? partner.flankX : partner.x;
                    double allyZ = partner.flankTarget >= 0 ? partner.flankZ : partner.z;
                    double spacing = Math.min(4, Math.hypot(tx - allyX, tz - allyZ));
                    double step = Math.min(1.7, Math.hypot(tx - x, tz - z));
                    double score = Math.cos(angle - flank) + .62 * spacing + .95 * step
                            - 2 * Math.max(0, 3.2 - spacing);
                    if (score <= best || !ray(board, x, z, tx, tz)
                            || !ray(board::visible, tx, tz, p.x, p.z)) continue;
                    best = score;
                    flankX = tx; flankZ = tz;
                    flankTarget = p.id;
                }
            }
            if (flankTarget < 0) return false;
            if (!clip.equals("walk")) start("walk");
            move(board, flankX, flankZ);
            return true;
        }

        private void strike(List<Target> players, Board board, List<Hit> hits) {
            // Travel at the same normalized frame as the authored leap (14..19).
            // Preserve the locked end point and the recovery/cadence of the old clip.
            if (jump && age >= 14 && age <= impactTick()) {
                double t = Math.clamp((age * 19.0 / impactTick() - 14.0) / 5.0, 0, 1);
                double px = fromX + t * (endX - fromX), pz = fromZ + t * (endZ - fromZ);
                if (!ray(board, x, z, px, pz)) { start("idle"); return; }
                x = px;
                z = pz;
            }
            if (age != impactTick()) return;
            impact(players, board, hits, index, jump ? 9f : 10f, x, z, zoneX, zoneZ, radius());
        }

        private void move(Board board, double tx, double tz) {
            if (detour != null && (time >= detourUntil || Math.hypot(detour.x-x, detour.z-z) < 0.1))
                detour = null;
            for (int attempt = 0; attempt < 2; attempt++) {
                double dx = (detour == null ? tx : detour.x) - x, dz = (detour == null ? tz : detour.z) - z;
                double dist = Math.hypot(dx, dz);
                if (dist < 0.001) return;
                double step = Math.min(1, (jump ? 0.239 : 0.194) / dist);
                double px = x + step * dx, pz = z + step * dz;
                if (ray(board, x, z, px, pz)) {
                    x = px;
                    z = pz;
                    yaw = face(dx, dz);
                    return;
                }
                if (attempt != 0 || time < detourUntil) return;
                detour = board.bypass(x, z, tx, tz);
                detourUntil = time + (detour == null ? 12 : 28);
            }
        }
    }

    static void impact(List<Target> players, Board board, List<Hit> hits, int actor, float damage,
                       double x, double z, double zoneX, double zoneZ, double radius) {
        Board sight = board::visible;
        if (!ray(sight, x, z, zoneX, zoneZ)) return;
        for (Target victim : players) {
            if (Math.hypot(victim.x - zoneX, victim.z - zoneZ) <= radius
                    && ray(sight, x, z, victim.x, victim.z)
                    && ray(sight, zoneX, zoneZ, victim.x, victim.z)) {
                hits.add(new Hit(actor, victim.id, damage));
            }
        }
    }

    static double clampX(double x) { return Math.clamp(x, -LIMIT_X, LIMIT_X); }
    static double clampZ(double z) { return Math.clamp(z, -LIMIT_Z, LIMIT_Z); }
    static float face(double dx, double dz) { return (float) Math.toDegrees(Math.atan2(-dx, dz)); }
    static boolean ray(Board b, double x, double z, double tx, double tz) {
        int n = Math.max(1, (int) Math.ceil(Math.hypot(tx - x, tz - z) / 0.24));
        for (int i = 1; i <= n; i++)
            if (!b.clear(x + (tx - x) * i / n, z + (tz - z) * i / n)) return false;
        return true;
    }

    // Only on a blocked step. Bounded flood over at most 21 x 17 floor nodes.
    record Cell(int x, int z, Cell prev) {}
    static Cell route(Board b, double x, double z, double tx, double tz) {
        ArrayDeque<Cell> queue = new ArrayDeque<>();
        boolean[][] seen = new boolean[21][17];
        for (int i = -10; i <= 10; i++) for (int j = -8; j <= 8; j++) {
            if (Math.hypot(i-x, j-z) <= 1.5 && ray(b, x, z, i, j)) {
                queue.add(new Cell(i, j, null));
                seen[i+10][j+8] = true;
            }
        }
        while (!queue.isEmpty()) {
            Cell c = queue.removeFirst();
            if (Math.hypot(c.x-tx, c.z-tz) <= 1.5 && ray(b, c.x, c.z, tx, tz)) {
                while (c.prev != null && !ray(b, x, z, c.x, c.z)) c = c.prev;
                return c;
            }
            for (int i = c.x-1; i <= c.x+1; i++) for (int j = c.z-1; j <= c.z+1; j++) {
                if (Math.abs(i) > 10 || Math.abs(j) > 8 || seen[i+10][j+8]) continue;
                if (ray(b, c.x, c.z, i, j)) {
                    seen[i+10][j+8] = true;
                    queue.add(new Cell(i, j, c));
                }
            }
        }
        return null;
    }
}
