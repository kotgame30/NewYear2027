package northatlas;

import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

final class QuestPackets {
    static final int AVAILABLE=0, ACTIVE=1, READY=2, COMPLETE=3, LOCKED=4;
    private static volatile State last=new State(new int[QuestDef.ALL.length],new int[QuestDef.ALL.length],new int[Sites.values().length][0],0);
    static void resetClient(){last=new State(new int[QuestDef.ALL.length],new int[QuestDef.ALL.length],new int[Sites.values().length][0],0);}
    static int haulRoute(){return last.haulRoute();}
    static int[] history(int npc){return last.history()[npc];}
    static Consumer<Open> receiveOpen=ignored->{};
    static int status(int q){return last.states()[q];}
    static int progress(int q){return last.progress()[q];}
    static void send(ServerPlayer p,State s){PacketDistributor.sendToPlayer(p,s);}
    static void open(ServerPlayer p,int npc,int entity){PacketDistributor.sendToPlayer(p,new Open(npc,entity));}
    static void choose(int npc,int entity,int quest,int action){PacketDistributor.sendToServer(new Choose(npc,entity,quest,action));}
    private static <T extends CustomPacketPayload> Type<T> type(String path){return new Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.ID,path));}
    private static int[] read(FriendlyByteBuf b){int[] a=new int[QuestDef.ALL.length];for(int i=0;i<a.length;i++)a[i]=b.readUnsignedByte();return a;}
    private static int[][] readHistory(FriendlyByteBuf b){
        int[][] rows=new int[Sites.values().length][];
        for(int i=0;i<rows.length;i++){
            int length=b.readUnsignedByte();
            if(length>32)throw new IllegalArgumentException("Invalid quest dialogue length");
            rows[i]=new int[length];for(int j=0;j<length;j++)rows[i][j]=b.readUnsignedByte();
        }
        return rows;
    }
    record State(int[] states,int[] progress,int[][] history,int haulRoute) implements CustomPacketPayload {
        static final Type<State> TYPE=QuestPackets.type("quest_state");
        State(FriendlyByteBuf b){this(read(b),read(b),readHistory(b),b.readUnsignedByte());}
        void write(FriendlyByteBuf b){
            for(int n:states)b.writeByte(n);for(int n:progress)b.writeByte(n);
            for(int[] row:history){b.writeByte(row.length);for(int code:row)b.writeByte(code);}b.writeByte(haulRoute);
        }
        public Type<State> type(){return TYPE;}
    }
    record Open(int npc,int entity) implements CustomPacketPayload {
        static final Type<Open> TYPE=QuestPackets.type("quest_open");
        Open(FriendlyByteBuf b){this(b.readUnsignedByte(),b.readVarInt());}
        void write(FriendlyByteBuf b){b.writeByte(npc);b.writeVarInt(entity);}
        public Type<Open> type(){return TYPE;}
    }
    record Choose(int npc,int entity,int quest,int action) implements CustomPacketPayload {
        static final Type<Choose> TYPE=QuestPackets.type("quest_choose");
        Choose(FriendlyByteBuf b){this(b.readUnsignedByte(),b.readVarInt(),b.readByte(),b.readUnsignedByte());}
        void write(FriendlyByteBuf b){b.writeByte(npc);b.writeVarInt(entity);b.writeByte(quest);b.writeByte(action);}
        public Type<Choose> type(){return TYPE;}
    }
    static void register(PayloadRegistrar r){
        r.playToClient(State.TYPE,CustomPacketPayload.codec(State::write,State::new),(m,c)->last=m);
        r.playToClient(Open.TYPE,CustomPacketPayload.codec(Open::write,Open::new),(m,c)->receiveOpen.accept(m));
        r.playToServer(Choose.TYPE,CustomPacketPayload.codec(Choose::write,Choose::new),(m,c)->{
            if(c.player() instanceof ServerPlayer p)QuestSystem.choose(p,m);
        });
    }
}
