package fw.theatre;

/** Minimum distance between projected impacts, in server ticks. */
final class CallSheet {
    private CallSheet(){}
    static boolean clear(long gap,boolean nextHeavy,boolean bookedHeavy){
        int space=nextHeavy&&bookedHeavy?24:bookedHeavy?13:nextHeavy?8:7;
        return Math.abs(gap)>=space;
    }
}
