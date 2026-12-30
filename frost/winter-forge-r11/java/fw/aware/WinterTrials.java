package fw.aware;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Suppress only obsolete temporary actors when loading chunks from a previous save. */
@EventBusSubscriber(modid="frosteye")
public final class WinterTrials {
    static final String TRIAL="fwWinterTrial";
    @SubscribeEvent public static void onLoad(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide()||!event.loadedFromDisk())return;
        var tag=event.getEntity().getPersistentData();
        if(tag.hasUUID(TRIAL)||tag.hasUUID("fwWinterShot"))event.setCanceled(true);
    }
}
