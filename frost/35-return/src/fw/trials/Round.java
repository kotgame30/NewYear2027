package fw.trials;

/** The real-time deadline survives a stop. Empty time, in contrast, must be
 * observed consecutively by the running server, even after a restart. */
final class Round {
    static final int EMPTY_TICKS=200;
    int number=1;
    long readyAt;
    private int empty;
    boolean closed(){return readyAt!=0;}
    boolean close(long deadline){
        if(closed())return false;
        readyAt=Math.max(1,deadline);
        empty=0;
        return true;
    }
    boolean mayTurn(long now,boolean occupied){
        if(occupied||!closed())empty=0;
        else if(empty<EMPTY_TICKS)empty++;
        return closed()&&now>=readyAt&&empty==EMPTY_TICKS;
    }
    void reopen(){
        if(!closed())throw new IllegalStateException("Double reset");
        number=Math.incrementExact(number);
        empty=0;
        readyAt=0;
    }
    int seconds(long now){
        return closed()?(int)Math.clamp((readyAt-now+999)/1000,0,Integer.MAX_VALUE):0;
    }
}
