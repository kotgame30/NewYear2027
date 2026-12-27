package magpieqa;
import java.util.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Durations between completed frames, in a settled view, before saving the still. */
final class Meter {
    private final long[] frame=new long[1800];
    private long clock;
    private int n;
    private String angle;
    Meter(){if(Gallery.reading)NeoForge.EVENT_BUS.addListener(this::capture);}
    void start(String id){angle=id;clock=0;n=0;}
    void capture(RenderFrameEvent.Post e){
        if(angle==null)return;
        long now=System.nanoTime();
        if(clock!=0&&n<frame.length)frame[n++]=now-clock;
        clock=now;
    }
    void end(){
        if(n<2)throw new IllegalStateException("Frame sample empty");
        Arrays.sort(frame,0,n);
        long total=0;for(int i=0;i<n;i++)total+=frame[i];
        System.out.printf(Locale.ROOT,"METER %s frames=%d fps=%.2f medianMs=%.2f p95Ms=%.2f maxMs=%.2f%n",
            angle,n,1e9*n/total,frame[n/2]*1.e-6,frame[(n-1)*95/100]*1.e-6,frame[n-1]*1.e-6);
        angle=null;
    }
}
