package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Same coarse surface and range as the local dust. A receiver can never
 * request a burst, read a stamp, discover future work or obtain an item. */
public record Shock(BlockPos origin,int material) implements CustomPacketPayload {
    static final Type<Shock> TYPE=new Type<>(FrostBases.key("debris"));
    private static final StreamCodec<io.netty.buffer.ByteBuf,Shock> CODEC=StreamCodec.composite(
        BlockPos.STREAM_CODEC,Shock::origin,ByteBufCodecs.VAR_INT,Shock::material,Shock::new);
    @Override public Type<Shock> type(){return TYPE;}
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC,(value,ctx)->
            ctx.enqueueWork(()->frostbases.client.Fragments.burst(value)));
    }
}
