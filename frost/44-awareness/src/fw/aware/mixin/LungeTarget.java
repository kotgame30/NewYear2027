package fw.aware.mixin;
import java.util.*;
import fw.aware.Lunge;
import net.bettercombat.api.WeaponAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo @Mixin(targets="net.bettercombat.client.collision.TargetFinder",remap=false)
abstract class LungeTarget {
 @Inject(method="findAttackTargets",at=@At("HEAD"),cancellable=true)
 private static void thrust(Player p,Entity cursor,WeaponAttributes.Attack attack,double range,CallbackInfoReturnable<List<Entity>> ci){
  if(fw.aware.Duet.cut(attack)){
   var x=fw.aware.Duet.target(p);var ids=new ArrayList<Entity>();if(x!=null)ids.add(x);ci.setReturnValue(ids);return;
  }
  if(fw.aware.Counter.cut(attack)){
   var x=Lunge.trace(p).victim();var ids=new ArrayList<Entity>();
   if(fw.aware.Counter.target(p,x)&&x.getId()==p.getPersistentData().getInt("fwReplyId"))ids.add(x);
   ci.setReturnValue(ids);return;
  }
  if(!Lunge.thrust(attack))return;
  var hit=Lunge.trace(p).victim();
  var result=new ArrayList<Entity>();if(hit!=null&&!p.isAlliedTo(hit)&&fw.aware.Melee.opponent(hit))result.add(hit);
  ci.setReturnValue(result);
 }
}
