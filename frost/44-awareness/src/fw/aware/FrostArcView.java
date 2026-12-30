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
public final class FrostArcView {
 record Wave(Vec3 a,Vec3 d,long tick){}
 static final java.util.Map<Integer,Wave> flying=new java.util.HashMap<>();
 static final java.util.Map<Integer,Long> swing=new java.util.HashMap<>();
 static void receive(FrostArc.Frame f){
  var mc=Minecraft.getInstance();var l=mc.level;if(l==null)return;
  var x=l.getEntity(f.id());long t=l.getGameTime();
  if(f.kind()==1&&x instanceof net.bettercombat.client.animation.PlayerAttackAnimatable a){
   boolean heavy=x instanceof net.minecraft.world.entity.player.Player p&&Heavy.blade(PlayerAttackHelper.getCurrentAttack(p,0));
   a.playAttackAnimation(heavy?"frosteye:winter_pole":"frosteye:winter_edge",
    heavy?net.bettercombat.logic.AnimatedHand.TWO_HANDED:net.bettercombat.logic.AnimatedHand.MAIN_HAND,16,.5f);
   swing.put(f.id(),t);return;
  }
  if(f.kind()==0){
   if(x instanceof net.bettercombat.client.animation.PlayerAttackAnimatable a)a.stopAttackAnimation(2);
   swing.remove(f.id());
  }
  if(f.kind()==2){flying.put(f.id(),new Wave(f.pos(),f.dir(),t));return;}
  flying.remove(f.id());
  if(f.kind()<3)return;
  SteelView.receive(new Steel(f.id(),21,f.kind()==4?-1:0,f.pos(),f.dir()));
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide()){flying.clear();swing.clear();}}
 @SubscribeEvent public static void input(InputEvent.InteractionKeyMappingTriggered e){
  var p=Minecraft.getInstance().player;
  if(e.isAttack()&&p!=null&&p.level().getGameTime()-swing.getOrDefault(p.getId(),-100L)<16){e.setCanceled(true);e.setSwingHand(false);}
 }
}
