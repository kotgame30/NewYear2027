package d03;

import java.util.*;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import static d03.GlassQA.*;

/** QA only. Sample from the actual game window and leave GL scheduling alone.
 * The post-to-post interval includes the frame cap. Pre-to-post is CPU submission
 * plus any driver stalls, not an isolated GPU time measurement. */
final class FrameMeter {
    final GlassQA q;
    long begin,last;
    String key;
    final Map<String,Samples> samples=new LinkedHashMap<>();
    static final class Samples {
        final List<Double> interval=new ArrayList<>(),cost=new ArrayList<>();
    }
    FrameMeter(GlassQA qa){q=qa;}
    void pre(RenderFrameEvent.Pre e){begin=System.nanoTime();}
    void post(RenderFrameEvent.Post e){
        long now=System.nanoTime();
        if(q.age<1||q.m==null||q.m.level==null||q.m.player==null||q.finished||begin==0){last=0;return;}
        String next=null;
        if(q.walk!=null&&q.walk.started>0&&q.walk.leg<q.walk.names.size()){
            next=q.walk.names.get(q.walk.leg);
        }else if(q.tactics==null&&!q.filming&&q.time>=26&&mode.startsWith("tour")){
            if(q.cast&&q.step<models.length)next="model-"+models[q.step];
            if(!q.cast&&q.step<scenes.length)next=scenes[q.step];
        }
        if(next!=null&&next.equals(key)&&last!=0){
            Samples s=samples.computeIfAbsent(next,k->new Samples());
            s.interval.add((now-last)*1.e-6);s.cost.add((now-begin)*1.e-6);
        }
        key=next;last=now;
    }
    static double percentile(List<Double> v,double p){return v.get(Math.max(0,(int)Math.ceil(v.size()*p)-1));}
    void finish(){
        samples.forEach((name,s)->{
            s.interval.sort(null);s.cost.sort(null);
            var ds=s.interval.stream().mapToDouble(Double::doubleValue).summaryStatistics();
            System.out.printf(Locale.US,"D03 PERF %s n=%d fps=%.3f frame50=%.3f frame95=%.3f frame99=%.3f max=%.3f cpu50=%.3f cpu95=%.3f long50=%d lo=%d%n",
                name,s.interval.size(),1000/ds.getAverage(),percentile(s.interval,.50),percentile(s.interval,.95),percentile(s.interval,.99),ds.getMax(),
                percentile(s.cost,.50),percentile(s.cost,.95),s.interval.stream().filter(t->t>50).count(),s.interval.stream().filter(t->t>100).count());
        });
    }
}
