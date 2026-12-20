package fw.theatre;

/** A depleted first phase stays on screen before the second pool fills. */
final class BossPhases {
    private int phase=1, pause;
    int phase(){return phase;}
    boolean transitioning(){return pause>0;}
    boolean drainFirst(){
        if(phase!=1||transitioning())return false;
        pause=12;
        return true;
    }
    boolean tick(){
        if(!transitioning()||--pause!=0)return false;
        phase=2;
        return true;
    }
    float progress(float health,float max){
        return transitioning()?0f:Math.clamp(health/max,0f,1f);
    }
}
