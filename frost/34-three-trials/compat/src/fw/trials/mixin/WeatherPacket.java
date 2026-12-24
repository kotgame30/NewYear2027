package fw.trials.mixin;

import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Weather2 v2.8.7 keeps a reference to a live, nested tag in the record it sends.
 * Take one deep copy on construction, before the server thread hands the payload to
 * Netty. This does not change the codec or serialized data and leaves the jar intact.
 */
@Pseudo
@Mixin(targets="weather2.PacketNBTFromServer", remap=false)
abstract class WeatherPacket {
    @ModifyVariable(method="<init>(Lnet/minecraft/nbt/CompoundTag;)V",
        at=@At("HEAD"), argsOnly=true, ordinal=0, require=1, remap=false)
    private static CompoundTag frosttrials$snapshot(CompoundTag value) {
        return value == null ? null : value.copy();
    }
}
