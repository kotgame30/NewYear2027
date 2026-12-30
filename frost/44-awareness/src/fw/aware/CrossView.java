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
public final class CrossView {
 record Cut(long start,Vec3 front,int sign){}
 static final java.util.Map<net.minecraft.world.entity.LivingEntity,Cut> cuts=new java.util.WeakHashMap<>();
 static void receive(Shadow.Fx fx){
  var l=Minecraft.getInstance().level;
  if(l==null||!(l.getEntity(fx.id()) instanceof net.minecraft.world.entity.LivingEntity p)
      ||!(p instanceof net.bettercombat.client.animation.PlayerAttackAnimatable a))return;
  if(fx.ticks()==0){cuts.remove(p);a.stopAttackAnimation(2);return;}
  cuts.put(p,new Cut(l.getGameTime(),p.getLookAngle(),
   p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1));
  a.playAttackAnimation("frosteye:split_cross",net.bettercombat.logic.AnimatedHand.TWO_HANDED,18,.5f);
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())cuts.clear();}
 @SubscribeEvent public static void input(InputEvent.InteractionKeyMappingTriggered e){
  var p=Minecraft.getInstance().player;var s=cuts.get(p);
  if(e.isAttack()&&s!=null&&p.level().getGameTime()-s.start<18){e.setCanceled(true);e.setSwingHand(false);}
 }
 static Vec3 edge(Vec3 center,Vec3 front,Vec3 axis,Vec3 up,int side,double u){
  double angle=1.09-2*u;
  return center.add(front.scale(1.86*Math.cos(angle))).add(axis.scale(side*1.52*Math.sin(angle))).add(up.scale(.87*Math.sin(angle)));
 }
}
