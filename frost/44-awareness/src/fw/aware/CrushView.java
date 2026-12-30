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
public final class CrushView {
 static final class Flight {
  Vec3 origin,dir;double length;int tick;boolean stopped;
  Flight(Vec3 start,Vec3 v){origin=start;dir=v.normalize();length=v.length();}
 }
 static Flight flight;
 record Motion(long tick,Vec3 dir){}
 static final java.util.Map<Integer,Motion> motions=new java.util.HashMap<>();
 static void receive(Crush.Frame f){
  var mc=Minecraft.getInstance();var l=mc.level;if(l==null)return;
  var x=l.getEntity(f.id());
  if(!(x instanceof net.minecraft.world.entity.player.Player p)||!(p instanceof net.bettercombat.client.animation.PlayerAttackAnimatable a))return;
  if(f.kind()==1){
   if(p==mc.player){
    StepView.steps.remove(f.id());flight=new Flight(p.position(),f.v());
    p.setDeltaMovement(0,.42,0);
   }
   motions.put(f.id(),new Motion(l.getGameTime(),f.v().normalize()));
   boolean heavy=Heavy.blade(PlayerAttackHelper.getCurrentAttack(p,0));
   a.playAttackAnimation(heavy?"frosteye:north_vault":"frosteye:north_vault_one",
    heavy?net.bettercombat.logic.AnimatedHand.TWO_HANDED:net.bettercombat.logic.AnimatedHand.MAIN_HAND,23,.52f);
   return;
  }
  if(p==mc.player)flight=null;
  if(f.kind()==0){motions.remove(f.id());a.stopAttackAnimation(2);return;}
  SteelView.land(p,f.v(),f.kind()==3);
 }
 static Vec3 move(net.minecraft.client.player.LocalPlayer p,Vec3 delta){
  var f=flight;
  if(!p.isAlive()||p.isPassenger()||p.isInWaterOrBubble()||p.isInLava()||f.tick>=15||delta.horizontalDistance()>.32||delta.y>.5){
   flight=null;return delta;
  }
  double u=Math.min(1,++f.tick/11.);
  double travel=f.length*(u-.42*Math.sin(2*Math.PI*u)/(2*Math.PI));
  double step=Math.clamp(travel-p.position().subtract(f.origin).dot(f.dir),0,.68);
  if(!f.stopped){
   var box=p.getBoundingBox().move(f.dir.scale(step)).move(0,f.origin.y-p.getY(),0);
   if((!Dash.free(p,box)&&!Dash.free(p,box.move(0,.5,0)))||!p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,box.inflate(.26,0,.26),v->v!=p&&v.isAlive()&&!v.isSpectator()&&v.isPickable()).isEmpty())f.stopped=true;
  }
  return f.dir.scale(f.stopped?0:step).add(0,delta.y,0);
 }
 static void after(net.minecraft.client.player.LocalPlayer p){
  p.setDeltaMovement(p.getDeltaMovement().multiply(0,1,0));
  if(p.horizontalCollision)flight.stopped=true;
  if(flight.tick>2&&p.onGround())flight=null;
 }
 public static void pose(net.minecraft.client.model.PlayerModel<?> m,net.minecraft.world.entity.LivingEntity x){
  var s=motions.get(x.getId());if(s==null)return;
  float t=x.level().getGameTime()-s.tick+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
  if(t>12)return;
  float k=Indicator.ease(t/4)*(1-Indicator.ease((t-7)/5));
  m.leftLeg.xRot+=.87f*k;m.rightLeg.xRot-=.76f*k;
  m.leftLeg.zRot+=.17f*k;m.rightLeg.zRot-=.17f*k;
  m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide()){flight=null;motions.clear();}}
 @SubscribeEvent public static void input(InputEvent.InteractionKeyMappingTriggered e){
  if(flight!=null&&e.isAttack()){e.setCanceled(true);e.setSwingHand(false);}
 }
}
