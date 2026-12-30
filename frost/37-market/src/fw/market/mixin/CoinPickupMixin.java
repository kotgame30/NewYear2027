package fw.market.mixin;

import fw.market.Cash;
import fw.market.client.CoinPickups;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientPacketListener.class)
abstract class CoinPickupMixin {
    // Replace just the ordinary pickup pop, after the packet has reached the main
    // thread and before the vanilla particle and stack shrink. XP has its own call.
    @Redirect(method="handleTakeItemEntity",at=@At(value="INVOKE",ordinal=1,
        target="Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"),
        require=0)
    private void market$takeCoin(ClientLevel level,double x,double y,double z,SoundEvent sound,
        SoundSource source,float volume,float pitch,boolean delay,ClientboundTakeItemEntityPacket packet){
        if(sound==SoundEvents.ITEM_PICKUP && level.getEntity(packet.getItemId()) instanceof ItemEntity item
            && Cash.isCoin(item.getItem())){
            CoinPickups.take(level,packet.getPlayerId(),item.position(),packet.getAmount());
        }else level.playLocalSound(x,y,z,sound,source,volume,pitch,delay);
    }
}
