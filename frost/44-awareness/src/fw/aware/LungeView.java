package fw.aware;
import net.bettercombat.api.client.BetterCombatClientEvents;
import net.bettercombat.logic.PlayerAttackHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class LungeView {
 static long start;
 static int delay;
 static boolean left;
 static Vec3 tip,base;
 @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){
  e.enqueueWork(()->{
   BetterCombatClientEvents.ATTACK_START.register((p,h)->{
    delay=0;tip=null;
    if(!Lunge.thrust(h.attack()))return;
    left=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT;
    delay=Math.max(1,Math.round((float)(PlayerAttackHelper.getAttackCooldownTicksCapped(p)*h.upswingRate())));
    start=p.level().getGameTime();
   });
   BetterCombatClientEvents.ATTACK_HIT.register((p,h,targets,cursor)->{
    if(delay>0&&Lunge.thrust(h.attack())){base=p.getEyePosition();tip=Lunge.trace(p).end();}
   });
  });
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide()){delay=0;tip=null;}}
 static float phase(float f){
  var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||delay==0)return 100;
  float t=mc.level.getGameTime()-start+f-delay;
  if(t>7||mc.player.isUsingItem()||!Shadow.blade(mc.player)||t<-.5&&!Lunge.armed(mc.player)){delay=0;return 100;}
  return t;
 }
 @SubscribeEvent public static void hand(RenderHandEvent e){
  if(e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
  float t=phase(e.getPartialTick());if(t>7)return;
  float wind=Indicator.ease((t+delay)/Math.max(1,delay*.58f))*(1-Indicator.ease((t+2)/2));
  float thrust=Indicator.ease((t+2)/2)*(1-Indicator.ease((t-.35f)/4.8f));
  float settle=Indicator.ease((t-1)/2)*(1-Indicator.ease((t-3)/4));
  int side=left?-1:1;
  e.getPoseStack().translate(side*(.034*wind-.065*thrust),-.035*wind+.016*thrust-.012*settle,.072*wind-.16*thrust+.022*settle);
  e.getPoseStack().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side*(5*wind-2*thrust+settle)));
 }
}
