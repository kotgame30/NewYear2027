package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Same stationary server workload after warm-up, no remote connections. */
final class Meter implements Trial.Extra {
    final List<Long> sample=new ArrayList<>();
    boolean active;
    long begin;
    void start(ServerTickEvent.Pre e){begin=System.nanoTime();}
    void finish(ServerTickEvent.Post e){if(active)sample.add((System.nanoTime()-begin)/1000);}
    @Override public boolean run(Trial trial,int tick){
        if(tick==0){
            NeoForge.EVENT_BUS.addListener(this::start);
            NeoForge.EVENT_BUS.addListener(this::finish);
        }
        if(tick==120)active=true;
        if(tick>=522){
            active=false;
            var sorted=new ArrayList<>(sample);
            int n=sorted.size();
            if(n<400)throw new IllegalStateException("short server trace "+n);
            Collections.sort(sorted);
            Runtime rt=Runtime.getRuntime();
            row("meter","side","dedicated","clients",trial.w.getServer().getPlayerCount(),
                "chunks",trial.w.getChunkSource().getLoadedChunksCount(),"n",n,
                "p50",sorted.get(n/2)/1000.,"p95",sorted.get((int)Math.ceil(n*.95)-1)/1000.,
                "over50",sorted.stream().filter(t->t>50000).count(),
                "heapUsedMiB",(rt.totalMemory()-rt.freeMemory())/1048576,"us",sample);
            return true;
        }
        return false;
    }
}
