package fw.theatre;

/** A stage cue repeats until the operator latches the beam. A late click never
 * clears the other balcony. Input windows are server ticks, not render frames. */
final class LightCue {
    static int cycle(int balcony){return balcony==1?70:60;}
    static int step(int balcony,int age){
        if(age<0)return -1;
        int t=age%cycle(balcony),beat=balcony==1?12:10;
        if(t<beat*3)return t/beat;
        return t<beat*3+(balcony==1?22:18)?3:4;
    }
    static boolean accepts(int balcony,int age){return step(balcony,age)==3;}
    static int order(int key){return switch(key){case 2->0;case 0->1;case 1->2;default->-1;};}
    static int mask(int stage,int pressed){
        if(stage>=3)return 3;
        if(order(pressed)==stage)return stage+1;
        return pressed==2?1:0;
    }
}
