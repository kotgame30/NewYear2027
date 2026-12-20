package fw.entracte;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.*;

@EventBusSubscriber(modid="entracte",value=Dist.CLIENT)
public final class TentClient {
 // Suppress vanilla selection outlines on the thin interaction plane, including when open.
 @SubscribeEvent public static void outline(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block e){
  var world=Minecraft.getInstance().level;
  if(world!=null&&world.getBlockState(e.getTarget().getBlockPos()).getBlock() instanceof TentBlock)e.setCanceled(true);
 }
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
  e.registerBlockEntityRenderer(Tent.type(), c->new TentRenderer());
 }
 @SubscribeEvent public static void extend(RegisterClientExtensionsEvent e){
  e.registerItem(new IClientItemExtensions(){
   private CaseRenderer renderer;
   public BlockEntityWithoutLevelRenderer getCustomRenderer(){
    if(renderer==null)renderer=new CaseRenderer(Minecraft.getInstance());
    return renderer;
   }
  },Tent.item());
 }
 private static final class CaseRenderer extends BlockEntityWithoutLevelRenderer{
  private final TentRenderer bag=new TentRenderer();
  CaseRenderer(Minecraft mc){super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());}
  @Override public void renderByItem(ItemStack stack, ItemDisplayContext display,PoseStack ps, MultiBufferSource output,int light,int overlay){
   if(display==ItemDisplayContext.GUI){TentRenderer.icon(ps,output,overlay);return;}
   ps.pushPose();
   try{
    ps.translate(.5,.22,.5);
    bag.hand(ps.last(),output,light,overlay);
   }finally{ps.popPose();}
  }
 }
}
