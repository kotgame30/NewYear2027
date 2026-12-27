package fw.theatre;

/** A stage cue repeats until the operator latches the beam. A late click never
 * clears the other balcony. Input windows are server ticks, not render frames. */
final class LightCue {
    private static int beat(int balcony,int run){
        return switch((run-1)%4){
            case 0 -> balcony==1?12:10;
            case 1 -> balcony==1?9:13;
            case 2 -> balcony==1?14:11;
            default -> balcony==1?10:12;
        };
    }
    private static int white(int balcony){return balcony==1?22:18;}
    static int cycle(int balcony,int run){return beat(balcony,run)*3+white(balcony)+12;}
    static int step(int balcony,int age,int run){
        if(age<0)return -1;
        int t=age%cycle(balcony,run),beat=beat(balcony,run);
        if(t<beat*3)return t/beat;
        return t<beat*3+white(balcony)?3:4;
    }
    static boolean accepts(int balcony,int age,int run){return step(balcony,age,run)==3;}
    // The W16 campaign and its saved states use the original first-run cue.
    static int cycle(int balcony){return cycle(balcony,1);}
    static int step(int balcony,int age){return step(balcony,age,1);}
    static boolean accepts(int balcony,int age){return accepts(balcony,age,1);}
    static int order(int key){return fw.trials.Rotation.score(1).indexOf('0'+key);}
    static int mask(int stage,int pressed){return fw.trials.Rotation.phrase(1,stage,pressed);}
}
