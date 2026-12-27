package fw.witchvisual;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
@EventBusSubscriber(modid=WitchMod.ID,value=Dist.CLIENT)
public final class WitchClient {
    @SubscribeEvent public static void contacts(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event){
        for(var mark:WitchContact.Mark.values())event.registerSpriteSet(mark.particle.get(),
            sprites -> (type,world,x,y,z,vx,vy,vz) -> new WitchFleck(world,sprites,mark,x,y,z,vx,vy,vz));
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(WitchMod.WITCH.get(),WitchRender::new);e.registerEntityRenderer(WitchMod.REFLECTION.get(),WitchRender::new);e.registerEntityRenderer(WitchMod.NEEDLE.get(),WitchNeedleRender::new);e.registerEntityRenderer(WitchMod.CRYSTAL.get(),WitchCrystalRender::new);}
}
