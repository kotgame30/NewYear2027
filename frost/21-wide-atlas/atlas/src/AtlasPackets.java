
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
    public record Edit(Pin mark) implements CustomPacketPayload {
        static final Type<Edit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.ID,"northern_atlas_edit"));
        Edit(FriendlyByteBuf b){this(new Pin(b));}
        void write(FriendlyByteBuf b){mark.write(b);}
        public Type<Edit> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("7"); SkillPackets.register(r);QuestPackets.register(r);
        r.playToClient(Detail.TYPE,CustomPacketPayload.codec(Detail::write,Detail::new),(m,c)->receiveDetail.accept(m));
        r.playToClient(View.TYPE,CustomPacketPayload.codec(View::write,View::new),(m,c)->receive.accept(m));
        r.playToServer(Edit.TYPE,CustomPacketPayload.codec(Edit::write,Edit::new),(m,c)->{
            if(!(c.player() instanceof ServerPlayer p)||!p.isAlive()||p.isSpectator()||!AtlasMod.canUse(p)||!AtlasMod.holdingAtlas(p))return;
            if(EDIT_TIMES.getOrDefault(p,-30)+3>p.tickCount)return;
            EDIT_TIMES.put(p,p.tickCount);
            var d=AtlasMod.data(p);var page=d.page(p.getUUID());var mark=m.mark;
            if(!d.edit(page,mark.x(),mark.z(),mark.kind(),mark.label()))
                p.displayClientMessage(Component.literal("Метка не сохранена: максимум 40 на игрока."),true);
            PacketDistributor.sendToPlayer(p,new View(new byte[0],new byte[0],page.seen,0,0,false,false,List.copyOf(page.marks.values())));
        });
    }
    // The full fallback is split below NeoForge's per-payload bound. Small changes
    // are sorted records (32-bit sample index + terrain and height). TCP preserves
    // order: zero or more Detail packets, then a View ending this snapshot.
    static final int PATCH=4, INITIAL=5, STRIDE=6;
    static byte[] encode(byte[] chart,java.util.BitSet samples){
        var b=java.nio.ByteBuffer.allocate(samples.cardinality()*STRIDE);
        for(int i=samples.nextSetBit(0);i>=0;i=samples.nextSetBit(i+1))
            b.putInt(i).put(chart[2*i]).put(chart[2*i+1]);
        return b.array();
    }
    static byte[] apply(byte[] prior,Detail packet){
        byte[] data=packet.pixels();
        if(data.length>PART || data.length%STRIDE!=0 || (packet.index()!=INITIAL && packet.index()!=PATCH))
            throw new IllegalArgumentException("Invalid atlas delta");
        byte[] result=packet.index()==INITIAL ? new byte[AtlasData.DETAIL_LEN] : prior.clone();
        var input=java.nio.ByteBuffer.wrap(data);
        int last=-1;
        while(input.hasRemaining()){
            int i=input.getInt();
            if(i<=last || i>=result.length/2)throw new IllegalArgumentException("Invalid atlas sample");
            result[2*i]=input.get();result[2*i+1]=input.get();last=i;
        }
        return result;
    }
    static void open(ServerPlayer p,AtlasData.Page page,boolean here){
        SkillData.of(p).discover(p);SkillPackets.send(p,0);QuestSystem.sync(p,true);
        boolean fresh=page.recipient.get()!=p;
        var samples=page.dirtySamples;
        if(fresh){
            samples.clear();
            for(int i=0;i<page.detail.length;i+=2)
                if(page.detail[i]!=0||page.detail[i+1]!=0)samples.set(i/2);
        }
        if(samples.cardinality()>PART/STRIDE){
            for(int i=0;i<4;i++)PacketDistributor.sendToPlayer(p,new Detail(i,java.util.Arrays.copyOfRange(page.detail,i*PART,(i+1)*PART)));
        }else if(fresh||!samples.isEmpty()){
            PacketDistributor.sendToPlayer(p,new Detail(fresh?INITIAL:PATCH,encode(page.detail,samples)));
        }
        byte[] cells=fresh||page.coarseDirty?page.cells.clone():new byte[0];
        PacketDistributor.sendToPlayer(p,new View(cells,new byte[0],page.seen,p.getBlockX(),p.getBlockZ(),
            here,true,List.copyOf(page.marks.values())));
        if(fresh)page.recipient=new java.lang.ref.WeakReference<>(p);
        samples.clear();page.coarseDirty=false;
    }
}
