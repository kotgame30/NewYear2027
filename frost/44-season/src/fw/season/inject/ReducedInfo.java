package fw.season.inject;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import java.util.ArrayList;
import java.util.List;

@Mixin(DebugScreenOverlay.class)
abstract class ReducedInfo {
    @Inject(method="getGameInformation",at=@At("RETURN"),cancellable=true)
    private void season$reduced(CallbackInfoReturnable<List<String>> event){
        var p=Minecraft.getInstance().player;
        if(p==null || !p.isReducedDebugInfo())return;
        var lines=new ArrayList<>(event.getReturnValue());
        lines.removeIf(s->s.startsWith("Chunk-relative:")||s.startsWith("Chunk:")||s.startsWith("XYZ:")||
            s.startsWith("Block:")||s.startsWith("Targeted Block:")||s.startsWith("Targeted Fluid:"));
        event.setReturnValue(lines);
    }
}
