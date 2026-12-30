package fw.aware;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class ThrowView {
 static final Map<Integer,Long> active=new HashMap<>();
 static void receive(int id){var l=Minecraft.getInstance().level;if(l!=null)active.put(id,l.getGameTime());}
 static float age(LivingEntity p){
  Long t=active.get(p.getId());if(t==null)return 100;
  return p.level().getGameTime()-t+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
 }
 public static ItemStack held(LivingEntity p,ItemStack normal){
  float t=age(p);return t<7?Knife.ITEM.get().getDefaultInstance():t<11?ItemStack.EMPTY:normal;
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())active.clear();}
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();if(mc.level==null||mc.isPaused())return;
  active.values().removeIf(t->mc.level.getGameTime()-t>15);
  while(Keys.key.consumeClick())if(mc.screen==null)PacketDistributor.sendToServer(new Knife.Request());
 }
 public static void pose(PlayerModel<?> m,LivingEntity p){
  float t=age(p);if(t>=15)return;
  boolean right=p.getMainArm()==HumanoidArm.RIGHT;float sign=right?1:-1;
  float pull=Indicator.ease(t/4.5f),cast=Indicator.ease((t-4.5f)/3.2f),fade=1-Indicator.ease((t-8)/7),w=pull*fade;
  var a=right?m.rightArm:m.leftArm;var b=right?m.leftArm:m.rightArm;
  a.xRot+=( -3.48f+2.42f*cast+p.getXRot()*.01745f*cast-a.xRot)*w;
  a.zRot-=sign*w*(.63f-.38f*cast);a.yRot-=sign*w*.25f*cast;
  b.xRot+=(-1.08f+1.47f*cast-b.xRot)*w;b.zRot+=sign*.4f*w;
  m.body.yRot+=sign*(.39f-.78f*cast)*w;m.body.xRot+=(-.14f+.43f*cast)*w;
  m.rightLeg.xRot+=sign*w*.26f;m.leftLeg.xRot-=sign*w*.26f;
  m.jacket.copyFrom(m.body);m.leftSleeve.copyFrom(m.leftArm);m.rightSleeve.copyFrom(m.rightArm);
  m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);
 }
 @SubscribeEvent public static void hand(RenderHandEvent e){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
  float t=age(p);if(t>=15)return;
  var mat=e.getPoseStack();int sign=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
  float pull=Indicator.ease(t/4.5f),f=Indicator.ease((t-4.5f)/2.6f);
  if(t>=10){mat.translate(0,-.8*(1-Indicator.ease((t-10)/5)),0);return;}
  e.setCanceled(true);mat.pushPose();
  mat.translate(sign*(.32+.065*pull-.235*f),-.44+.35*pull+.058*f-.67*Indicator.ease((t-7)/3),-.72+.1*pull-.45*f);
  if(mc.getEntityRenderDispatcher().getRenderer(p) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer playerRenderer){
   mat.pushPose();
   var grip=new org.joml.Quaternionf().rotateY((float)Math.toRadians(sign*(-24+33*f))).rotateZ((float)Math.toRadians(sign*(30-48*pull+13*f))).rotateX((float)Math.toRadians(19*pull-106*f)).transform(new org.joml.Vector3f(0,-.16f,0));
   mat.translate(grip.x,grip.y,grip.z);
   mat.mulPose(Axis.YP.rotationDegrees(-24*sign));
   mat.mulPose(Axis.XP.rotationDegrees(-32-14*f));
   mat.scale(.61f,.61f,.61f);
   mat.translate(sign*.05,-.51,0);
   var m=playerRenderer.getModel();
   var arm=sign==1?m.rightArm:m.leftArm;
   var old=arm.storePose();
   try{
    arm.loadPose(net.minecraft.client.model.geom.PartPose.ZERO);
    arm.render(mat,e.getMultiBufferSource().getBuffer(net.minecraft.client.renderer.RenderType.entitySolid(p.getSkin().texture())),e.getPackedLight(),OverlayTexture.NO_OVERLAY);
   }finally{arm.loadPose(old);}
   mat.popPose();
  }
  if(t>=7){mat.popPose();return;}
  mat.mulPose(Axis.YP.rotationDegrees(sign*(-24+33*f)));
  mat.mulPose(Axis.ZP.rotationDegrees(sign*(30-48*pull+13*f)));
  mat.mulPose(Axis.XP.rotationDegrees(19*pull-106*f));
  mat.scale(.57f,.57f,.57f);
  mc.getItemRenderer().renderStatic(Knife.ITEM.get().getDefaultInstance(),ItemDisplayContext.NONE,e.getPackedLight(),OverlayTexture.NO_OVERLAY,mat,e.getMultiBufferSource(),mc.level,0);
  mat.popPose();
 }
 @EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
 static class Keys {
  static final KeyMapping key=new KeyMapping("key.frosteye.throw",39,"key.categories.gameplay");
  @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(key);}
  @SubscribeEvent public static void renderer(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(Knife.TYPE.get(),Flying::new);}
 }
 static class Flying extends EntityRenderer<Knife>{
  final ItemStack stack=Knife.ITEM.get().getDefaultInstance();
  Flying(EntityRendererProvider.Context context){super(context);}
  public ResourceLocation getTextureLocation(Knife k){return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;}
  @Override public void render(Knife k,float yaw,float dt,PoseStack m,MultiBufferSource sink,int light){
   var mc=Minecraft.getInstance();var cam=mc.gameRenderer.getMainCamera();
   double range=cam.getPosition().distanceTo(k.getPosition(dt));
   if(range<.64)return;
   var v=k.getDeltaMovement();float t=k.tickCount+dt;
   m.pushPose();
   m.mulPose(Axis.YP.rotation((float)Math.atan2(v.x,v.z)));
   m.mulPose(Axis.XP.rotationDegrees(90-(float)Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()))+t*61));
   m.mulPose(Axis.YP.rotationDegrees(31));
   float size=(float)Math.min(.77,.19*range);
   m.scale(size,size,size);
   Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.NONE,Math.max(light,0xe000e0),OverlayTexture.NO_OVERLAY,m,sink,k.level(),0);
   m.popPose();
   if(range<1.6)return;
   var b=sink.getBuffer(RenderType.lightning());
   for(int i=-1;i<=1;i++){
    Vec3 a=v.normalize().scale(-.08),end=v.normalize().scale(i==0?-1.22:-.8);
    double y=i*.066;
    b.addVertex(m.last(),(float)a.x,(float)(a.y+y-.017),(float)a.z).setColor(255,201,109,155);
    b.addVertex(m.last(),(float)a.x,(float)(a.y+y+.017),(float)a.z).setColor(255,251,189,207);
    b.addVertex(m.last(),(float)end.x,(float)(end.y+y+.004),(float)end.z).setColor(120,210,255,0);
    b.addVertex(m.last(),(float)end.x,(float)(end.y+y-.004),(float)end.z).setColor(120,210,255,0);
   }
  }
 }
}
