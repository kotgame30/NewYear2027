package frostdeath.compat;

import com.tiviacz.travelersbackpack.util.LogHelper;
import frostdeath.FrostDeath;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Traveler's Backpack 10.1.41 calls the ordinary drop a missing pack even when Corpse
 * receives it. Only omit the two XYZ notices for our own campaign. Never change its
 * inventory, backup, attachment, or LivingDrops collection. */
@Pseudo
@Mixin(targets="com.tiviacz.travelersbackpack.handlers.NeoForgeEventHandler",remap=false)
abstract class PackNotice {
    @Redirect(method="onPlayerDrops",remap=false,require=0,
        at=@At(value="INVOKE",target="Lcom/tiviacz/travelersbackpack/util/LogHelper;info(Ljava/lang/String;[Ljava/lang/Object;)V",remap=false))
    private static void frostdeath$packLog(String message,Object[] values,LivingDropsEvent event){
        if(!FrostDeath.usesPersonalTrail(event)||!message.contains("Dropping backpack item at X:"))
            LogHelper.info(message,values);
    }
    @Redirect(method="onPlayerDrops",remap=false,require=0,
        at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/network/PacketDistributor;sendToPlayer(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",remap=false))
    private static void frostdeath$packNotice(ServerPlayer player,CustomPacketPayload packet,CustomPacketPayload[] more,LivingDropsEvent event){
        if(!FrostDeath.usesPersonalTrail(event)||player!=event.getEntity()||more.length!=0||
           !packet.getClass().getName().equals("com.tiviacz.travelersbackpack.network.ClientboundSendMessagePacket"))
            PacketDistributor.sendToPlayer(player,packet,more);
    }
}
