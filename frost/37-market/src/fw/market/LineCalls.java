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
    // A failed section gets a short rest. Preserve every caller's place
    // and expiry, including the ones beyond that section. The remaining
    // shelters still get service and passengers can ask to retry in person.
    private static final long RETRY=20*100;
    private final long[] reopen=new long[RoadLine.LAST];
    private long waitUntil;
    void travel(int leg,boolean failed,long now){
        reopen[leg]=failed?now+RETRY:0;
    }
    boolean delayed(int from,int to,long now){
        for(int i=Math.min(from,to);i<Math.max(from,to);i++)
            if(reopen[i]>now)return true;
        return false;
    }
    // Called at a stop before the driver decides where to go next.
    int free(int at,int direction,long now){
        if(at==0)return 1;
        if(at==RoadLine.LAST)return -1;
        if(delayed(at,at+direction,now)&&!delayed(at,at-direction,now))return -direction;
        return direction;
    }
    long retry(int from,int to){return reopen[Math.min(from,to)];}

    private static boolean live(long stamp,long now){
        return stamp>0&&stamp<=now+1&&now+1-stamp<LIMIT;
    }
    boolean pending(int stop,long now){return live(since[stop],now);}
    boolean ring(int stop,long now){
        if(pending(stop,now))return false;
        since[stop]=now+1;
        return true;
    }
    int first(int from,long now){
        int next=-1;
        for(int i=0;i<since.length;i++)
            if(pending(i,now)&&!delayed(from,i,now)&&(next<0||since[i]<since[next]))next=i;
        return next;
    }
    boolean priority(int from,long now){
        int first=first(from,now);
        return first>=0&&now+1-since[first]>=PRIORITY;
    }
    void arrived(int stop,long now){
        since[stop]=0;
        // Releasing and reoccupying a seat cannot renew a platform hold.
        if(waitUntil==0)waitUntil=now+20*31;
    }
    long hold(long now){return Math.max(0,waitUntil-now);}
    void left(){waitUntil=0;}
    void read(CompoundTag data,long now){
        long[] times=data.getLongArray(KEY);
        if(times.length!=since.length)return;
        for(int i=0;i<times.length;i++)since[i]=live(times[i],now)?times[i]:0;
        long[] gates=data.getLongArray("roadRetry");
        if(gates.length==reopen.length)for(int i=0;i<gates.length;i++)
            reopen[i]=Math.clamp(gates[i],0L,now+RETRY);
        waitUntil=Math.clamp(data.getLong("boardingUntil"),0L,now+20*31);
    }
    void save(CompoundTag data){
        if(!Arrays.equals(since,data.getLongArray(KEY)))data.putLongArray(KEY,since.clone());
        if(!Arrays.equals(reopen,data.getLongArray("roadRetry")))data.putLongArray("roadRetry",reopen.clone());
        data.putLong("boardingUntil",waitUntil);
    }
    LineCalls copy(){
        LineCalls b=new LineCalls();
        System.arraycopy(since,0,b.since,0,since.length);
        System.arraycopy(reopen,0,b.reopen,0,reopen.length);
        b.waitUntil=waitUntil;
        return b;
    }
}
