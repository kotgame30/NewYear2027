package fw.aware;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import northatlas.Season;
import privateatlas.FolioService;
import privateatlas.PrivateAtlas;

/** Only the server attests visits. The new message has no serverbound direction. */
@EventBusSubscriber(modid="frosteye")
public record SurveyRoute(int visited) implements CustomPacketPayload {
    static final Type<SurveyRoute> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","explored"));
    public Type<SurveyRoute> type(){return TYPE;}
    static final StreamCodec<ByteBuf,SurveyRoute> CODEC=new StreamCodec<>(){
        public void encode(ByteBuf b,SurveyRoute r){b.writeByte(r.visited);}
        public SurveyRoute decode(ByteBuf b){return new SurveyRoute(b.readUnsignedByte());}
    };
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC,(r,c)->c.enqueueWork(()->FieldCompass.seen(r.visited)));
    }
    static void arrived(ServerPlayer p,int visited){
        if(p.getServer().getPlayerList().getPlayer(p.getUUID())==p)
            PacketDistributor.sendToPlayer(p,new SurveyRoute(visited));
    }
    static void openHeld(ServerPlayer p,int id){
        if(id<0||id>=Season.SITES.length||!SeasonProgress.active(p)||!p.containerMenu.getCarried().isEmpty())return;
        int visits=Season.data(p).getInt("sites");
        if((visits&(1<<id))!=0){arrived(p,visits);return;}
        for(var hand:InteractionHand.values()){
            var item=p.getItemInHand(hand);
            if(!PrivateAtlas.book(item)||PrivateAtlas.key(item).equals(new java.util.UUID(0,0)))continue;
            // Keep the genuine physical carrier and all of the folio's normal access checks.
            p.closeContainer();
            FolioService.open(p,hand);
            return;
        }
    }
}
