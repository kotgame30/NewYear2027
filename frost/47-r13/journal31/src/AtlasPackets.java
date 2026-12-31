
package northatlas;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
public final class AtlasPackets {
    public static Consumer<View> receive=ignored->{};
    public static Consumer<Detail> receiveDetail=ignored->{};
    static final int PART=AtlasData.DETAIL_LEN/4;
    public record Detail(int index,byte[] pixels) implements CustomPacketPayload {
        static final Type<Detail> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.ID,"northern_atlas_detail"));
        Detail(FriendlyByteBuf in){this(in.readUnsignedByte(),in.readByteArray(PART));}
        void write(FriendlyByteBuf out){out.writeByte(index);out.writeByteArray(pixels);}
        public Type<Detail> type(){return TYPE;}
    }
    private static final WeakHashMap<ServerPlayer,Integer> EDIT_TIMES=new WeakHashMap<>();
    public record Pin(int x,int z,int kind,String label){
        Pin(FriendlyByteBuf in){this(in.readInt(),in.readInt(),in.readUnsignedByte(),in.readUtf(24));}
        void write(FriendlyByteBuf b){b.writeInt(x);b.writeInt(z);b.writeByte(kind);b.writeUtf(label,24);}
    }
    public record View(byte[] cells,byte[] detail,int seen,int x,int z,boolean here,boolean open,List<Pin> marks) implements CustomPacketPayload {
        static final Type<View> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.ID,"northern_atlas_view"));
        View(FriendlyByteBuf in){this(in.readByteArray(AtlasData.SIZE*AtlasData.SIZE),in.readByteArray(0),
            in.readVarInt(),in.readInt(),in.readInt(),in.readBoolean(),in.readBoolean(),readMarks(in));}
        void write(FriendlyByteBuf out){
            out.writeByteArray(cells);out.writeByteArray(detail);out.writeVarInt(seen);out.writeInt(x);out.writeInt(z);
            out.writeBoolean(here);out.writeBoolean(open);out.writeVarInt(marks.size());
            for(Pin p:marks)p.write(out);
        }
        public Type<View> type(){return TYPE;}
    }
    private static List<Pin> readMarks(FriendlyByteBuf in){
        int n=in.readVarInt(); if(n<0||n>AtlasData.MAX_MARKS)throw new IllegalArgumentException("Invalid atlas mark count");
        var p=new ArrayList<Pin>(n);for(int i=0;i<n;i++)p.add(new Pin(in));return List.copyOf(p);
    }
    public record Request() implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.ID,"journal_open"));
        Request(FriendlyByteBuf in){this();}
        void write(FriendlyByteBuf out){}
        public Type<Request> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("9"); SkillPackets.register(r);QuestPackets.register(r);
        r.playToClient(View.TYPE,CustomPacketPayload.codec(View::write,View::new),(m,c)->receive.accept(m));
        r.playToServer(Request.TYPE,CustomPacketPayload.codec(Request::write,Request::new),(m,c)->{
            if(c.player() instanceof ServerPlayer p)AtlasMod.openJournal(p);
        });
    }
    static void open(ServerPlayer p,AtlasData.Page page,boolean here){
        SkillData.of(p).discover(p);SkillPackets.send(p,0);QuestSystem.sync(p,true);
        PacketDistributor.sendToPlayer(p,new View(new byte[0],new byte[0],page.seen,0,0,false,true,List.of()));
    }
}
