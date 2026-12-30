package fw.season.inject;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Hide the generated mark caption only in reduced-debug mode.
 * Do not change map data, hand-written labels, zoom targets or the compass. */
@Pseudo
@Mixin(targets="northatlas.AtlasScreen", remap=false)
abstract class AtlasPrivacy {
    @ModifyArg(method="editPanel", at=@At(value="INVOKE", ordinal=1,
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"),
        index=1, require=0)
    private String season$editor(String line) {
        var p=Minecraft.getInstance().player;
        return p!=null && p.isReducedDebugInfo() && line!=null &&
            line.matches("X -?[0-9]+ / Z -?[0-9]+") ? "" : line;
    }
}
