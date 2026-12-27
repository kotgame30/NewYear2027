package fw.witchvisual;

/** Shared 20 Hz cast clock and spatial limits. No renderer or world dependencies. */
public final class WitchSpellGeometry {
    private WitchSpellGeometry() {}

    public static final int SLASH = 11, DASH_WARP = 18, DASH = 34, SWEEP_TICKS = 6;
    public static final int ROOTS = 40, ABYSS = 18, ABYSS_END = 32;
    /** Silence is active on [16,116). */
    public static final int SILENCE = 16, SILENCE_END = 116;
    public static final int FAN = 17, CRYSTALS = 17, REFLECTION = 20;
    public static final double REACH = 3, DASH_DISTANCE = 6.7;
    public static final double ROOTS_RADIUS = 1.7, ABYSS_RADIUS = 7, ABYSS_MARGIN = .12, FOG_RADIUS = 4;
    // Sampled from the two independent staff lantern arcs. A small angular
    // margin covers the staff cage and the short cutting edge it releases.
    private static final double[] LOW = {-115,-104,-55,-5,17,34};
    private static final double[] HIGH = {-80,-33,17,38,55,64};
    private static final double[] DASH_LOW = {-115,-111,-91,-26,12,33};
    private static final double[] DASH_HIGH = {-89,-67,-4,33,55,64};

    public static double sweepLo(int n) { return LOW[n]; }
    public static double sweepHi(int n) { return HIGH[n]; }
    public static double sweepLo(int n,boolean dash){return dash?DASH_LOW[n]:sweepLo(n);}
    public static double sweepHi(int n,boolean dash){return dash?DASH_HIGH[n]:sweepHi(n);}

    /** Radius at the end of one server sweep, with 0 for the previous frame at release. */
    public static double abyssRadius(int tick) {
        if (tick < ABYSS) return 0;
        if (tick >= ABYSS_END) return ABYSS_RADIUS;
        return 1 + (ABYSS_RADIUS - 1) * (tick - ABYSS) / (ABYSS_END - ABYSS);
    }

    public static int launch(boolean crystal, int index) {
        return crystal ? CRYSTALS + 16 * index : FAN;
    }

    public static int flightEnd(boolean crystal, int index) {
        return launch(crystal, index) + (crystal ? 7 : 13);
    }
}
