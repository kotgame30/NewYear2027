package fw.stitch;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One server acknowledgement per transition. No upstream attack or client verdict. */
final class StitchSync {
    static final int CONTACT=2;
    record Cue(byte typeId,int owner,int target,long start,long expiry) implements CustomPacketPayload {
        static final Type<Cue> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("stitch","cue"));
        static final StreamCodec<RegistryFriendlyByteBuf,Cue> CODEC=StreamCodec.of(
          (b,s)->{ b.writeByte(s.typeId);b.writeVarInt(s.owner);b.writeVarInt(s.target);b.writeLong(s.start);b.writeLong(s.expiry); },
          b->new Cue(b.readByte(),b.readVarInt(),b.readVarInt(),b.readLong(),b.readLong()));
        public Type<Cue> type(){return ID;}
        String kind(){return typeId==1?"mark":typeId==2?"cut":"clear";}
    }
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(Cue.ID,Cue.CODEC,(m,c)->StitchVisual.cue(m));
    }
    static void mark(ServerPlayer p,LivingEntity t,long end){send(p,t,1,end);}
    static void cut(ServerPlayer p,LivingEntity t){send(p,t,2,0);}
    private static void send(ServerPlayer p,LivingEntity t,int kind,long end){
        long tick=p.serverLevel().getGameTime();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(t,new Cue((byte)kind,p.getId(),t.getId(),tick,end));
    }
    static void clear(ServerLevel level,int owner,int target){
        var m=new Cue((byte)0,owner,target,level.getGameTime(),0);
        // Includes the owner when a target is removed from tracking during logout.
        var center=level.getEntity(owner);
        for(var player:level.players())if(player.getId()==owner||player.getId()==target||
            center!=null&&player.distanceToSqr(center)<16384)PacketDistributor.sendToPlayer(player,m);
    }
}
