
package groundwork.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import groundwork.WalrusFisherman;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(modid="luckygroundwork",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class WalrusClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(WalrusFisherman.TYPE.get(),Renderer::new);
    }
    private static final class Renderer extends GeoEntityRenderer<WalrusFisherman>{
        Renderer(EntityRendererProvider.Context ctx){
            super(ctx,new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","walrus_fisherman")));
            withScale(.94f);shadowRadius=.53f;
        }
        @Override protected void applyRotations(WalrusFisherman entity,PoseStack pose,float age,float ignored,float partialTick,float scale){
            super.applyRotations(entity,pose,age,entity.getYRot(),partialTick,scale);
        }
    }
}
