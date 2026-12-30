package fw.aware.mixin;
import fw.aware.StepView;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=PlayerModel.class,remap=false)
abstract class StepPose {
 @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
 private void frosteye$stride(LivingEntity x,float walk,float amount,float time,float yaw,float pitch,CallbackInfo ci){
  fw.aware.SteelPose.pose((PlayerModel<?>)(Object)this,x,amount);
  fw.aware.GuardView.pose((PlayerModel<?>)(Object)this,x,time);fw.aware.CrushView.pose((PlayerModel<?>)(Object)this,x);StepView.pose((PlayerModel<?>)(Object)this,x);fw.aware.ThrowView.pose((PlayerModel<?>)(Object)this,x);
  fw.aware.SpellView.pose((PlayerModel<?>)(Object)this,x);
  fw.aware.Gestures.pose((PlayerModel<?>)(Object)this,x);
  fw.aware.PourView.pose((PlayerModel<?>)(Object)this,x);
  fw.aware.DefenseView.pose((PlayerModel<?>)(Object)this,x,amount);
  fw.aware.BowHands.pose((PlayerModel<?>)(Object)this,x,amount);
  fw.aware.ChapterPose.model((PlayerModel<?>)(Object)this,x,amount);
 }
}
