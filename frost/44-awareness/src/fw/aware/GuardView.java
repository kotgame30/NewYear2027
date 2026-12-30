package fw.aware;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import com.mojang.math.Axis;
import java.util.*;
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class GuardView {
 record Impact(long tick,float power,float side){}
 static final Map<LivingEntity,Impact> impacts=new WeakHashMap<>();
 static final ResourceLocation WALK=ResourceLocation.fromNamespaceAndPath("frosteye","shield_walk");
 static void receive(Shadow.Fx f){
  var l=Minecraft.getInstance().level;
  if(l!=null&&l.getEntity(f.id()) instanceof LivingEntity x)
   impacts.put(x,new Impact(l.getGameTime(),(f.ticks()/201)*.01f,(f.ticks()%201-100)*.01f));
 }
 @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){
  e.enqueueWork(()->net.bettercombat.api.client.BetterCombatClientEvents.ATTACK_START.register((p,h)->impacts.remove(p)));
 }
 @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
 public static void fov(net.neoforged.neoforge.client.event.ComputeFovModifierEvent e){
  var p=e.getPlayer();var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
  var mod=speed.getModifier(WALK);float base=p.getAbilities().getWalkingSpeed();
  if(mod==null||base<=0)return;
  double ratio=speed.getValue()/base;
  double cameraScale=Minecraft.getInstance().options.fovEffectScale().get();
  double extra=e.getFovModifier()*(ratio-ratio/(1+mod.amount()))/(1+ratio);
  e.setNewFovModifier((float)(e.getNewFovModifier()-extra*cameraScale));
 }
 static float brace(LivingEntity x,float dt){
  if(!x.isBlocking()||x.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(WALK)==null)return 0;
  return Indicator.ease((x.getTicksUsingItem()-5+dt)/3);
 }
 static float kick(LivingEntity x,Impact i,float dt){
  if(i==null)return 0;
  float t=x.level().getGameTime()-i.tick+dt;
  if(t<0||t>=9)return 0;
  return (.42f+i.power*.58f)*(Indicator.ease(t/1.35f)-1.15f*Indicator.ease((t-1.35f)/3.7f)+.15f*Indicator.ease((t-5)/4));
 }
 static float hand(LivingEntity x){return (x.getUsedItemHand()==InteractionHand.MAIN_HAND)==(x.getMainArm()==HumanoidArm.RIGHT)?1:-1;}
 public static void pose(PlayerModel<?> m,LivingEntity x,float time){
  float dt=Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
  float b=brace(x,dt);if(b<=0)return;
  var i=impacts.get(x);float k=kick(x,i,dt),s=hand(x),r=i==null?0:i.side*k;
  var a=s>0?m.rightArm:m.leftArm;var back=s>0?m.leftArm:m.rightArm;
  a.z+=1.55f*k-.55f*b;a.xRot-=.085f*b-.14f*k;a.yRot+=.16f*r;
  back.xRot-=.26f*b+.16f*k;back.zRot+=s*.12f*b;
  m.body.xRot+=.09f*b-.19f*k;m.body.yRot+=s*.16f*b+.18f*r;
  m.rightLeg.xRot-=s*(.22f*b+.09f*k);m.leftLeg.xRot+=s*(.22f*b+.09f*k);
  m.jacket.copyFrom(m.body);m.leftSleeve.copyFrom(m.leftArm);m.rightSleeve.copyFrom(m.rightArm);
  m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);
 }
 @SubscribeEvent public static void render(RenderHandEvent e){
  var p=Minecraft.getInstance().player;if(p==null)return;
  float dt=e.getPartialTick(),b=brace(p,dt);if(b<=0)return;
  var i=impacts.get(p);float k=kick(p,i,dt),s=hand(p),r=i==null?0:i.side*k;
  var a=e.getPoseStack();
  if(e.getHand()==p.getUsedItemHand()){
   a.translate(-s*.048*b-.05*r,.028*b-.048*k,.095*k-.025*b);
   a.mulPose(Axis.XP.rotationDegrees(-6*k));a.mulPose(Axis.ZP.rotationDegrees(8*r-s*3*k));
  }else{
   a.translate(-s*.035*b,-.062*b-.034*k,.04*k);
   a.mulPose(Axis.ZP.rotationDegrees(s*(7*b-4*k)));
  }
 }
}
