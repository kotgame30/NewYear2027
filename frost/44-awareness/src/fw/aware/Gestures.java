package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import com.mojang.math.Axis;
import java.util.*;
import static java.lang.Math.*;
import static fw.aware.BladeFilm.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class Gestures {
 record Action(long tick,boolean off,int kind){}
 static final Map<Integer,Action> actions=new HashMap<>();
 static void clear(){actions.clear();}
 static void release(Reactions.Burst m,long now){
  actions.values().removeIf(x->x.tick+12<=now);
  actions.put(m.target(),new Action(now,m.radius()==1,m.kind()));
 }
 static int side(LivingEntity x,boolean off){return x.getMainArm()==HumanoidArm.RIGHT^off?1:-1;}
 static double drink(LivingEntity x){
  int k=Alchemy.id(x.getUseItem());
  return x.isUsingItem()&&k>=0&&k<8?clamp(x.getTicksUsingItem()+(double)Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false),0.,24.):-1;
 }
 public static void pose(PlayerModel<?> m,LivingEntity x){
  if(!(x instanceof net.minecraft.world.entity.player.Player)||x.isSleeping()||x.isSwimming()||x.isFallFlying()||!x.isAlive())return;
  double t=drink(x);
  if(t>0){
   sip(m,side(x,x.getUsedItemHand()==InteractionHand.OFF_HAND),t);
  }else if(!x.isUsingItem()){
   var action=actions.get(x.getId());if(action==null)return;
   var held=x.getItemInHand(action.off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
   if(!held.isEmpty()&&Alchemy.id(held)!=action.kind)return;
   double age=SteelHud.clock()-action.tick;if(age>=12||age<0)return;
   toss(m,side(x,action.off),age);
  }
 }
 static void sip(PlayerModel<?> m,int sign,double t){
  double r=gate(t,0,6.4)*(1-gate(t,18.,23.9)),tilt=gate(t,4,9)*(1-gate(t,16.,22.2));
  var arm=sign==1?m.rightArm:m.leftArm;
  arm.xRot=PourView.mix(arm.xRot,-1.69-.17*tilt+.031*cos(t*1.3)+m.head.xRot*.61,r);
  arm.yRot=PourView.mix(arm.yRot,-sign*.46+m.head.yRot*.4,r);
  arm.zRot=PourView.mix(arm.zRot,-sign*.087,r);
  m.head.xRot-=(.15+.05*sin(t*.99))*tilt;m.body.xRot-=.071*tilt;
  m.hat.copyFrom(m.head);m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);m.jacket.copyFrom(m.body);
 }
 static void toss(PlayerModel<?> m,int sign,double t){
  double strike=gate(t,-.94,1.40)*(1-gate(t,2.1,9.7)),reset=gate(t,3.8,7.8)*(1-gate(t,7.8,12));
  var arm=sign>0?m.rightArm:m.leftArm;var off=sign>0?m.leftArm:m.rightArm;
  arm.xRot=PourView.mix(arm.xRot,-1.73+.129*t,strike);
  arm.zRot-=sign*.18*strike;
  arm.yRot-=sign*(.09+.033*t)*strike;off.xRot+=.23f*strike;
  m.body.xRot+=.139*strike-.024*reset;m.body.yRot+=sign*(.21*strike-.079*reset);
  m.head.xRot-=.044*strike;
  m.hat.copyFrom(m.head);m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);m.jacket.copyFrom(m.body);
 }
 @SubscribeEvent public static void hand(RenderHandEvent e){
  var p=Minecraft.getInstance().player;if(p==null)return;
  boolean off=e.getHand()==InteractionHand.OFF_HAND;
  int sign=side(p,off);double t=drink(p);
  if(FlaskHands.hand(e,p,sign))return;
  var mat=e.getPoseStack();
  if(t>=0&&p.getUsedItemHand()==e.getHand()){
   double d=gate(t,0,6.2)*(1-gate(t,17.4,22)),flow=d*sin(t*1.12);
   mat.translate(-.024*sign*d,.009*flow,.022*d);
   mat.mulPose(Axis.ZP.rotationDegrees((float)(sign*(4*d+1.24*flow))));
  }
 }
}
