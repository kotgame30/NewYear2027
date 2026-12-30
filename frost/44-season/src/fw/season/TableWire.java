package fw.season;

import frostwar.table.Round;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One authenticated view per connection. No aggregate seat state or client-supplied identity. */
final class TableWire {
    static final UUID NONE=new UUID(0,0);
    static final int HALL=-1, CLOSE=-2;
    private TableWire(){}
    record Hand(UUID token,int phase,int revision,int seconds,int waitSeconds,int flags,
                String heading,String publicText,String privateText,String log,List<Round.Option> options)
            implements CustomPacketPayload {
        static final Type<Hand> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostseason","table"));
        Hand {options=List.copyOf(options);}
        Hand(FriendlyByteBuf b) {
            this(b.readUUID(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readUnsignedByte(),b.readUtf(128),
                b.readUtf(4096),b.readUtf(4096),b.readUtf(16384),read(b));
        }
        private static List<Round.Option> read(FriendlyByteBuf b){
            int count=b.readUnsignedByte();
            if(count>32)throw new IllegalArgumentException("FW30 T05");
            var list=new ArrayList<Round.Option>(count);
            for(int i=0;i<count;i++)list.add(new Round.Option(b.readUtf(32),b.readUtf(128)));
            return list;
        }
        void write(FriendlyByteBuf b){
            b.writeUUID(token);
            b.writeInt(phase).writeInt(revision).writeInt(seconds).writeInt(waitSeconds).writeByte(flags);
            b.writeUtf(heading,128).writeUtf(publicText,4096).writeUtf(privateText,4096).writeUtf(log,16384);
            b.writeByte(options.size());
            for(var action:options)b.writeUtf(action.key(),32).writeUtf(action.label(),128);
        }
        boolean force(){return (flags&1)!=0;}
        boolean hall(){return phase==HALL;}
        boolean result(){return (flags&2)!=0;}
        boolean physical(){return (flags&4)!=0;}
        public Type<Hand> type(){return TYPE;}
        @Override public String toString(){return "FrostSeason table update";}
    }
    record Move(UUID token,int phase,int revision,String key) implements CustomPacketPayload {
        static final Type<Move> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostseason","choose"));
        Move(FriendlyByteBuf b){this(b.readUUID(),b.readInt(),b.readInt(),b.readUtf(32));}
        void write(FriendlyByteBuf b){
            b.writeUUID(token);
            b.writeInt(phase).writeInt(revision).writeUtf(key,32);
        }
        public Type<Move> type(){return TYPE;}
        @Override public String toString(){return "FrostSeason table interaction";}
    }
    static void send(ServerPlayer p,Hand hand){
        if(p.connection!=null&&p.connection.isAcceptingMessages())PacketDistributor.sendToPlayer(p,hand);
    }
    static void close(ServerPlayer p,UUID token){
        send(p,new Hand(token,CLOSE,0,0,0,0,"","","","",List.of()));
    }
    static void open(){
        PacketDistributor.sendToServer(new Move(NONE,HALL,0,"open"));
    }
    static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("1");
        r.playToClient(Hand.TYPE,CustomPacketPayload.codec(Hand::write,Hand::new),(m,c)->TableScreen.accept(m));
        r.playToServer(Move.TYPE,CustomPacketPayload.codec(Move::write,Move::new),(m,c)->{
            if(c.player() instanceof ServerPlayer p)Games.receive(p,m);
        });
    }
}
