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
public class CounterView {
 static int id=-1;
 static long start,end,swing=-100;
 static int delay;
 static boolean gold;
 static void receive(Shadow.Fx f){
  var p=Minecraft.getInstance().player;if(p==null)return;
  id=f.id();start=p.level().getGameTime();end=start+Math.abs(f.ticks());gold=f.ticks()>0;
  p.getPersistentData().putLong("fwReplyEnd",gold?end:0);
  p.getPersistentData().putInt("fwReplyId",id);
 }
 @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){
  e.enqueueWork(()->BetterCombatClientEvents.ATTACK_START.register((p,h)->{
   if(!Counter.cut(h.attack()))return;
   swing=p.level().getGameTime();delay=Math.max(1,Math.round((float)(PlayerAttackHelper.getAttackCooldownTicksCapped(p)*h.upswingRate())));
  }));
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide()){id=-1;swing=-100;}}
 @SubscribeEvent public static void hand(RenderHandEvent e){
  var p=Minecraft.getInstance().player;if(p==null)return;
  float t=p.level().getGameTime()-swing+e.getPartialTick()-delay;
  if(t>6||t< -delay)return;
  float k=Indicator.ease((t+delay)/Math.max(1,delay))*(1-Indicator.ease(t/5));
  if(e.getHand()==net.minecraft.world.InteractionHand.OFF_HAND)e.getPoseStack().translate(-.08*k,-.14*k,.06*k);
  else e.getPoseStack().translate(0,.045*k,-.06*k);
 }
}
