package fw.aware.mixin;

import java.util.UUID;
import fw.aware.FieldCompass;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Add only a fallback destination. Existing guides always own the Stop button. */
@Mixin(targets="privateatlas.FolioClient",remap=false)
abstract class FieldBearing {
    @Shadow @Final private boolean sheet;
    @Shadow @Final private boolean away;
    @Shadow private boolean archive;
    @Shadow private UUID guide;
    @Shadow abstract boolean present();
    @Inject(method="goal",at=@At("RETURN"),cancellable=true)
    private void seasonBearing(CallbackInfoReturnable<Object> reply){
        if(!FieldCompass.active()||sheet||away||archive||!present())return;
        Object target=FieldCompass.fallback(guide);
        if(target!=null&&reply.getReturnValue()==null)reply.setReturnValue(target);
    }
    @Inject(method="send(Ljava/lang/String;Lnet/minecraft/nbt/CompoundTag;)V",at=@At("HEAD"),cancellable=true)
    private void seasonStop(String op,CompoundTag data,CallbackInfo reply){
        if("stop".equals(op)&&!sheet&&!away&&!archive&&present()&&FieldCompass.fallback(guide)!=null){
            FieldCompass.stop();
            reply.cancel();
        }
    }
}
