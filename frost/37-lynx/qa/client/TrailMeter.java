package lynx.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Same clock for rendering and integrated server events. Fixed memory.
 * No disk access until the final tick, and no display or timers in the mod.
 */
final class TrailMeter {
    final StringBuilder rows=new StringBuilder("client_tick,server_ticks,ns\n");
    final Runner pilot;
    volatile int ticks;
    int initial;
    long start;
    boolean running;
    TrailMeter(Runner bot){
        pilot=bot;
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e)->ticks++);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e)->{
            if(running)rows.append(pilot.t).append(',').append(ticks-initial).append(',')
                    .append(System.nanoTime()-start).append('\n');
        });
    }
    void begin(){
        initial=ticks;start=System.nanoTime();running=true;
    }
    void note(String name){
        if(running)pilot.log("WALL "+name+" "+(System.nanoTime()-start)+" "+(ticks-initial));
    }
    void close()throws Exception{
        note("end");running=false;Files.writeString(Path.of("shots","meter.csv"),rows);
    }
}
