package privateatlas.mixin;

import hunternif.mc.impl.atlas.client.OverlayRenderer;
import hunternif.mc.impl.atlas.client.SubTile;
import hunternif.mc.impl.atlas.client.TileTextureMap;
import hunternif.mc.impl.atlas.client.texture.ITexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import privateatlas.HandInk;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import privateatlas.MapPigments;
import privateatlas.FolioClient;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = OverlayRenderer.class, remap = false)
abstract class TintHeldMap {
    @Inject(method="drawOverlay",at=@At("HEAD"),cancellable=true)
    private void frost$onlyHeld(com.mojang.blaze3d.vertex.PoseStack pose,net.minecraft.client.renderer.MultiBufferSource batch,
                                int light,net.minecraft.world.item.ItemStack stack,CallbackInfo ci){
        if(!FolioClient.renderHeld(stack)){ci.cancel();return;}
        var p=net.minecraft.client.Minecraft.getInstance().player;
        if(p.getOffhandItem().isEmpty()){
            float f=.705f+.245f*net.minecraft.util.Mth.clamp(p.getXRot()/60,0,1);
            pose.translate(232*(1-f),163*(1-f),0);
            pose.scale(f,f,1);
        }
    }
    @Inject(method="drawTiles",at=@At("HEAD"),cancellable=true)
    private void frost$cave(MultiBufferSource batch,PoseStack pose,int id,int light,CallbackInfo ci){
        if(HandInk.cave())ci.cancel();
    }
    @Inject(method="drawMarkers",at=@At("HEAD"),cancellable=true)
    private void frost$noPublicMarkers(MultiBufferSource batch,PoseStack pose,int id,int light,CallbackInfo ci){
        ci.cancel();
    }
    @Inject(method="drawPlayer",at=@At("HEAD"),cancellable=true)
    private void frost$guide(MultiBufferSource batch,PoseStack pose,int light,CallbackInfo ci){
        HandInk.draw(batch,pose,light);ci.cancel();
    }
    @Redirect(method = "drawTiles", at = @At(value = "INVOKE",
            target = "Lhunternif/mc/impl/atlas/client/TileTextureMap;getTexture(Lhunternif/mc/impl/atlas/client/SubTile;)Lhunternif/mc/impl/atlas/client/texture/ITexture;"))
    private ITexture frostAtlas$paintHeldMap(TileTextureMap textures, SubTile tile) {
        return MapPigments.textureFor(textures.getTexture(tile), tile);
    }
}
