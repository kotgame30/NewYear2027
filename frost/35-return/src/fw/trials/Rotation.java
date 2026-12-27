package fw.trials;

/** Stable within a run, including after a chunk unload, different between visits.
 * The authored lineup, tutorial tell and treasures are untouched on visit one. */
public final class Rotation {
    private Rotation(){}
    public static boolean change(int round,int post){
        return round>1 && Math.floorMod(post*31+round,5)==0;
    }
    public static int pressure(int round){return switch((round-1)%4){
        case 0 -> 5; case 1 -> 2; case 2 -> 3; default -> 6;
    };}
    public static int offset(int round){return switch((round-1)%4){
        case 0 -> -1; case 1 -> 2; case 2 -> 1; default -> -3;
    };}
    public static int lens(int round,int index){
        return switch((round-1)%4){
            case 0 -> 0;
            case 1 -> index==1?1:2;
            case 2 -> index==1?3:1;
            default -> index==1?2:0;
        };
    }
    // Index in each string is the step. The digits identify the physical keys.
    public static String score(int round){
        return switch((round-1)%6){
            case 0 -> "201"; case 1 -> "120"; case 2 -> "012";
            case 3 -> "210"; case 4 -> "102"; default -> "021";
        };
    }
    public static int phrase(int round,int step,int key){
        if(step>=3)return 3;
        String s=score(round);
        return s.charAt(step)-'0'==key?step+1:s.charAt(0)-'0'==key?1:0;
    }
}
