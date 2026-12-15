package northatlas;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
final class SkillPackets{
    static int points;
    static int[] levels=new int[Skill.ALL.length];
    static int purchaseState;
    static void resetClient(){points=0;levels=new int[Skill.ALL.length];purchaseState=0;}
    record State(int points, int[] levels,int state) implements CustomPacketPayload{
        static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.ID,"skill_state"));
        State(FriendlyByteBuf b){this(b.readVarInt(),read(b),b.readUnsignedByte());}
        void write(FriendlyByteBuf b){b.writeVarInt(points);for(int i:levels)b.writeByte(i);b.writeByte(state);}
        public Type<State> type(){return TYPE;}
    }
    record Buy(int id,int expected) implements CustomPacketPayload{
        static final Type<Buy> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.ID,"skill_buy"));
        Buy(FriendlyByteBuf b){this(b.readUnsignedByte(),b.readUnsignedByte());}
        void write(FriendlyByteBuf b){b.writeByte(id);b.writeByte(expected);}
        public Type<Buy> type(){return TYPE;}
    }
    static int[] read(FriendlyByteBuf b){int[] a=new int[Skill.ALL.length];for(int i=0;i<a.length;i++)a[i]=Math.min(b.readUnsignedByte(),Skill.ALL[i].max());return a;}
    static void register(PayloadRegistrar r){
        r.playToClient(State.TYPE,CustomPacketPayload.codec(State::write,State::new),(m,c)->{
            points=m.points;levels=m.levels;purchaseState=m.state;
        });
        r.playToServer(Buy.TYPE,CustomPacketPayload.codec(Buy::write,Buy::new),(m,c)->{
            if(!(c.player() instanceof ServerPlayer p)||!SkillData.active(p)||!AtlasMod.holdingAtlas(p))return;
            var db=SkillData.of(p);db.discover(p);boolean ok=db.buy(p,m.id,m.expected);
            send(p,ok?1:2);
            if(ok)p.displayClientMessage(Component.literal("Навык улучшен: "+Skill.ALL[m.id].name()),true);
        });
    }
    static void send(ServerPlayer p,int status){var s=SkillData.of(p).player(p);PacketDistributor.sendToPlayer(p,new State(s.points(groundwork.SkillBridge.luckyPoints(p)),s.levels.clone(),status));}
}
