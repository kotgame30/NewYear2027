package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import net.minecraft.world.entity.LivingEntity;
import fw.aware.FirearmView;
import com.tacz.guns.client.sound.SoundPlayManager;
@Mixin(value=SoundPlayManager.class,remap=false)
abstract class GunFoley {
    // Match standalone mechanical tracks to the accelerated hand animation.
    // Keyframe-based foley already follows GunMotion and isn't retimed here.
    @ModifyArgs(method="playReloadSound",at=@At(value="INVOKE",target="Lcom/tacz/guns/client/sound/SoundPlayManager;playClientSound(Lnet/minecraft/world/entity/Entity;Lcom/tacz/guns/client/resource/pojo/display/SoundData;FFI)Lcom/tacz/guns/client/sound/GunSoundInstance;"))
    private static void frosteye$reload(Args args){
        if(args.get(0) instanceof LivingEntity entity){
            float pitch=args.get(3);args.set(3,pitch/FirearmView.reloadScale(entity));
        }
    }
    @ModifyArgs(method="playDrawSound",at=@At(value="INVOKE",target="Lcom/tacz/guns/client/sound/SoundPlayManager;playClientSound(Lnet/minecraft/world/entity/Entity;Lcom/tacz/guns/client/resource/pojo/display/SoundData;FFI)Lcom/tacz/guns/client/sound/GunSoundInstance;"))
    private static void frosteye$draw(Args args){
        if(args.get(0)==net.minecraft.client.Minecraft.getInstance().player){
            float pitch=args.get(3);args.set(3,pitch/FirearmView.duration("draw"));
        }
    }
}
