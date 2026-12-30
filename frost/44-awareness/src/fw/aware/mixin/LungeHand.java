package fw.aware.mixin;
import fw.aware.Lunge;
import net.bettercombat.api.AttackHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo @Mixin(targets="net.bettercombat.logic.PlayerAttackHelper",remap=false)
abstract class LungeHand {
 @Inject(method="getCurrentAttack",at=@At("RETURN"),cancellable=true)
 private static void thrust(Player p,int combo,CallbackInfoReturnable<AttackHand> ci){
  var h=ci.getReturnValue();var jab=Lunge.hand(p,h);if(jab==h)jab=fw.aware.Rhythm.hand(p,h);if(jab!=h)ci.setReturnValue(jab);
 }
}
