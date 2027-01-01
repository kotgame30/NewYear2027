package fw.market;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class Wire {
    static final String VERSION="9";
    record View(String json) implements CustomPacketPayload {
        static final Type<View> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostmarket","view"));
        View(FriendlyByteBuf b){this(b.readUtf(90000));}
        void write(FriendlyByteBuf b){b.writeUtf(json,90000);}
        public Type<View> type(){return TYPE;}
    }
    record Action(long page,int slot,Map<String,String> values) implements CustomPacketPayload {
        static final Type<Action> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostmarket","choose"));
        Action(FriendlyByteBuf b){this(b.readLong(),b.readInt(),read(b));}
        static Map<String,String> read(FriendlyByteBuf b){
            var v=new HashMap<String,String>();int size=b.readUnsignedByte();
            if(size>24)throw new IllegalArgumentException("Invalid field count");
            for(int i=0;i<size;i++)v.put(b.readUtf(40),b.readUtf(240));return v;
        }
        void write(FriendlyByteBuf b){
            b.writeLong(page);b.writeInt(slot);b.writeByte(values.size());
            values.forEach((k,v)->{b.writeUtf(k,40);b.writeUtf(v,240);});
        }
        public Type<Action> type(){return TYPE;}
    }
    public static void click(long id,int action,Map<String,String> values){
        PacketDistributor.sendToServer(new Action(id,action,Map.copyOf(values)));
    }
    static void send(ServerPlayer p,String s){PacketDistributor.sendToPlayer(p,new View(s));}
    static void register(RegisterPayloadHandlersEvent event){
        Voice.register(event);
        CarInput.register(event);
        // v8 adds server-projected recipe hints. No action or screen is attached.
        GuidePacket.register(event);
        var r=event.registrar(VERSION);
        r.playToClient(View.TYPE,CustomPacketPayload.codec(View::write,View::new),(m,c)->MarketClient.open(m.json));
        r.playToServer(Action.TYPE,CustomPacketPayload.codec(Action::write,Action::new),(m,c)->{
            if(c.player() instanceof ServerPlayer p)Page.click(p,m.page,m.slot,m.values);
        });
    }
}
