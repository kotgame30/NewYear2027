package privateatlas.mixin;
import hunternif.mc.impl.atlas.network.packet.s2c.play.DeleteMarkerS2CPacket;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=DeleteMarkerS2CPacket.class,remap=false)
abstract class IgnoreRemoteDeletion {
    @Shadow int atlasID;
    @Inject(method="runOnClient",at=@At("HEAD"),cancellable=true)
    private void privateAtlas$ignore(Player local,CallbackInfoReturnable<Boolean> ci){
        if(atlasID!=-1)ci.setReturnValue(true);
    }
}
