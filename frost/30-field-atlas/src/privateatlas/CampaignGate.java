package privateatlas;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

/** Read-only bridge to the campaign inventory transition guard. No dependency on the Theatre or its actors. */
final class CampaignGate {
    private static final Logger LOG=LogUtils.getLogger();
    private static boolean required,reported;
    private static MethodHandle transferring;

    static void start(ServerStartedEvent event){
        // The FROST campaign backend runs on a dedicated server. A local SP save has no campaign state.
        required=event.getServer().isDedicatedServer()&&ModList.get().isLoaded("luckygroundwork");
        transferring=null;reported=false;
        if(!required)return;
        try{
            var bridge=Class.forName("groundwork.QuestBridge",false,CampaignGate.class.getClassLoader());
            transferring=MethodHandles.publicLookup().findStatic(bridge,"transferring",MethodType.methodType(boolean.class,ServerPlayer.class));
            LOG.info("Physical Atlas will respect the FROST campaign transfer guard");
        }catch(ReflectiveOperationException|LinkageError problem){unavailable(problem);}
    }

    private static void unavailable(Throwable problem){
        if(!reported)LOG.error("Physical Atlas paused. The campaign transfer guard is unavailable",problem);
        reported=true;transferring=null;
    }
    static boolean available(ServerPlayer p){
        if(!required)return true;
        if(transferring==null)return false;
        try{return !(boolean)transferring.invokeExact(p);}
        catch(Throwable problem){
            if(problem instanceof VirtualMachineError vm)throw vm;
            unavailable(problem);return false;
        }
    }
    private CampaignGate(){}
}
