package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import static java.lang.Math.*;
import static fw.aware.BladeFilm.gate;

/** Render the same flask in the palm and on the projectile. Never duplicate
 * the projectile in transit or suppress the empty hand on a stacked throw. */
public final class FlaskHands {
 static boolean valid(int k){return k>=12&&k<=15;}
 static double recovery(LivingEntity x,int side,int k,boolean empty){
  var action=Gestures.actions.get(x.getId());
  if(action==null||side!=Gestures.side(x,action.off())||!empty&&k!=action.kind())return -1;
  double age=SteelHud.clock()-action.tick();
  return age>=0&&age<12?age:-1;
 }
 static void inPalm(PoseStack pose,MultiBufferSource src,int kind,double time,int side,float size,double tilt,double turn){
  pose.pushPose();
  pose.mulPose(Axis.ZP.rotation((float)(side*tilt)));
  pose.mulPose(Axis.XP.rotation((float)(-.08+.03*cos(.126*time))));
  pose.mulPose(Axis.YP.rotation((float)(side*turn)));
  pose.scale(size,size,size);
  Phial.model(pose,src,kind,time);
  pose.popPose();
 }
 static void first(PoseStack pose,MultiBufferSource src,int light,PlayerModel<?> model,ResourceLocation skin,
                   int k,int side,double age,double time,double equip,double swing,boolean visible){
  // The bottle is already flying when the server sends the release. The
  // casting hand travels through the throw, drops, then draws a fresh bottle.
  double push=age<0?0:gate(age,-.66,1.52)*(1-gate(age,1.52,6.89));
  double dip=age<0?0:gate(age,2.38,6.95)*(1-gate(age,6.95,11.86));
  double bob=.0065*sin(.092*time);
  double strike=age<0?sin(PI*sqrt(clamp(swing,0.,1.))):0;
  double raise=max(dip,equip*(1-push));
  var grip=new Vec3(side*(.506-.27*push+.1*dip-.15*strike),-.365+bob+.262*push-.604*raise+.058*strike,-.747-.321*push-.117*strike);
  if(visible)PourView.arm(pose,src,light,model,skin,grip,side,.706,.45+.25*push);
  if(valid(k)&&(age<0||age>=6.95)){
   pose.pushPose();
   pose.translate(grip.x-side*.043,grip.y+.108,grip.z-.035);
   inPalm(pose,src,k,time,side,.343f,.116+.022*sin(time*.096)+.37*dip+.47*strike,-.316+.16*dip);
   pose.popPose();
  }
 }
 static boolean hand(RenderHandEvent e,net.minecraft.client.player.LocalPlayer p,int side){
  ItemStack stack=e.getItemStack();int k=Alchemy.id(stack);
  if(!stack.isEmpty()&&!valid(k))return false;
  double age=recovery(p,side,k,stack.isEmpty());
  if(stack.isEmpty()&&(age<0||p.isUsingItem()))return false;
  if(stack.isEmpty()&&age>=6.95){
   e.getPoseStack().translate(0,-.8*(1-gate(age,6.95,11.86)),0);
   return false;
  }
  if(!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer render))return false;
  first(e.getPoseStack(),e.getMultiBufferSource(),e.getPackedLight(),render.getModel(),p.getSkin().texture(),k,side,age,SteelHud.clock(),age>=0?0:e.getEquipProgress(),e.getSwingProgress(),!p.isInvisible());
  e.setCanceled(true);return true;
 }
 static void third(PoseStack pose,MultiBufferSource src,PlayerModel<?> model,HumanoidArm arm,int k,double age,double time){
  if(age>=0&&age<6.95)return;
  int side=arm==HumanoidArm.RIGHT?1:-1;
  double draw=age<0?0:1-gate(age,6.95,11.86);
  pose.pushPose();
  model.translateToHand(arm,pose);
  pose.translate(-side*.076,.488,-.213+.05*draw);
  pose.scale(-1,-1,1);
  inPalm(pose,src,k,time,side,.369f,.12+.535*draw,.31);
  pose.popPose();
 }
 public static boolean layer(LivingEntity x,ItemStack stack,HumanoidArm arm,PoseStack pose,MultiBufferSource src){
  if(!(x instanceof net.minecraft.client.player.AbstractClientPlayer player)||stack.isEmpty())return false;
  int k=Alchemy.id(stack);if(!valid(k))return false;
  var mc=Minecraft.getInstance();
  if(mc.player==x&&mc.options.getCameraType().isFirstPerson())return true;
  if(!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer render))return false;
  third(pose,src,render.getModel(),arm,k,recovery(x,arm==HumanoidArm.RIGHT?1:-1,k,false),SteelHud.clock());
  return true;
 }
}
