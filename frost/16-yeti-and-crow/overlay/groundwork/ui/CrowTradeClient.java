
package groundwork.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import groundwork.CrowCounter;
import groundwork.CrowHoarder;
import groundwork.SeatedCharacter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(modid="luckygroundwork",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CrowTradeClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(CrowHoarder.TYPE.get(), ctx->new FacingRenderer<CrowHoarder>(ctx,"crow_hoarder",.82f));
        event.registerEntityRenderer(CrowCounter.TYPE.get(), CounterRenderer::new);
    }
    private static class FacingRenderer<E extends SeatedCharacter> extends GeoEntityRenderer<E> {
        FacingRenderer(EntityRendererProvider.Context ctx,String id,float scale){
            super(ctx,new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork",id)));
            withScale(scale);shadowRadius=.40f;
        }
        @Override protected void applyRotations(E entity,PoseStack pose,float age,float ignored,float partialTick,float scale){
            super.applyRotations(entity,pose,age,entity.getYRot(),partialTick,scale);
        }
    }
    private static final class CounterRenderer extends FacingRenderer<CrowCounter>{
        CounterRenderer(EntityRendererProvider.Context ctx){super(ctx,"crow_counter",1f);}
        @Override public void render(CrowCounter counter,float yaw,float tick,PoseStack pose,MultiBufferSource buffers,int light){
            super.render(counter,yaw,tick,pose,buffers,light);
            var stack=counter.display();
            if(stack.isEmpty())return;
            pose.pushPose();
            pose.translate(-.25,.78,.09);
            pose.mulPose(Axis.YP.rotationDegrees((counter.tickCount+tick)*3f));
            pose.scale(.86f,.86f,.86f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND,light,
                OverlayTexture.NO_OVERLAY,pose,buffers,counter.level(),counter.getId());
            pose.popPose();
        }
    }
}
