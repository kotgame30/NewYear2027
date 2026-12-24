package fw.trials.mixin;

import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In 1.21.1 ChunkMap can put an unload callback back into the same queue while
 * getGenerationRefCount() is positive but the save future is already complete.
 * An unconditional budget in stopServer then starves waitUntilNextTick, which
 * pumps the generation completions. This is reproducible with "stop" immediately
 * after the first campaign build. Yield to the existing outer loop. Do not drop
 * callbacks, mark chunks clean, bypass the save or limit total shutdown time.
 */
@Mixin(value=MinecraftServer.class, remap=false)
abstract class ShutdownBudget {
    private boolean frosttrials$active(){
        return Boolean.getBoolean("frost.fjord") && Boolean.getBoolean("frost.snowTheatre")
            && ((MinecraftServer)(Object)this).isDedicatedServer();
    }

    // pollTaskInternal skips the level queues when the normal tick budget is
    // exhausted. At shutdown there may never be another normal tick.
    @Inject(method="stopServer()V", at=@At(value="INVOKE",
        target="Lnet/minecraft/server/MinecraftServer;waitUntilNextTick()V"), require=1)
    private void frosttrials$pumpGeneration(CallbackInfo info){
        if(!frosttrials$active())return;
        for(var level:((MinecraftServer)(Object)this).getAllLevels()){
            var cache=level.getChunkSource();
            for(int i=0;i<512&&cache.pollTask();i++){}
        }
    }

    @ModifyArg(method="stopServer()V", at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerChunkCache;tick(Ljava/util/function/BooleanSupplier;Z)V"),
        index=0, require=1)
    private BooleanSupplier frosttrials$shutdownSlice(BooleanSupplier original){
        if(!frosttrials$active())return original;
        long start=System.nanoTime();
        return () -> System.nanoTime()-start<8_000_000L && original.getAsBoolean();
    }
}
