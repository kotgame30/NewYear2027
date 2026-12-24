package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** An opt-in, short-lived drawing sent only to the person standing at their own controller. */
public record Survey(BlockPos origin, int radius, int height, int ticks) implements CustomPacketPayload {
    static final Type<Survey> TYPE = new Type<>(FrostBases.key("survey"));
    private static final StreamCodec<io.netty.buffer.ByteBuf, Survey> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, Survey::origin, ByteBufCodecs.VAR_INT, Survey::radius,
        ByteBufCodecs.VAR_INT, Survey::height, ByteBufCodecs.VAR_INT, Survey::ticks, Survey::new);
    @Override public Type<Survey> type() { return TYPE; }
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToClient(TYPE, CODEC, (value, context) ->
            context.enqueueWork(() -> frostbases.client.SurveyRenderer.show(value)));
    }
}
