package fw.ll;

/** Both simulation and rendering sample the same front in 'smash' frames.
 * After the first phase the outer rim rings, then folds into the impact point.
 * The whole attack still has a single damage budget per player. */
final class Resonance {
    private Resonance() {}
    static final double REACH=6.8;
    static final int IMPACT=36, RIM=57, RETURN=64, END=82;
    static int limit(boolean echo){return echo?END:63;}
    static double radius(boolean echo,double f){
        double u=(f-IMPACT)/((echo?RIM:63.)-IMPACT);
        if(echo&&f>RETURN)u=(END-f)/(END-RETURN);
        return REACH*Math.clamp(u,0.,1.);
    }
    static boolean crosses(boolean echo,float old,float now,double r){
        if(now<IMPACT||old>=limit(echo)||now<old)return false;
        // The amber rim is a tell, not persistent damage.
        if(echo&&old>=RIM&&now<=RETURN)return false;
        double a=radius(echo,old),b=radius(echo,now);
        double high=echo&&old<RIM&&now>RIM?REACH:Math.max(a,b);
        return r>=Math.min(a,b)-.34 && r<=high+.34;
    }
}
