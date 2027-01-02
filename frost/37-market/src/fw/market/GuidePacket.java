package fw.market;

import fw.market.guide.MarketBook.*;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One-way, bounded list of already public ways to get an item. */
record GuidePacket(long revision,int removed,List<Row> rows) implements CustomPacketPayload {
    static final Type<GuidePacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostmarket","source_guide"));
    GuidePacket {
        rows=List.copyOf(rows);
        if(revision<0 || rows.size()>256) throw new IllegalArgumentException("Invalid snapshot");
    }
    GuidePacket(FriendlyByteBuf b){this(b.readVarLong(),b.readVarInt(),readRows(b));}
    public Type<GuidePacket> type(){return TYPE;}
    static void send(ServerPlayer p,long revision,int removed,List<Row> rows){
        PacketDistributor.sendToPlayer(p,new GuidePacket(revision,removed,rows));
    }
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar(Wire.VERSION).playToClient(TYPE,CustomPacketPayload.codec(GuidePacket::write,GuidePacket::new),
            (m,c)->MarketClient.guide(c.connection(),m));
    }
    private static Good readGood(FriendlyByteBuf b){return new Good(b.readUtf(160),b.readVarInt());}
    private static void writeGood(FriendlyByteBuf b,Good g){b.writeUtf(g.icon(),160);b.writeVarInt(g.qty());}
    private static List<Row> readRows(FriendlyByteBuf b){
        int count=b.readVarInt();
        if(count<0 || count>256)throw new IllegalArgumentException("Invalid count");
        var rows=new ArrayList<Row>(count);
        for(int i=0;i<count;i++){
            var route=new Route(b.readUtf(128),b.readUtf(48),readGood(b),readGood(b),b.readBoolean());
            rows.add(new Row(route,b.readEnum(State.class),b.readVarInt()-1));
        }
        return rows;
    }
    void write(FriendlyByteBuf b){
        b.writeVarLong(revision);
        b.writeVarInt(removed);
        b.writeVarInt(rows.size());
        for(var row:rows) {
            var route=row.route();
            b.writeUtf(route.id(),128);
            b.writeUtf(route.vendor(),48);
            writeGood(b,route.cost());
            writeGood(b,route.result());
            b.writeBoolean(route.coins());
            b.writeEnum(row.state());
            b.writeVarInt(row.left()+1);
        }
    }
}
