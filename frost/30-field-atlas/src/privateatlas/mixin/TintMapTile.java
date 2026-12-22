package privateatlas.mixin;

import hunternif.mc.impl.atlas.client.SubTile;
import hunternif.mc.impl.atlas.client.texture.TileTexture;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import privateatlas.MapPigments;

@Mixin(value = TileTexture.class, remap = false)
abstract class TintMapTile {
    @Inject(method = "drawSubTile", at = @At("HEAD"), cancellable = true)
    private void frostAtlas$paint(GuiGraphics graphics, SubTile tile, int size, CallbackInfo callback) {
        var texture = (TileTexture) (Object) this;
        if (MapPigments.draw(graphics, texture, tile, size)) callback.cancel();
    }
}
