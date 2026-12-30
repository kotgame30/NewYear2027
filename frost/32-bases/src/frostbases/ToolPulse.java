package frostbases;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A stroke on an instrument in the operator's own hand. No request path.
 * Never advertise a raider, the contents of a safe or a distant position. */
public record ToolPulse(int tool,BlockPos hinge,int value) implements CustomPacketPayload {
    private static final Type<ToolPulse> TYPE = new Type<>(FrostBases.key("tool_stroke"));
    private static final StreamCodec<ByteBuf,ToolPulse> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,ToolPulse::tool,BlockPos.STREAM_CODEC,ToolPulse::hinge,
        ByteBufCodecs.VAR_INT,ToolPulse::value,ToolPulse::new);
    private static final String[] IDS={"repair_kit","wedge","lock_probe","drill"};
    @Override public Type<ToolPulse> type(){return TYPE;}
    /** Replaces only the existing spatial drill pulses. The lease is
     * unrelated to the player. A release has no location, and goes only
     * to the listeners of the latest stroke. Silent resonators never use it. */
    private record Bit(int lease,BlockPos at,int finish,float gain) implements CustomPacketPayload {
        static final Type<Bit> ID=new Type<>(FrostBases.key("tool_contact"));
        static final StreamCodec<ByteBuf,Bit> CODEC=StreamCodec.composite(
            ByteBufCodecs.INT,Bit::lease,BlockPos.STREAM_CODEC,Bit::at,
            ByteBufCodecs.VAR_INT,Bit::finish,ByteBufCodecs.FLOAT,Bit::gain,Bit::new);
        @Override public Type<Bit> type(){return ID;}
    }
    static final class Contact {
        private final int lease=java.util.concurrent.ThreadLocalRandom.current().nextInt();
        private final java.util.Set<ServerPlayer> heard=new java.util.HashSet<>();
        void stroke(net.minecraft.server.level.ServerLevel level,BlockPos at,EquipmentSeries finish,float gain){
            var radius=DeviceSound.event(finish,EquipmentSeries.Signal.DRILL).getRange(gain);
            var play=new Bit(lease,at,finish.ordinal(),gain);
            var stop=new Bit(lease,BlockPos.ZERO,-1,0);
            for(var it=heard.iterator();it.hasNext();){
                var p=it.next();
                if(p.level()!=level || p.isRemoved() || !at.closerToCenterThan(p.position(),radius)){
                    if(p.level()==level && !p.isRemoved() && p.connection.isAcceptingMessages())
                        PacketDistributor.sendToPlayer(p,stop);
                    it.remove();
                }
            }
            for(var p:level.players()){
                if(!at.closerToCenterThan(p.position(),radius) || p.isRemoved() ||
                   p.connection==null || !p.connection.isAcceptingMessages())continue;
                heard.add(p);
                PacketDistributor.sendToPlayer(p,play);
            }
        }
        void lift(){
            if(heard.isEmpty())return;
            var stop=new Bit(lease,BlockPos.ZERO,-1,0);
            for(var p:heard)if(!p.isRemoved() && p.connection.isAcceptingMessages())
                PacketDistributor.sendToPlayer(p,stop);
            heard.clear();
        }
    }
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("b18_1").playToClient(Bit.ID,Bit.CODEC,(bit,context)->context.enqueueWork(()->
            frostbases.client.DeviceMix.drill(bit.lease,bit.at,bit.finish,bit.gain)));
        e.registrar("b17_1").playToClient(TYPE,CODEC,(pulse,context)->context.enqueueWork(()->{
            if(pulse.tool<0 || pulse.tool>=IDS.length || pulse.value < -1 || pulse.value>LockTravel.STEPS)return;
            frostbases.client.FieldKitRenderer.action(IDS[pulse.tool],pulse.hinge,pulse.value,pulse.tool>=2?LockTravel.STEPS:0);
        }));
    }
    private static void send(ServerPlayer p,int tool,BlockPos pos,int step){
        if(p==null || p.isRemoved() || p.connection==null || !p.connection.isAcceptingMessages())return;
        if(!pos.closerToCenterThan(p.position(),10))return;
        PacketDistributor.sendToPlayer(p,new ToolPulse(tool,pos.immutable(),step));
    }
    static void repair(ServerPlayer p,BlockPos pos){send(p,0,pos,0);}
    static void wedge(ServerPlayer p,BlockPos pos){send(p,1,pos,0);}
    static void lock(ServerPlayer p,Node n,boolean powered,int step){
        if(!n.isRemoved() && p.level()==n.getLevel())send(p,powered?3:2,n.getBlockPos(),step);
    }
}
