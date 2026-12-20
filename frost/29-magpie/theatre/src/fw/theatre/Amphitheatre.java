package fw.theatre;

/** Relative to the centre of the playing surface. Positive Z faces the seats.
 * Refers to the actual snow map; TheatreHall is the old standalone trial. */
final class Amphitheatre {
    private Amphitheatre(){}
    // Elevation of the uncarved floor at a column's centre (centre stair treads are half cuts).
    static int deck(double z) {
        return Math.clamp((int)Math.floor(z + .5) - 15,0,13);
    }
    static boolean inside(double x, double y, double z) {
        if (!(x>=-15.5 && x<=15.5 && z>=-13.5 && z<=36.5 && y>=-.6 && y<18))return false;
        // Beyond the brass arch lies the exit room, not a row of seats.
        if (x>=14.5 && z>=-3.5 && z<=3.5 && y<5) return false;
        if (z>=14.5) return y>=deck(z)-1.5; // jumps, stair lips and boxes
        return true; // apron, side galleries, drop to the pit and backstage
    }
    static boolean preview(double x, double y, double z) {
        return x>=-19.5 && x< -15.5 && z>=30.5 && z<=35.5 && y>=12.4 && y<17;
    }
    static final class Departure {
        static final int GRACE=30;
        private int absent;
        /** Called only on unpaused server ticks. Stop contacts as soon as the last visitor leaves. */
        boolean emptyForLongEnough(boolean occupied) {
            if (occupied) { absent=0; return false; }
            if (absent<GRACE) absent++;
            return absent>=GRACE;
        }
    }
}
