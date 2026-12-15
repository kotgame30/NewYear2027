
package groundwork.ui;
import groundwork.GreenMerchant;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@EventBusSubscriber(modid="luckygroundwork",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class GreenMerchantClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(GreenMerchant.TYPE.get(),MerchantRenderer::new);
    }
    private static final class MerchantRenderer extends GeoEntityRenderer<GreenMerchant> {
        @Override
        protected void applyRotations(GreenMerchant merchant, com.mojang.blaze3d.vertex.PoseStack pose,
                                      float age, float ignoredBodyYaw, float partialTick, float scale) {
            // GeckoLib supplies body yaw 0 for an Entity that is not a LivingEntity.
            super.applyRotations(merchant,pose,age,merchant.getYRot(),partialTick,scale);
        }
        MerchantRenderer(EntityRendererProvider.Context context){
            super(context,new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","green_merchant")));
            withScale(.94f);shadowRadius=.65f;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }
}
