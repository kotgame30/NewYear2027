package privateatlas.mixin;
import hunternif.mc.impl.atlas.network.packet.s2c.play.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value={MapDataS2CPacket.class,DimensionUpdateS2CPacket.class,PutTileS2CPacket.class,TileGroupsS2CPacket.class},remap=false)
abstract class IgnoreRemoteMap {
    @Inject(method="runOnClient",at=@At("HEAD"),cancellable=true)
    private void privateAtlas$ignore(Player local,CallbackInfoReturnable<Boolean> ci){ci.setReturnValue(true);}
}
