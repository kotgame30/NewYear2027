package fw.market;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;

/** One dispatch slip per shelter. Repeated clicks cannot move a request up
 * the queue or extend its lifetime. Only active market time counts. */
final class LineCalls {
    private static final String KEY="shelters";
    private static final int LIMIT=20*60*14;
    private static final int PRIORITY=20*70;
    private final long[] since=new long[RoadLine.NAMES.size()];
    private long waitUntil;

    private static boolean live(long stamp,long now){
        return stamp>0&&stamp<=now+1&&now+1-stamp<LIMIT;
    }
    boolean pending(int stop,long now){return live(since[stop],now);}
    boolean ring(int stop,long now){
        if(pending(stop,now))return false;
        since[stop]=now+1;
        return true;
    }
    int first(long now){
        int next=-1;
        for(int i=0;i<since.length;i++)
            if(pending(i,now)&&(next<0||since[i]<since[next]))next=i;
        return next;
    }
    boolean priority(long now){
        int first=first(now);
        return first>=0&&now+1-since[first]>=PRIORITY;
    }
    void arrived(int stop,long now){
        since[stop]=0;
        waitUntil=now+20*31;
    }
    long hold(long now){return Math.max(0,waitUntil-now);}
    void left(){waitUntil=0;}
    void read(CompoundTag data,long now){
        long[] times=data.getLongArray(KEY);
        if(times.length!=since.length)return;
        for(int i=0;i<times.length;i++)since[i]=live(times[i],now)?times[i]:0;
        waitUntil=Math.clamp(data.getLong("boardingUntil"),0L,now+20*31);
    }
    void save(CompoundTag data){
        if(!Arrays.equals(since,data.getLongArray(KEY)))data.putLongArray(KEY,since.clone());
        data.putLong("boardingUntil",waitUntil);
    }
    LineCalls copy(){
        LineCalls b=new LineCalls();
        System.arraycopy(since,0,b.since,0,since.length);
        b.waitUntil=waitUntil;
        return b;
    }
}
