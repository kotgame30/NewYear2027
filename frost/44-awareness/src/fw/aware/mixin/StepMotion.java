package fw.aware.mixin;
import fw.aware.StepView;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=LocalPlayer.class,remap=false)
abstract class StepMotion {
 @ModifyVariable(method="move",at=@At("HEAD"),argsOnly=true)
 private Vec3 frosteye$dash(Vec3 delta,MoverType type,Vec3 incoming){
  return type==MoverType.SELF?StepView.move((LocalPlayer)(Object)this,delta):delta;
 }
 @Inject(method="move",at=@At("RETURN"))
 private void frosteye$settle(MoverType type,Vec3 delta,CallbackInfo ci){
  if(type==MoverType.SELF)StepView.after((LocalPlayer)(Object)this);
 }
}
