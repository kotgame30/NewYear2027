package fw.witchvisual;

import java.io.IOException;
import java.lang.ref.SoftReference;
import java.util.concurrent.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** After client login keep only two entrance poses in a reclaimable reference.
 * Tracking the first witch promotes it and starts the remaining pages. */
@EventBusSubscriber(modid=WitchMod.ID,value=Dist.CLIENT)
public final class WitchStreaming {
    private static volatile CompletableFuture<WitchBank> reading;

    private static CompletableFuture<SoftReference<WitchBank>> opening;
    @SubscribeEvent public static synchronized void connect(ClientPlayerNetworkEvent.LoggingIn event) {
        if(opening!=null||reading!=null||WitchRender.bank!=null||Boolean.getBoolean("fw.witch.lazy"))return;
        opening=CompletableFuture.supplyAsync(()->{
            long begin=System.nanoTime();
            try {
                WitchBank partial=WitchBank.opening();
                if(Boolean.getBoolean("fw.witch.coldqa"))System.out.println("WITCH_FIRST openingMs="+(System.nanoTime()-begin)*1e-6+" meshes="+partial.all.size());
                return new SoftReference<>(partial);
            }catch(IOException ex){
                WitchRender.LOG.warn("Could not preload Frost Witch entrance poses; will retry on sight",ex);
                return new SoftReference<>(null);
            }
        });
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if(!event.getLevel().isClientSide()||!(event.getEntity() instanceof WitchMob))return;
        if(WitchRender.bank!=null) {
            if(!Boolean.getBoolean("fw.witch.reel"))WitchRender.bank.prefetch();
            return;
        }
        start();
    }
    private static synchronized CompletableFuture<WitchBank> start() {
        if(reading!=null)return reading;
        var staged=opening;
        opening=null;
        reading=CompletableFuture.supplyAsync(()->{
            try {
                long start=System.nanoTime();
                WitchBank loaded=staged==null?null:staged.join().get();
                if(loaded==null)loaded=WitchBank.opening();
                if(Boolean.getBoolean("fw.witch.coldqa"))System.out.println("WITCH_FIRST meshMs="+(System.nanoTime()-start)*1e-6);
                loaded.prefetch();
                return loaded;
            }catch(IOException ex){throw new CompletionException(ex);}
        });
        return reading;
    }
    static WitchBank get() {
        WitchBank ready=WitchRender.bank;
        if(ready!=null)return ready;
        long begin=System.nanoTime();
        ready=start().join();
        if(Boolean.getBoolean("fw.witch.coldqa"))System.out.println("WITCH_FIRST renderWaitMs="+(System.nanoTime()-begin)*1e-6);
        WitchRender.bank=ready;
        return ready;
    }
    @SubscribeEvent public static synchronized void exit(ClientPlayerNetworkEvent.LoggingOut event) {
        if(reading!=null)reading.thenAccept(WitchBank::retire);
        if(WitchRender.bank!=null)WitchRender.bank.retire();
        opening=null;reading=null;WitchRender.bank=null;WitchRender.failed=false;
    }
}
