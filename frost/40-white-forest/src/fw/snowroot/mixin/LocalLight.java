package fw.snowroot.mixin;

import fw.snowroot.Nights;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LightTexture.class)
abstract class LocalLight {
    @ModifyArg(method="updateLightTexture", at=@At(value="INVOKE",
        target="Lnet/minecraft/client/renderer/DimensionSpecialEffects;adjustLightmapColors(Lnet/minecraft/client/multiplayer/ClientLevel;FFFFIILorg/joml/Vector3f;)V"),
        index=7,remap=false,require=1)
    private Vector3f forest$inside(ClientLevel world,float tick,float darken,float flicker,float daylight,
            int block,int sky,Vector3f rgb) {
        return Nights.sample(world,block,sky,rgb);
    }
}
