package fw.witchvisual;

/** Authored local travel, in blocks. Entity motion is applied exactly once.
 * A clip contains multiple complete left/right gait cycles. */
public final class WitchStride {
    private WitchStride(){}
    private static final float[] LENGTH={0,0,2.88f,6.60f,2.40f,1.92f};
    private static final int[] TICKS={0,0,72,68,56,48};
    private static final int[] PERIOD={0,0,24,17,14,16};

    /** Use the same transition for the visual mesh, reflections and tracked crystal hitboxes. */
    public static float previousWeight(int id,int old,float elapsed){
        float span=id==7?2.45f:id==8?4.5f:id==9?3.5f:old<=5&&id<=5?4.0f:3.25f;
        float t=Math.max(0,Math.min(1,elapsed/span));
        return 1f-t*t*(3f-2f*t);
    }

    public static boolean moving(int clip){return clip>=2&&clip<=5;}
    static float opening(int id,boolean right){return moving(id)&&right?PERIOD[id]*.5f:0;}
    static int period(int id){return PERIOD[id];}
    static int ticks(int id){return TICKS[id];}
    static float offset(int id,boolean right){return id==4?(right?.435f:-.07f):(right?.5f:0);}
    static float duty(int id){
        return switch(id){case 2->.565f;case 3->.382f;case 4->.53f;case 5->.56f;default->0;};
    }
    public static float rootX(int id,float f,int ticks){return id==4?LENGTH[id]*f/ticks:0;}
    public static float rootZ(int id,float f,int ticks){
        return switch(id){
            case 2,3 -> LENGTH[id]*f/ticks;
            case 5 -> -LENGTH[id]*f/ticks;
            default -> 0;
        };
    }

    /** Advance by measured displacement, including deceleration. A warp never spins the legs. */
    public static float advance(int id,double distance){
        // A knockback impulse is not several fast voluntary steps.
        return moving(id)&&distance>0&&distance<.85?Math.min(1.82f,(float)(distance*TICKS[id]/LENGTH[id])):0;
    }
    public static float transfer(int from,float frame,int oldSign,int to,int sign){
        if(!moving(from)||!moving(to))return 0;
        double phase=(frame%PERIOD[from])/PERIOD[from];
        if((from==4&&oldSign<0)!=(to==4&&sign<0))phase=1-phase;
        return (float)(PERIOD[to]*phase);
    }

    /**
     * The server reports completed steps. Its movement packets can arrive between
     * two renders, whereas the game interpolates the actor over several ticks.
     * Accumulating distance on the client tick makes the feet use the *same*
     * trajectory as the body. Seed from the network on first sight only.
     */
    static final class Trail {
        private int id=-1,sign,start,priorId;
        private float before,after,previous;
        void tick(int clip,int heading,int epoch,float initial,double travelled){
            if(id!=clip||epoch!=start||heading!=sign){
                priorId=id;
                previous=after;
                after=id<0||!moving(id)?initial:transfer(id,after,sign,clip,heading);
                id=clip;sign=heading;start=epoch;
            }
            before=after;
            after+=advance(clip,travelled);
        }
        float frame(int clip,int epoch,float partial,float fallback){
            return clip==id&&epoch==start?before+(after-before)*partial:fallback;
        }
        float outgoing(int clip,int epoch,int old,float fallback){
            if(clip==id&&epoch==start)return old==priorId?previous:fallback;
            return id==old?after:fallback;
        }
    }
}
