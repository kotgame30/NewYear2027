package frostbases;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Confirm a physical result to the person already interacting with the
 * equipment. Never broadcast a hit, feed status or the location of a trap
 * to its owner. No sound names, IDs of participants or requests from clients. */
final class WorkshopBeat {
    private WorkshopBeat(){}
    enum Moment {
        PUSHED, FALLEN, PAINTED, SHUT_IN, STRUCK, MISSED, TAKEN,
        NEED_ONE, THANKS, ASSEMBLED, LOADING, RECEIVED, REST, CHANGED, DRY,
        LOADED, PAPER, SHEET, AGAIN, FED, FILLING, SERVICE, WET, RELIEF, LOST, FOUND,
        MANUAL_START, OBSTRUCTED, REFUSED, DRAINED, DOCKED, FILTERED
    }
    private record Edge(BlockPos at,int kind) implements CustomPacketPayload {
        static final Type<Edge> ID=new Type<>(FrostBases.key("shop_edge"));
        static final StreamCodec<ByteBuf,Edge> CODEC=StreamCodec.composite(
            BlockPos.STREAM_CODEC,Edge::at,ByteBufCodecs.VAR_INT,Edge::kind,Edge::new);
        @Override public Type<Edge> type(){return ID;}
    }
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("b18_1").playToClient(Edge.ID,Edge.CODEC,(edge,context)->context.enqueueWork(()->{
            var choices=Moment.values();
            if(edge.kind>=0 && edge.kind<choices.length)
                frostbases.client.ActionVoices.act(edge.at,choices[edge.kind].name().toLowerCase(Locale.ROOT));
        }));
    }
    // Called after toggle() accepts a control on the cabinet or panel.
    // A cold chunk, a redstone edge and reading the meter are not commands.
    static void adjusted(PowerNode n,ServerPlayer p,int button){
        if(n.series()==EquipmentSeries.STANDARD)return;
        if(button==0 && n.type().engine()){
            if(!n.enabled())return;
            if(!n.bank.hasFuel())tell(n,p,Moment.DRY);
            else if(n.series()==EquipmentSeries.DESPICABLE)tell(n,p,Moment.MANUAL_START);
        }else if(n.series()==EquipmentSeries.DESPICABLE &&
                 (button>=5 && button<=7 || n.type()==PowerType.DISTRIBUTOR && button>0))tell(n,p,Moment.CHANGED);
    }
    static void operator(Station desk,Moment moment){
        if(!desk.live || desk.jam || !desk.enabled || desk.n.owner()==null || desk.n.series()==EquipmentSeries.STANDARD)return;
        var p=desk.level().getServer().getPlayerList().getPlayer(desk.n.owner());
        if(p!=null && p.level()==desk.level() && desk.owner(p))tell(desk.n,p,moment);
    }
    static void tell(PowerNode actor,ServerPlayer witness,Moment moment){
        if(witness==null || !witness.isAlive() || witness.isSpectator() || witness.connection==null ||
           !witness.connection.isAcceptingMessages() || actor.isRemoved() || actor.getLevel()!=witness.level() ||
           actor.lined() || actor.type()==PowerType.SECRET || actor.series()==EquipmentSeries.STANDARD)return;
        var pos=actor.getBlockPos();
        if(!pos.closerToCenterThan(witness.getEyePosition(),9) || !witness.level().hasChunkAt(pos))return;
        var ray=witness.level().clip(new ClipContext(witness.getEyePosition(),pos.getCenter(),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,witness));
        if(ray.getType()!=HitResult.Type.MISS && !ray.getBlockPos().equals(pos) &&
            ControlFace.root(witness.level(),ray.getBlockPos())!=actor)return;
        PacketDistributor.sendToPlayer(witness,new Edge(pos.immutable(),moment.ordinal()));
    }
}
