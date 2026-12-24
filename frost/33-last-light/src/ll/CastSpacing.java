package fw.ll;

/** Forecast from the authored contact frames in Glasshouse.
 * The petal bite and liquid lash are light. Roots, dives and flashes are heavy. */
final class CastSpacing {
    private static boolean light(int kind){return kind==0||kind==3;}
    static int gap(int a,int b){
        return light(a)&&light(b)?10:light(a)||light(b)?14:21;
    }
}
