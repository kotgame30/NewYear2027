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
public final class WhirlView {
 record Spin(long start,Vec3 front,int sign,double radius){}
 static final java.util.Map<net.minecraft.world.entity.LivingEntity,Spin> spins=new java.util.WeakHashMap<>();
 static void receive(Shadow.Fx fx){
  var l=Minecraft.getInstance().level;
  if(l==null||!(l.getEntity(fx.id()) instanceof net.minecraft.world.entity.LivingEntity p)
      ||!(p instanceof net.bettercombat.client.animation.PlayerAttackAnimatable a))return;
  if(fx.ticks()==0){spins.remove(p);a.stopAttackAnimation(2);return;}
  spins.put(p,new Spin(l.getGameTime(),Vec3.directionFromRotation(0,p.getYRot()),
   p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?-1:1,2+fx.ticks()*.5));
  a.playAttackAnimation("bettercombat:two_handed_spin",net.bettercombat.logic.AnimatedHand.TWO_HANDED,20,.5f);
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())spins.clear();}
 @SubscribeEvent public static void input(InputEvent.InteractionKeyMappingTriggered e){
  var p=Minecraft.getInstance().player;var s=spins.get(p);
  if(e.isAttack()&&s!=null&&p.level().getGameTime()-s.start<20){e.setCanceled(true);e.setSwingHand(false);}
 }
 static Vec3 point(Spin s,Vec3 center,double u,double radius){
  double a=(2*Math.PI*u-1.24)*s.sign;
  return center.add(s.front.yRot((float)a).scale(radius)).add(0,.19*Math.cos(a+.6),0);
 }
}
