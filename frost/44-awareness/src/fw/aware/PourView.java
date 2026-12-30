package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static java.lang.Math.*;
import static fw.aware.BladeFilm.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class PourView {
 static boolean active(LivingEntity x){
  return x instanceof Player&&x.isAlive()&&x.isUsingItem()&&Infusion.oil(Alchemy.id(x.getUseItem()))
    &&Melee.sword(x.getItemInHand(Infusion.opposite(x.getUsedItemHand())));
 }
 static double time(LivingEntity x,float partial){return clamp(x.getTicksUsingItem()+partial,0.,Infusion.TIME);}
 static int side(LivingEntity x){return (x.getMainArm()==HumanoidArm.RIGHT?1:-1)*(x.getUsedItemHand()==InteractionHand.OFF_HAND?1:-1);}
 @SubscribeEvent public static void hint(ItemTooltipEvent e){
  int k=Infusion.kind(e.getItemStack());
  if(k<0)return;
  String name=Alchemy.recipes[k].name();
  e.getToolTip().add(Component.literal("◆ "+name+" · "+Infusion.charge(e.getItemStack())).withStyle(style->style.withColor(color(k-8))));
 }
 static double lift(double t){return gate(t,0,5.25)*(1-gate(t,17.4,22));}
 static double tilt(double t){return gate(t,3.8,7.7)*(1-gate(t,14.7,18.3));}
 static double pull(double t){return gate(t,7.4,15.1);}
 static double stroke(double t){return gate(t,6.65,16.9);}
 static float mix(float v,double goal,double weight){return (float)(v+(goal-v)*weight);}
 static void posture(PlayerModel<?> m,int side,double t){
  double w=lift(t),lean=tilt(t),flow=pull(t),open=gate(t,2,4.6)*(1-gate(t,4.6,7.5));
  var blade=side>0?m.rightArm:m.leftArm;var glass=side>0?m.leftArm:m.rightArm;
  blade.xRot=mix(blade.xRot,-.914-.035*lean-.057*flow,w);
  blade.yRot=mix(blade.yRot,side*(-.24+.205*flow),w);
  blade.zRot=mix(blade.zRot,side*(-.082+.11*flow),w);
  glass.xRot=mix(glass.xRot,-1.935-.064*open-.03*lean+.019*flow,w);
  glass.yRot=mix(glass.yRot,side*(-.16+.38*flow),w);
  glass.zRot=mix(glass.zRot,side*(.05+.28*lean),w);
  m.body.xRot+=(float)(.085*w);m.body.yRot+=(float)(side*w*(.113-.178*flow));
  m.head.xRot=mix(m.head.xRot,.34-.083*flow,w*.7);m.head.yRot+=side*(.12-.18*flow)*w;
  m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
  m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
 }
 public static void pose(PlayerModel<?> m,LivingEntity x){
  if(!active(x))return;
  posture(m,side(x),time(x,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)));
 }
 static Vec3 joint(ModelPart part,int side){
  Vector3f d=new Quaternionf().rotationZYX(part.zRot,part.yRot,part.xRot).transform(new Vector3f(-side*.053f,.55f,-.025f));
  return new Vec3(-d.x-part.x/16.,-d.y-part.y/16.,d.z+part.z/16.);
 }
 public static boolean layer(PoseStack pose,MultiBufferSource src,int light,LivingEntity x,float partial){
  if(!active(x)||x.isInvisible())return false;
  var mc=Minecraft.getInstance();
  if(mc.player==x&&mc.options.getCameraType().isFirstPerson())return true;
  if(!(x instanceof net.minecraft.client.player.AbstractClientPlayer client)||!(mc.getEntityRenderDispatcher().getRenderer(client) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer render))return false;
  int side=side(x);var m=render.getModel();
  third(pose,src,light,x.getItemInHand(Infusion.opposite(x.getUsedItemHand())),Alchemy.id(x.getUseItem())-8,side,time(x,partial),m);
  return true;
 }
 static void third(PoseStack pose,MultiBufferSource src,int light,ItemStack sword,int k,int side,double t,PlayerModel<?> m){
  Vec3 h=joint(side>0?m.rightArm:m.leftArm,side),j=joint(side>0?m.leftArm:m.rightArm,-side);
  pose.pushPose();pose.scale(-1,-1,1);
  pour(pose,src,light,sword,k,side,t,h.add(0,-.021,-.08),j.add(0,.045,-.081),.844,.34,false);
  pose.popPose();
 }
 @SubscribeEvent(priority=EventPriority.HIGH)
 public static void held(RenderHandEvent e){
  var mc=Minecraft.getInstance();var p=mc.player;if(p==null||!active(p))return;
  if(!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer render))return;
  e.setCanceled(true);
  if(e.getHand()!=InteractionHand.MAIN_HAND)return;
  var weapon=p.getItemInHand(Infusion.opposite(p.getUsedItemHand()));
  first(e.getPoseStack(),e.getMultiBufferSource(),e.getPackedLight(),weapon,Alchemy.id(p.getUseItem())-8,side(p),time(p,e.getPartialTick()),render.getModel(),p.getSkin().texture(),!p.isInvisible());
 }
 static void first(PoseStack pose,MultiBufferSource src,int light,ItemStack sword,int k,int side,double t,PlayerModel<?> m,ResourceLocation skin,boolean hands){
  double w=lift(t),flow=pull(t),lean=tilt(t);
  double flick=gate(t,1.9,4)*(1-gate(t,4,6.3));
  Vec3 h=new Vec3(side*(.425-.052*w+.085*flow*w),-.52+.258*w+.018*lean-.04*flow*w,-.759-.055*w);
  Vec3 j=new Vec3(side*(-.469+.025*w+.212*flow*w),-.51+.763*w+.058*flick+.011*lean,-.728-.062*w);
  if(hands){
   arm(pose,src,light,m,skin,h,side,.71,.31);
   arm(pose,src,light,m,skin,j,-side,.77,.71+.09*flow);
  }
  pour(pose,src,light,sword,k,side,t,h,j,sword.is(Pierce.DAGGER.get())?.855:.762,.316,true);
 }
 static void arm(PoseStack pose,MultiBufferSource src,int light,PlayerModel<?> m,ResourceLocation skin,Vec3 grip,int side,double scale,double reach){
  pose.pushPose();
  var arm=side>0?m.rightArm:m.leftArm;
  var sleeve=side>0?m.rightSleeve:m.leftSleeve;
  var a=arm.storePose();var b=sleeve.storePose();
  var visible=arm.visible;
  try{
   pose.translate(grip.x,grip.y-.062,grip.z-.083);
   pose.mulPose(new Quaternionf().rotationTo(0f,1f,0f,(float)(-side*reach),.67f,-.79f).rotateY((float)(-side*.21)));
   // Keep the glove right at its pivot. The far end of the sleeve must
   // extend beyond the near frustum even when the bottle crosses the centre.
   double extension=1.16+.45*gate(reach,.35,.7);
   pose.scale((float)scale,(float)(scale*extension),(float)scale);
   pose.translate(.0625*side,-.625+.12/extension,0);
   arm.loadPose(PartPose.ZERO);sleeve.loadPose(PartPose.ZERO);arm.visible=true;
   arm.render(pose,src.getBuffer(RenderType.entitySolid(skin)),light,OverlayTexture.NO_OVERLAY);
   if(sleeve.visible)sleeve.render(pose,src.getBuffer(RenderType.entityTranslucent(skin)),light,OverlayTexture.NO_OVERLAY);
  }finally{arm.loadPose(a);sleeve.loadPose(b);arm.visible=visible;pose.popPose();}
 }
 static void pour(PoseStack pose,MultiBufferSource src,int light,ItemStack sword,int k,int side,double t,Vec3 h,Vec3 j,double length,double size,boolean first){
  double flow=pull(t),w=lift(t),lean=tilt(t),coat=stroke(t);
  double pitch=(first?.187:.065)+.086*flow+.05*sin(.33*t)+.779*(1-w);
  double angle=side>0?PI-pitch:pitch;
  double rotate=-side*(.14+1.984*lean-.23*sin(.4*t)*(1-lean));
  double pivot=grip(sword),end=tip(sword);
  pose.pushPose();
  pose.translate(h.x,h.y,h.z);
  pose.mulPose(Axis.ZP.rotation((float)(angle-PI*.25)));
  pose.scale((float)length,(float)length,(float)length);
  pose.translate(.5-pivot,.5-pivot,0);
  var mc=Minecraft.getInstance();
  mc.getItemRenderer().renderStatic(sword,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,src,mc.level,0);
  pose.translate(-.5,-.5,-.5);
  if(standard(sword)){
   int prior=Infusion.kind(sword);if(prior>=0&&coat<.16)film(pose,src,sword,prior-8,t,1-coat/.16,0);
   film(pose,src,sword,k,t,coat,gate(t,13,16)*(1-gate(t,16,19.5)));
  }
  pose.popPose();
  pose.pushPose();
  pose.translate(j.x,j.y,j.z);
  pose.mulPose(Axis.ZP.rotation((float)rotate));
  pose.scale((float)size,(float)size,(float)size);
  new Cruet(new BladeFilm(pose,src)).draw(k,t);
  pose.popPose();
  if(t<5.6||t>20)return;
  Vec3 lip=j.add(-sin(rotate)*size*.46,cos(rotate)*size*.46,.007);
  double blend=gate(t,7.8,15.8);
  double where=(end-.063)*(1-blend)+(start(sword)+.018)*blend;
  var dir=new Vec3(cos(angle),sin(angle),0);
  Vec3 impact=h.add(dir.scale((where-pivot)*sqrt(2)*length)).add(0,.026,.032);
  var g=new BladeFilm(pose,src);
  double level=gate(t,5.63,7.83)*(1-gate(t,14.89,17.33));
  Vec3 last=null;
  for(int i=0;i<=12;i++){
   double a=gate(t,14.54,16.75),u=a+(1-a)*i/12.*gate(t,5.65,7.33);
   var p=lip.lerp(impact,u).add(side*.026*sin(u*PI),.038*sin(u*PI),.019*sin(u*PI));
   double r=level*(.009+.0017*cos(2*t-9*u));
   if(last!=null&&level>0){
    var axis=A.scale(.92).add(B.scale(.37*side));
    g.line(last,p,axis,r*2.7,r*2.7,color(k),.20,.20);
    g.line(last,p,axis,r,r*.94,color(k),.94,.85);
    g.line(last,p,axis,r*.29,r*.22,HOT[k],.95,.89);
    g.line(last,p,C,r,r,color(k),.82,.8);
   }
   last=p;
  }
  double q=gate(t,7,8)*(1-gate(t,16.6,18.3));
  g.gleam(impact,.072*q,k,q);
  for(int i=0;i<11;i++){
   double f=(t*.217+i*.618)%1,spread=.059+.034*sin(17*i);
   var p=impact.add(cos(2.4*i)*f*spread,.09*f*(1-1.42*f),sin(2.4*i)*f*spread);
   double r=q*.012*(1-f);
   if(r>.001)g.dot(p,A.scale(r),B.scale(r*1.33),i%3==0?HOT[k]:color(k),q*(1-f));
  }
  double flash=gate(t,15,16.6)*(1-gate(t,18.4,19.91));
  var spot=h.add(dir.scale((start(sword)+(end-start(sword))*gate(t,15,19)-pivot)*sqrt(2)*length)).add(0,0,.063);
  g.gleam(spot,.107*flash,k,flash);
 }
}
