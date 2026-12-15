
package groundwork.ui;
import com.mojang.blaze3d.vertex.PoseStack;
import groundwork.GreenMerchant;
import groundwork.SeatedCharacter;
import groundwork.YetiBanschik;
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
        event.registerEntityRenderer(groundwork.BathSeat.TYPE.get(), HiddenSeatRenderer::new);
        event.registerEntityRenderer(GreenMerchant.TYPE.get(), ctx->new SeatedRenderer<GreenMerchant>(ctx,"green_merchant",.94f,true));
        event.registerEntityRenderer(YetiBanschik.TYPE.get(), ctx->new SeatedRenderer<YetiBanschik>(ctx,"yeti_banschik",.76f,false));
    }
    private static final class HiddenSeatRenderer extends net.minecraft.client.renderer.entity.EntityRenderer<groundwork.BathSeat> {
        HiddenSeatRenderer(EntityRendererProvider.Context context){super(context);}
        @Override public ResourceLocation getTextureLocation(groundwork.BathSeat seat){
            return ResourceLocation.withDefaultNamespace("textures/misc/white.png");
        }
        @Override public void render(groundwork.BathSeat seat,float yaw,float tick,PoseStack pose,
                                     net.minecraft.client.renderer.MultiBufferSource buffers,int light){}
    }
    private static final class SeatedRenderer<E extends SeatedCharacter> extends GeoEntityRenderer<E> {
        SeatedRenderer(EntityRendererProvider.Context context,String id,float scale,boolean glow){
            super(context,new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork",id)));
            withScale(scale);shadowRadius=.60f;
            if(glow)addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
        @Override protected void applyRotations(E entity,PoseStack pose,float age,float ignored,float partialTick,float scale){
            super.applyRotations(entity,pose,age,entity.getYRot(),partialTick,scale);
        }
    }
}
