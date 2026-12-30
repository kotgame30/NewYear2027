package groundwork;

/** One opening method per person and signal. Times are active server ticks. */
enum Latch {
    PLAIN(160,24), LINED(132,38), ICED(204,24), STEAM(108,20);
    final int ticks,noise;
    Latch(int ticks,int noise){this.ticks=ticks;this.noise=noise;}
    static Latch choose(boolean lined,int frozen){
        return lined?LINED:frozen>12?ICED:PLAIN;
    }
    static int thaw(int frozen){return Math.max(0,frozen-8);}
    static int unlock(int started){return started+35;}
    static boolean warm(int until,int active){return active<until;}
}
