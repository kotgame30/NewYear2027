package fw.aware.mixin;
import fw.aware.DefenseDamage;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** The roof volley is ray-traced by the Lynx and has no Arrow entity. */
@Pseudo @Mixin(targets="fw.lynx.Lynx",remap=false)
abstract class Rooftop implements DefenseDamage.Splash {
    @Shadow public abstract String clip();
    public boolean frosteye$area(){return switch(clip()){
        case "flurry","draw_ice","bell","rim"->true;
        default->false;
    };}
    @ModifyArg(method="hunt",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),index=0)
    private DamageSource frosteye$roof(DamageSource source){return DefenseDamage.bolt(source);}
}
