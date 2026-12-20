package fw.stitch;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.extensions.common.*;

@EventBusSubscriber(modid="stitch",value=Dist.CLIENT)
public final class StitchClient {
 private static LivingEntity holder;
 @SubscribeEvent public static void pre(RenderLivingEvent.Pre<?,?> event){holder=event.getEntity();}
 @SubscribeEvent public static void post(RenderLivingEvent.Post<?,?> event){holder=null;}
 @SubscribeEvent public static void extend(RegisterClientExtensionsEvent e){
  e.registerItem(new IClientItemExtensions(){
   private ScissorsRenderer renderer;
   public BlockEntityWithoutLevelRenderer getCustomRenderer(){
    if(renderer==null)renderer=new ScissorsRenderer(Minecraft.getInstance());
    return renderer;
   }
   public boolean applyForgeHandTransform(PoseStack pose,LocalPlayer p,HumanoidArm arm,ItemStack stack,float partial,float equip,float swing){
    // Leave view bob intact. Treat equipping as a single hand and tool, even after a hit.
    pose.translate(0,-.045f*equip,0);
    return true;
   }
  },Stitch.item());
 }
 private static final class ScissorsRenderer extends BlockEntityWithoutLevelRenderer {
  private final StitchRenderer rig=new StitchRenderer();
  ScissorsRenderer(Minecraft mc){super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());}

  // Vanilla renders the empty arm only for an empty stack. Draw its actual skin and sleeve
  // in the same palm space as the heavy bow, for either arm and both player arm widths.
  private void forearm(PoseStack ps, MultiBufferSource output,int light, LocalPlayer p,int s,float arc){
   if(p==null||p.isInvisible())return;
   var mc=Minecraft.getInstance();
   if(!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer player))return;
   boolean slim=p.getSkin().model()==PlayerSkin.Model.SLIM;
   ps.pushPose();
   try{
    ps.translate(s*0.066f,0.031f,0.033f);
    ps.mulPose(Axis.ZP.rotationDegrees(s*(40f+7f*arc)));
    ps.mulPose(Axis.XP.rotationDegrees(-39f-10f*arc));
    ps.mulPose(Axis.YP.rotationDegrees(s*17f));
    ps.scale(0.955f,0.955f,0.955f);
    // Neutral vanilla arm: shoulder at (-5,2), distal end at local y=10,
    // with an outward 0.1 radian idle tilt. Reverse this transform about the palm.
    ps.translate(s*5/16f,-2/16f,0);
    ps.mulPose(Axis.ZP.rotation(-s*.1f));
    ps.translate(s*(slim?.5f:1f)/16f,-10/16f,0);
    if(s>0)player.renderRightHand(ps,output,light,p);
    else player.renderLeftHand(ps,output,light,p);
   }finally{ps.popPose();}
  }

  private void firstPerson(PoseStack ps,MultiBufferSource output,int light,LocalPlayer p,int s,double t){
   float arc=(float)(t<2 ? Math.pow(t*.5,2) : t<=3?1:(.5+.5*Math.cos(Math.PI*(t-3)/5)));
   float back=(float)(t<2 ? Math.sin(Math.PI*t*.5):0);
   ps.translate(s*(0.588f-0.128f*arc+.022f*back),-0.411f+0.106f*arc-.012f*back,-0.89f-0.057f*arc);
   forearm(ps,output,light,p,s,arc);
   ps.mulPose(Axis.ZP.rotationDegrees(s*(40f+8f*arc-5f*back)));
   ps.mulPose(Axis.YP.rotationDegrees(s*5f*arc));
   ps.mulPose(Axis.XP.rotationDegrees(-13f-12f*arc));
   ps.scale(s*0.495f,0.495f,0.495f);
  }

  private void inHand(PoseStack ps,int s,LivingEntity carrier){
   // ItemInHandLayer has already moved to the arm and rotated the local Y axis forward.
   ps.translate(s*0.052f,-0.035f,0.097f);
   // Counter the steep vanilla lift at the wrist. The leading edge follows the strike,
   // while the player model continues to animate the entire arm.
   float wrist=0;
   if(carrier instanceof net.minecraft.client.player.AbstractClientPlayer p
      &&Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer player){
    var hand=s>0?player.getModel().rightArm:player.getModel().leftArm;
    wrist=Math.clamp(hand.xRot+.465f,-1.23f,0f);
   }
   ps.mulPose(Axis.XP.rotation(15f*((float)Math.PI/180f)+wrist));
   ps.mulPose(Axis.YP.rotationDegrees(s*78f));
   ps.scale(s*0.82f,0.82f,0.82f);
  }
  @Override public void renderByItem(ItemStack stack, ItemDisplayContext display,PoseStack ps, MultiBufferSource output,int light,int overlay){
   if(display==ItemDisplayContext.GUI){StitchRenderer.icon(ps,output,overlay);return;}
   var mc=Minecraft.getInstance();
   boolean first=display.firstPerson();
   boolean third=display==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND||display==ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
   boolean left=display==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||display==ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
   int side=left?-1:1;
   var arm=left?HumanoidArm.LEFT:HumanoidArm.RIGHT;
   LivingEntity carrier=first?mc.player:third?holder:null;
   // An off-hand display must not duplicate a main-hand attack.
   if(carrier!=null&&carrier.getMainArm()!=arm)carrier=null;
   var gesture=StitchVisual.motion(carrier,mc.getTimer().getGameTimeDeltaPartialTick(false));
   ps.pushPose();
   try{

    ps.translate(.5,third||first?.5:.13,.5);
    if(first)firstPerson(ps,output,light,mc.player,side,gesture.t());
    else if(third)inHand(ps,side,carrier);
    rig.blade(ps,output,light,overlay,gesture.clip(),gesture.t(),first||third);
    StitchVisual.drawn(carrier,gesture,display);
   }finally{ps.popPose();}
  }
 }
}
