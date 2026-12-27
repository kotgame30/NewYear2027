package fw.witchvisual;

/** Opacity of a complete silhouette, independent of the attack telegraph.
 * The first/last collapsed frames are hidden, including the fractional samples.
 * These timings are also used by the server to avoid invisible targets.
 */
final class WitchVeil {
    private WitchVeil() {}
    static float ease(float t) {
        t=Math.min(1,Math.max(0,t));
        return t*t*(3-2*t);
    }

    static float dash(float f) {
        if(f<=7 || f>=25)return 1;
        return ease(f<16 ? (10.1f-f)/3.1f : (f-21.9f)/3.1f);
    }

    static float reflection(float f,boolean right) {
        if(right)f-=2;
        return ease((f-20)/4)*ease((159-f)/4);
    }

    static float split(float elapsed) {
        // A brief shared frost veil over all three slots. None of the three
        // ever becomes fully transparent or immune to a counterattack here.
        return .32f+.68f*ease(elapsed/4);
    }

    static float alpha(int id,float f,float splitElapsed) {
        if(id==13||id==21)return dash(f);
        if(id==14&&splitElapsed<0)return .32f+.68f*ease((20-f)/3.5f);
        return splitElapsed>=0 ? split(splitElapsed):1;
    }

    static boolean absent(int id,float f) {
        return id==13&&f>=10&&f<22;
    }
}
