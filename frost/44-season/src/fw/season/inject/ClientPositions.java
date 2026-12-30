package fw.season.inject;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.commands.SharedSuggestionProvider.TextCoordinates;
import java.util.Collection;
import java.util.List;

@Mixin(ClientSuggestionProvider.class)
abstract class ClientPositions {
    @Inject(method={"getRelevantCoordinates","getAbsoluteCoordinates"},at=@At("HEAD"),cancellable=true)
    private void season$complete(CallbackInfoReturnable<Collection<TextCoordinates>> event){
        var p=Minecraft.getInstance().player;
        if(p!=null&&p.isReducedDebugInfo())event.setReturnValue(List.of());
    }
}
