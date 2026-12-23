package shelterchecks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Independent player-side check. Only information drawn on the 4 x 3 playfield is read. */
public final class TrackCheck {
    private static final int[] STEP={1,4,-1,-4};
    private final int[] track=new int[12];
    private List<Integer> path;

    public List<Integer> play(IntUnaryOperator shown, int turns) {
        for (int i=0;i<12;i++) track[i]=shown.applyAsInt(i);
        route(0,2,0,new ArrayList<>());
        if (path==null || path.size()>turns) throw new AssertionError("unplayable connection");
        return path;
    }
    private void route(int cell,int enter,int marked,ArrayList<Integer> turns) {
        if (cell<0 || cell>=12 || (marked&(1<<cell))!=0 || path!=null && turns.size()>=path.size()) return;
        int tile=track[cell];
        int n=turns.size();
        for (int i=0;i<4;i++) {
            if ((tile&(1<<enter))!=0) {
                int side=Integer.numberOfTrailingZeros(tile^(1<<enter));
                if (cell==11 && side==0) {
                    if (path==null || turns.size()<path.size()) path=List.copyOf(turns);
                } else if (side>=0 && side<4 && !(side==0 && cell%4==3 || side==2 && cell%4==0))
                    route(cell+STEP[side],(side+2)%4,marked|(1<<cell),turns);
            }
            tile=((tile<<1)&15)|(tile>>3);
            turns.add(cell);
        }
        while (turns.size()>n) turns.removeLast();
    }
}
