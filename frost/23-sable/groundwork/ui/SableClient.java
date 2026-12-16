package groundwork.ui;
import com.mojang.blaze3d.vertex.PoseStack;
import groundwork.SableTailor;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(modid="luckygroundwork",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SableClient {
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
  e.registerEntityRenderer(SableTailor.TYPE.get(),Renderer::new);
 }
 private static final class Model extends DefaultedEntityGeoModel<SableTailor>{
  Model(){super(ResourceLocation.fromNamespaceAndPath("luckygroundwork","sable_tailor"));}
  @Override public void setCustomAnimations(SableTailor e,long id,software.bernie.geckolib.animation.AnimationState<SableTailor> state){
   super.setCustomAnimations(e,id,state);
   // Minecraft world yaw increases from north toward east here; a GeckoLib head facing -Z needs the opposite local Y rotation.
   float blend=e.renderLookBlend(state.getPartialTick());
   if(blend>0) getBone("head").ifPresent(b->b.setRotY(net.minecraft.util.Mth.lerp(
       blend,b.getRotY(),-e.renderSeatedLook(state.getPartialTick())*net.minecraft.util.Mth.DEG_TO_RAD)));
  }
 }
 private static final class Renderer extends GeoEntityRenderer<SableTailor>{
  Renderer(EntityRendererProvider.Context c){super(c,new Model());shadowRadius=.42f;}
  @Override protected void applyRotations(SableTailor e,PoseStack p,float age,float ignored,float partial,float scale){
   super.applyRotations(e,p,age,net.minecraft.util.Mth.rotLerp(partial,e.yRotO,e.getYRot()),partial,scale);
  }
 }
}
