package fw.aware.mixin;

import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import fw.aware.FirearmView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep TaCZ in charge of the ammo, fire mode, icon, toggles and text. */
@Mixin(value=GunHudOverlay.class,remap=false)
abstract class GunReadout {
    // TaCZ 1.2.0-hotfix2 stores the GUI height once in local 4.
    @ModifyVariable(method="render",at=@At("STORE"),index=4)
    private int frosteye$clearBars(int height,GuiGraphics g,DeltaTracker partial){
        return height-FirearmView.lift(g);
    }

    // Only reached when the native overlay is enabled and has valid display data.
    @Inject(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V",ordinal=0))
    private void frosteye$contrast(GuiGraphics g,DeltaTracker partial,CallbackInfo ci){
        FirearmView.readout(g);
    }
}
