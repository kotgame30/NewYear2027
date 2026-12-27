package lynx.qa;

import java.util.Arrays;
import java.util.Locale;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Render time on the client thread, plus actual frame intervals. The game
 * limiter runs after Post. Pre/Post is independent of its intentional sleep.
 * Only sample after the player and camera have settled for several seconds. */
final class FrameProbe {
    final long[] draws=new long[1024],gaps=new long[1024];
    boolean active;
    long begin,last;
    int count;
    FrameProbe(){
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e)->{if(active)begin=System.nanoTime();});
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e)->{
            if(!active)return;
            long now=System.nanoTime();
            if(last!=0&&count<draws.length&&begin>last){
                draws[count]=now-begin;
                gaps[count++]=now-last;
            }
            last=now;
        });
    }
    void arm(){count=0;begin=last=0;active=true;}
    void stop(String room){
        active=false;
        if(count<12)throw new IllegalStateException("Frame sample too short in "+room);
        Arrays.sort(draws,0,count);
        Arrays.sort(gaps,0,count);
        int hi=(int)Math.floor(.95*count);
        long total=0;
        for(int i=0;i<count;i++)total+=gaps[i];
        System.out.printf(Locale.ROOT,"LYS PERF %s %d %.2f %.3f %.3f %.3f %.3f%n",room,count,
                1.e9*count/total,draws[count/2]*1.e-6,draws[hi]*1.e-6,gaps[count/2]*1.e-6,gaps[hi]*1.e-6);
    }
}
