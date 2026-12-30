package fw.honors;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One-way owner-only snapshots. Clients cannot claim or modify any progress. */
@Mod("frosthonors")
public final class Honors {
    public static Consumer<Snapshot> receive = ignored -> {};
    public Honors(IEventBus modBus) {
        modBus.addListener(Honors::network);
        NeoForge.EVENT_BUS.register(Ledger.class);
        if(net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) ClientSigns.bind();
    }
    private static void network(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(Snapshot.TYPE,Snapshot.CODEC,(data,ctx)->receive.accept(data));
    }

    public record Snapshot(int[] totals,int kitchen,int tools,int dishes,int fresh,boolean ordinary,boolean openBook) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosthonors","progress"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=StreamCodec.of(
            (buf,msg)->{
                for(int n:msg.totals) buf.writeVarInt(n);
                buf.writeVarInt(msg.kitchen);buf.writeVarInt(msg.tools);buf.writeVarInt(msg.dishes);buf.writeVarInt(msg.fresh);
                buf.writeBoolean(msg.ordinary);buf.writeBoolean(msg.openBook);
            },
            buf->{
                int[] totals=new int[Goal.ALL.length];
                for(Goal g:Goal.ALL)totals[g.ordinal()]=Math.clamp(buf.readVarInt(),0,g.max);
                return new Snapshot(totals,buf.readVarInt()&7,buf.readVarInt()&15,buf.readVarInt()&255,buf.readVarInt()&0x3fffffff,buf.readBoolean(),buf.readBoolean());
            });
        @Override public Type<Snapshot> type(){return TYPE;}
        public int value(Goal g){return totals[g.ordinal()];}
        public boolean done(Goal g){return value(g)>=g.max;}
        public int bits(Goal g){return switch(g){case COOK->kitchen;case TOOLS->tools;case SOUP->dishes;default->0;};}
        public int count(int group){
            int n=0;
            for(var g:Goal.ALL) if((group<0||g.group==group)&&done(g))n++;
            return n;
        }
    }
}
