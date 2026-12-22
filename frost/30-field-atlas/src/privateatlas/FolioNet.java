package privateatlas;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Commands carry an expiring handle to the held item, never a lookup key for the store. */
final class FolioNet {
    private static ResourceLocation name(String key){return ResourceLocation.fromNamespaceAndPath(PrivateAtlas.ID,key);}
    record Request(long session,long seq,String op,CompoundTag data) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(name("action"));
        public Type<Request> type(){return TYPE;}
        static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of((buf,m)->{
            buf.writeLong(m.session);buf.writeLong(m.seq);buf.writeUtf(m.op,24);buf.writeNbt(m.data);
        },buf->{
            if(buf.readableBytes()>16384){buf.skipBytes(buf.readableBytes());return new Request(0,0,"",null);}
            return new Request(buf.readLong(),buf.readLong(),buf.readUtf(24),buf.readNbt());
        });
    }
    record Frame(long session,String op,CompoundTag data) implements CustomPacketPayload {
        static final Type<Frame> TYPE=new Type<>(name("folio"));
        public Type<Frame> type(){return TYPE;}
        static final StreamCodec<RegistryFriendlyByteBuf,Frame> CODEC=StreamCodec.of((buf,m)->{
            buf.writeLong(m.session);buf.writeUtf(m.op,24);buf.writeNbt(m.data);
        },buf->new Frame(buf.readLong(),buf.readUtf(24),buf.readNbt()));
    }
    static void register(RegisterPayloadHandlersEvent event){
        var bus=event.registrar("8.4");
        bus.playToServer(Request.TYPE,Request.CODEC,(m,c)->{
            if(c.player() instanceof ServerPlayer p)FolioService.handle(p,m);
        });
        bus.playToClient(Frame.TYPE,Frame.CODEC,(m,c)->FolioClient.receive(m));
    }
    static void send(ServerPlayer p,long session,String op,CompoundTag t){
        PacketDistributor.sendToPlayer(p,new Frame(session,op,t));
    }
    private FolioNet(){}
}
