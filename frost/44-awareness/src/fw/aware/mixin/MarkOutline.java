package fw.aware.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=Minecraft.class,remap=false)
abstract class MarkOutline {
 @Inject(method="shouldEntityAppearGlowing",at=@At("HEAD"),cancellable=true)
 private void frosteye$outline(Entity e,CallbackInfoReturnable<Boolean> ci){
  if(fw.aware.MarkView.marked(e))ci.setReturnValue(true);
 }
}
