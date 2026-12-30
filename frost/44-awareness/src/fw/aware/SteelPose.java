package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.bettercombat.api.client.BetterCombatClientEvents;
import net.bettercombat.logic.PlayerAttackHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import com.mojang.math.Axis;
import java.util.*;
import static fw.aware.SteelPaint.*;

/** Footwork and follow-through layered on top of Better Combat. Don't rotate
 * the player's camera, warp the aim, or replace BC's upper-body animation. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class SteelPose {
 record Beat(int kind,int sign,long start,int lead) {
  long contact(){return start+lead;}
 }
 static final Map<Integer,Beat> beats=new HashMap<>();
 static final Map<Integer,Long> landing=new HashMap<>();
 static final Map<Integer,Long> brace=new HashMap<>();
 static void clear(){beats.clear();landing.clear();brace.clear();}
 static void trim(long now){
  beats.values().removeIf(x->now-x.contact()>10);
  landing.values().removeIf(t->now-t>10);
  brace.values().removeIf(t->now-t>7);
 }
 static void remote(Steel fx,long now){
  if(fx.variant()==0){beats.remove(fx.owner());return;}
  int code=Math.abs(fx.variant()),kind=code>>5,lead=code&31;
  if(kind<9||kind>18||lead==0)return;
  var beat=new Beat(kind,Integer.signum(fx.variant()),now,lead);
  beats.put(fx.owner(),beat);
  if(kind==15||kind==16){
   var x=Minecraft.getInstance().level.getEntity(fx.owner());
   if(x instanceof LivingEntity p){
    boolean off=(p.getMainArm()==HumanoidArm.RIGHT)!=(fx.variant()>0);
    DuetView.arcs.add(new DuetView.Arc(fx.owner(),beat.contact(),off,kind==16));
   }
  }
 }
 @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){
  e.enqueueWork(()->BetterCombatClientEvents.ATTACK_START.register((p,h)->{
   if(h==null||p!=Minecraft.getInstance().player)return;
   beats.remove(p.getId());
   if(!Shadow.blade(p))return;
   var a=h.attack();
   int kind=Lunge.thrust(a)?13:Counter.cut(a)?14:Duet.cut(a)?15:Rhythm.fast(a)?16:
    HeavyView.accent(h);
   int sign=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
   if(h.isOffHand()||kind==17&&a.animation().endsWith("left"))sign=-sign;
   int delay=Math.clamp(Math.round(PlayerAttackHelper.getAttackCooldownTicksCapped(p)*h.upswingRate()),1,30);
   beats.put(p.getId(),new Beat(kind,sign,p.level().getGameTime(),delay));
  }));
 }
 private static float pulse(double t,double a,double b,double c){
  b=Math.max(a+.33,b);
  return (float)(ease((t-a)/(b-a))*(1-ease((t-b)/(c-b))));
 }
 public static void pose(PlayerModel<?> m,LivingEntity x,float walkAmount){
  if(!(x instanceof Player)||x.isPassenger()||x.isSwimming()||x.isFallFlying()||x.isSleeping()||!x.isAlive())return;
  int id=x.getId();
  var beat=beats.get(id);
  var cross=CrossView.cuts.get(x);var spin=WhirlView.spins.get(x);
  Long ice=FrostArcView.swing.get(id),land=landing.get(id),held=brace.get(id);
  if((beat==null&&cross==null&&spin==null&&ice==null&&land==null&&held==null)||x.isBlocking())return;
  var step=StepView.steps.get(id);
  if(step!=null&&step.age()<step.length-1)return;
  double now=SteelHud.clock();
  int hand=x.getMainArm()==HumanoidArm.RIGHT?1:-1;
  float press=0,turn=0,stance=0,width=0,bank=0;
  if(land!=null){
   double t=now-land;
   float load=pulse(t,-.6,1.5,7.6),settle=pulse(t,4.2,6.6,10);
   press+=.245f*load-.043f*settle;stance+=hand*.34f*load;width+=.18f*load;
  }
  if(held!=null){
   float power=pulse(now-held,-.3,1.1,6.5);
   press-=.095f*power;stance-=hand*.14f*power;width+=.14f*power;
  }
  if(beat!=null&&Shadow.blade((Player)x)&&!x.isUsingItem()){
   double t=now-beat.contact();
   float wind=pulse(t,-beat.lead(),-1.6,.65),cut=pulse(t,-1.7,.76,6.8),late=pulse(t,2.1,4.6,9.3);
   int side=beat.sign();
   switch(beat.kind()){
    case 13 -> {press+=.185f*cut-.058f*wind-.024f*late;stance+=side*(.42f*cut-.12f*wind);turn+=side*.094f*cut;}
    case 14 -> {press+=.19f*wind-.113f*cut;turn+=side*.158f*(cut-wind);stance+=side*(.27f*wind+.19f*cut);width+=.13f*wind;}
    case 15 -> {
     float riposte=pulse(t,3.8,6.3,10);
     turn+=side*.133f*(wind-cut+riposte);stance+=side*.25f*(cut-.78f*riposte);press+=.12f*(cut+riposte);
    }
    case 17,18 -> {
     boolean down=beat.kind()==18;
     press+=(down?.235f:.11f)*cut-.088f*wind-.035f*late;
     turn+=side*(down?.045f:.162f)*(wind-cut);
     width+=.18f*(cut+.69f*wind);stance+=side*(.21f*cut-.12f*wind);
    }
    default -> {float fast=beat.kind()==16?1.5f:1;press+=.074f*cut*fast;turn+=side*.061f*(wind-cut);stance+=side*.114f*cut*fast;}
   }
  }
  if(cross!=null){
   double t=now-cross.start();
   float load=pulse(t,.8,6.8,10),left=pulse(t,7.3,9.2,12.4),right=pulse(t,9.3,11.45,17.1);
   press+=.147f*(left+right)-.066f*load;turn+=hand*.162f*(right-left);
   stance+=hand*.26f*(left-.62f*right);width+=.164f*load+.112f*right;
  }
  if(spin!=null){
   double t=now-spin.start();
   float load=pulse(t,2,9.9,14),turning=pulse(t,10.5,13.8,17.9),plant=pulse(t,14,16.3,20);
   press+=.119f*load+.125f*plant;bank+=hand*.091f*turning;
   width+=.161f*load+.18f*plant;stance+=hand*(.19f*load+.29f*plant-.206f*turning);
  }
  if(ice!=null){
   double t=now-ice;
   float wind=pulse(t,.4,5.9,8.6),send=pulse(t,6.5,8.4,15.2);
   press+=.126f*send-.054f*wind;turn+=hand*.122f*(wind-send);stance+=hand*.241f*send;
  }
  // Fade stance into genuine walking so no foot is locked in mid-air.
  float ground=x.onGround()?(float)(1-.76*sat(walkAmount*1.7)):0;
  if(x.isCrouching())ground*=.45f;
  stance*=ground;width*=ground;
  m.body.xRot+=press;m.body.yRot+=turn;m.body.zRot+=bank;
  m.head.xRot-=.33f*press;m.head.zRot-=.48f*bank;
  m.leftLeg.xRot+=stance;m.rightLeg.xRot-=stance;
  m.leftLeg.zRot+=width;m.rightLeg.zRot-=width;
  m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);
  m.jacket.copyFrom(m.body);m.hat.copyFrom(m.head);
 }
 // Player Animator uses a separate third-person model pass for the local
 // weapon. Changing a first-person item transform alone cannot move that hilt.
 @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
 public static void first(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e){
  if(!dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode.isFirstPersonPass())return;
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||p!=e.getEntity()||!p.getMainHandItem().is(Pierce.CLAYMORE.get())||!mc.options.getCameraType().isFirstPerson())return;
  var beat=beats.get(p.getId());
  var vault=CrushView.motions.get(p.getId());
  if(vault==null&&(beat==null||beat.kind()<17))return;
  double now=SteelHud.clock();
  double t=now-(vault==null?beat.contact():vault.tick()+11);
  double fade=ease((t+(vault==null?beat.lead():11))/3)*(1-ease((t-4)/5.7));
  var cam=mc.gameRenderer.getMainCamera();
  var along=new net.minecraft.world.phys.Vec3(cam.getLookVector());
  var up=new net.minecraft.world.phys.Vec3(cam.getUpVector());
  double heft=vault==null?0:ease((t+10)/3)*(1-ease((t+1)/4.5));
  var shift=along.scale((.37+.065*heft)*fade).subtract(up.scale(.088*fade))
   .subtract(new net.minecraft.world.phys.Vec3(cam.getLeftVector()).scale((p.getMainArm()==HumanoidArm.RIGHT?1:-1)*.177*heft));
  e.getPoseStack().translate(shift.x,shift.y,shift.z);
 }
 @SubscribeEvent public static void hand(RenderHandEvent e){
  var p=Minecraft.getInstance().player;
  if(p==null||p.isUsingItem()||!p.isAlive()||!Shadow.blade(p))return;
  int id=p.getId();double now=SteelHud.clock();
  var beat=beats.get(id);var land=landing.get(id);var held=brace.get(id);
  if(e.getHand()==InteractionHand.MAIN_HAND&&p.getMainHandItem().is(Pierce.CLAYMORE.get())&&beat!=null&&beat.kind()>=17){
   double t=now-beat.contact();
   double pressure=pulse(t,-beat.lead(),.32,8.5);
   e.getPoseStack().translate(0,-.055*pressure,-.229*pressure);
  }
  if(beat==null&&land==null&&held==null)return;
  double kick=0,roll=0,pitch=0;
  if(held!=null)kick+=.76*pulse(now-held,-.2,1.2,5.8);
  if(land!=null){
   double t=now-land;
   kick+=pulse(t,-.3,1.7,6.2)-.21*pulse(t,4.3,5.9,9.8);
   pitch-=kick*4;
  }
  if(beat!=null&&beat.kind()>=15){
   double t=now-beat.contact();boolean main=e.getHand()==InteractionHand.MAIN_HAND;
   if(beat.kind()==15||beat.kind()==16){
    double part=beat.kind()==15&&!main?t-6:t;
    roll=(main?1:-1)*beat.sign()*(4*pulse(part,-3,-1,1)-2*pulse(part,-1,.7,4.3));
    kick+=.24*pulse(part,0,1.3,4.1);
   }else{
    kick+=.58*pulse(t,.1,1.4,6.9);
    pitch+=3.8*pulse(t,-beat.lead(),-2.2,.3)-2.4*kick;
   }
  }
  if(kick==0&&roll==0&&pitch==0)return;
  var q=e.getPoseStack();
  q.translate(0,-.045*kick,.058*kick);
  q.mulPose(Axis.XP.rotationDegrees((float)pitch));q.mulPose(Axis.ZP.rotationDegrees((float)roll));
 }
}
