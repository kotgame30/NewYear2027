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
public final class DuetView {
 record Arc(int player,long tick,boolean off,boolean quick){}
 static final java.util.List<Arc> arcs=new java.util.ArrayList<>();
 static void receive(Shadow.Fx f){
  var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
  if(f.kind()==11){mc.player.getPersistentData().putBoolean("fwDuet",f.ticks()==1);return;}
  if(mc.level.getEntity(f.id()) instanceof net.bettercombat.client.animation.PlayerAttackAnimatable a){
   a.playAttackAnimation("frosteye:duet_return",net.bettercombat.logic.AnimatedHand.OFF_HAND,10,.4f);
   arcs.add(new Arc(f.id(),mc.level.getGameTime()+f.ticks(),true,false));
  }
 }
 @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){
  e.enqueueWork(()->BetterCombatClientEvents.ATTACK_START.register((p,h)->{
   if(p==Minecraft.getInstance().player&&(Duet.cut(h.attack())||Rhythm.fast(h.attack()))){
    long delay=Math.max(1,Math.round(PlayerAttackHelper.getAttackCooldownTicksCapped(p)*h.upswingRate()));
    arcs.add(new Arc(p.getId(),p.level().getGameTime()+delay,h.isOffHand(),Rhythm.fast(h.attack())));
   }
  }));
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())arcs.clear();}
}
