package frostbases;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A disposable eight-sector dial. No source id, absolute position, path or carrier. */
public record FieldPing(String band,String text,int sector,int bars) implements CustomPacketPayload {
    static final Type<FieldPing> TYPE = new Type<>(FrostBases.key("field_dial"));
    private static final StreamCodec<io.netty.buffer.ByteBuf,FieldPing> CODEC=StreamCodec.composite(
        ByteBufCodecs.stringUtf8(80),FieldPing::band,ByteBufCodecs.stringUtf8(112),FieldPing::text,
        ByteBufCodecs.VAR_INT,FieldPing::sector,ByteBufCodecs.VAR_INT,FieldPing::bars,FieldPing::new);
    @Override public Type<FieldPing> type(){return TYPE;}
    void send(ServerPlayer p){PacketDistributor.sendToPlayer(p,this);}
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC,(value,ctx)->
            ctx.enqueueWork(()->frostbases.client.FieldDial.show(value)));
    }
}
