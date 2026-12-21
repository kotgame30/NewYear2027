package groundwork;

/** Small deterministic rule used by both the channel and its regression checks. */
final class AtlasBurnRules {
    static final int DURATION=60;
    enum Step { CANCEL, HOLD, READY }

    static Step step(long start,long now,boolean holding,boolean crouching,boolean near,boolean lit,
                     boolean permitted,boolean exactBook) {
        if(start<0 || now<start || !holding || !crouching || !near || !lit || !permitted || !exactBook)
            return Step.CANCEL;
        return now-start>=DURATION?Step.READY:Step.HOLD;
    }

    private AtlasBurnRules(){}
}
