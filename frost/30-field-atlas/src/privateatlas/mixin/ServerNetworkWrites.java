package privateatlas.mixin;
import hunternif.mc.impl.atlas.network.packet.c2s.play.*;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value={PutMarkerC2SPacket.class,DeleteMarkerC2SPacket.class,PutTileC2SPacket.class,PutBrowsingPositionC2SPacket.class},remap=false)
abstract class ServerNetworkWrites {
    @Inject(method="handleOnServer",at=@At("HEAD"),cancellable=true)
    private void privateAtlas$skip(ServerPlayer player,CallbackInfoReturnable<Boolean> ci){ci.setReturnValue(true);}
}
