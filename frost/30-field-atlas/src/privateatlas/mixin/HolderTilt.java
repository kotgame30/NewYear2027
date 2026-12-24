package privateatlas.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import privateatlas.FolioClient;

/** Keep the readable part of a two-handed atlas above the hotbar at normal walking pitch. */
@Mixin(ItemInHandRenderer.class)
abstract class HolderTilt {
    @Inject(method="calculateMapTilt",at=@At("RETURN"),cancellable=true)
    private void frost$raiseOnlyTheAtlas(float pitch,CallbackInfoReturnable<Float> ci){
        var m=Minecraft.getInstance();var p=m.player;
        if(p!=null&&p.getOffhandItem().isEmpty()&&FolioClient.renderHeld(p.getMainHandItem())){
            float limit=m.getWindow().getGuiScaledHeight()<=260?.116f:.173f;
            ci.setReturnValue(ci.getReturnValueF()*limit);
        }
    }
}
