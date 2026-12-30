package fw.season.inject;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

@Mixin(KeyboardHandler.class)
abstract class DebugKeys {
    @Inject(method="handleDebugKeys",at=@At("HEAD"),cancellable=true)
    private void season$debug(int key,CallbackInfoReturnable<Boolean> event){
        var p=Minecraft.getInstance().player;
        if(p!=null&&p.isReducedDebugInfo()&&(key==GLFW.GLFW_KEY_C||key==GLFW.GLFW_KEY_G||key==GLFW.GLFW_KEY_I))
            event.setReturnValue(true);
    }
}
