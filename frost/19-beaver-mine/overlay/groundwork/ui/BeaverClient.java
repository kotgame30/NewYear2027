
package groundwork.ui;
import com.mojang.blaze3d.vertex.PoseStack;
import groundwork.BeaverMiner;
import groundwork.BeaverProp;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
@EventBusSubscriber(modid="luckygroundwork",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class BeaverClient {
 private static ResourceLocation r(String id){return ResourceLocation.fromNamespaceAndPath("luckygroundwork",id);}
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
  e.registerEntityRenderer(BeaverMiner.TYPE.get(),Renderer::new);
  e.registerEntityRenderer(BeaverProp.TYPE.get(),Props::new);
 }
 private static final class Model extends DefaultedEntityGeoModel<BeaverMiner>{
  Model(){super(r("beaver_miner"));}
  @Override public void setCustomAnimations(BeaverMiner b,long id,AnimationState<BeaverMiner> s){
   super.setCustomAnimations(b,id,s);
   var m=getAnimationProcessor();var page=m.getBone("map");if(page!=null)page.setHidden(b.phase()!=0);
   boolean standing=b.phase()>=2&&b.phase()<=10;
   for(String n:new String[]{"leg_l","leg_r"}){var leg=m.getBone(n);if(leg!=null)leg.setHidden(standing);}
   for(String n:new String[]{"stand_hip_0","stand_hip_1","stand_shin_0","stand_shin_1"}){var leg=m.getBone(n);if(leg!=null)leg.setHidden(!standing);}
   var charge=m.getBone("held_charge");if(charge!=null)charge.setHidden(!b.hasCharge());
  }
 }
 private static final class Renderer extends GeoEntityRenderer<BeaverMiner> {
  Renderer(EntityRendererProvider.Context ctx){super(ctx,new Model());withScale(.94f);shadowRadius=.59f;}
  @Override protected void applyRotations(BeaverMiner e,PoseStack p,float age,float ignored,float t,float scale){super.applyRotations(e,p,age,net.minecraft.util.Mth.rotLerp(t,e.yRotO,e.getYRot()),t,scale);}
 }
 private static final class PropModel extends DefaultedEntityGeoModel<BeaverProp>{
  PropModel(){super(r("beaver_miner"));}
  @Override public ResourceLocation getModelResource(BeaverProp p){return r(p.charge()?"geo/entity/beaver_charge.geo.json":"geo/entity/beaver_cart.geo.json");}
 }
 private static final class Props extends GeoEntityRenderer<BeaverProp>{
  Props(EntityRendererProvider.Context ctx){super(ctx,new PropModel());withScale(.94f);shadowRadius=.31f;}
  @Override protected void applyRotations(BeaverProp e,PoseStack p,float age,float ignored,float t,float scale){super.applyRotations(e,p,age,e.getYRot(),t,scale);}
 }
}
