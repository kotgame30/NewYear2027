package fw.honors.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fw.honors.Ledger;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import northatlas.AtlasPackets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=AtlasPackets.class,remap=false)
abstract class AtlasProgressMixin {
    @WrapOperation(method={"open","lambda$register$4"},at=@At(value="INVOKE",
        target="Lnet/neoforged/neoforge/network/PacketDistributor;sendToPlayer(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"),require=2)
    private static void honor$sent(ServerPlayer player,CustomPacketPayload msg,CustomPacketPayload[] other,Operation<Void> original) {
        if(msg instanceof AtlasPackets.View v) Ledger.atlas(player,v.open(),v.seen(),v.marks().size());
        original.call(player,msg,other);
    }
}
