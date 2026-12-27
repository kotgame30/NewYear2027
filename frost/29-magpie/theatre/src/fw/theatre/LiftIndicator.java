package fw.theatre;

import java.util.function.IntUnaryOperator;

/** Mirror of the existing hoist, without a second trip clock. Read the central
 * column only and tolerate an unloaded or partly received platform. */
final class LiftIndicator {
    static final int LOW=-18, HIGH=3, TOTAL=2*(HIGH-LOW);
    // read(y): air 0, bottom slab 1, full block 2, other -1.
    static int deck(IntUnaryOperator read){
        if(read.applyAsInt(LOW-1)!=2)return -1;
        int pos=0;
        for(int y=LOW;y<HIGH;y++){
            int state=read.applyAsInt(y);
            if(state==0)continue;
            if(state<1||state>2||pos!=0)return -1;
            pos=2*(y-LOW)+state;
        }
        return pos;
    }
    private double last=Double.NaN,from,began;
    private int target=-1;

    /** Only the printed pointers and spindle rotations ease between packets.
     * The tie rods and open side of the car follow the actual collision surface. */
    double sample(int step,double t){
        if(step<0||step>TOTAL||!Double.isFinite(t)){last=Double.NaN;target=-1;return -1;}
        if(!Double.isFinite(last)||last>t||t-last>8||Math.abs(target-step)>2){
            from=target=step;
            began=t;
        }else if(target!=step){
            from=position(t);
            target=step;
            began=t;
        }
        last=t;
        return position(t);
    }
    private double position(double t){
        double u=Math.clamp((t-began)/3.,0.,1.);
        return from+(target-from)*u;
    }
}
