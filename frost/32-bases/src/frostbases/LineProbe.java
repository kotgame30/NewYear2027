package frostbases;

import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.*;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import static frostbases.PowerType.*;

/** Short owner-initiated continuity test. Send a bounded snapshot of each inspected
 * component only to that player. There is no permanent listener on individual cables. */
public final class LineProbe {
    private static final int CUE=148, LOAD=150, LINKS=151;
    private static final Map<ServerPlayer,Long> NEXT=new WeakHashMap<>();
    private static BiConsumer<PowerNode,Integer> receive=(n,data)->{}, read=(n,data)->{}, links=(n,data)->{};
    private record Step(PowerNode node,int depth) {}
    public static boolean selector(net.minecraft.world.item.ItemStack stack){return PhysicalPanel.selector(stack);}
    public static boolean supports(PowerType type) { return type==CABLE || type==DISTRIBUTOR || type==METER; }
    public static void onDisplay(BiConsumer<PowerNode,Integer> listener, BiConsumer<PowerNode,Integer> reading, BiConsumer<PowerNode,Integer> contacts) { receive=listener; read=reading; links=contacts; }
    static boolean event(BlockEntity n,int id,int data) {
        if ((id!=CUE && id!=LOAD && id!=LINKS) || !(n instanceof PowerNode node) || !n.getLevel().isClientSide) return false;
        (id==CUE?receive:id==LOAD?read:links).accept(node,data);
        return true;
    }

    static void start(PowerNode root,ServerPlayer p) {
        if (!p.containerMenu.getCarried().isEmpty() || !root.permitted(p) || !root.active || !root.livePort() ||
            root.grid==null || !root.grid.current() || root.circuit==null || root.circuit.oversize) {
            PhysicalPanel.hint(p,"denied");
            return;
        }
        var level=p.serverLevel();
        long now=level.getGameTime();
        if (now<NEXT.getOrDefault(p,0L)) return;
        NEXT.put(p,now+45);
        var store=ShelterService.forLevel(level).store;
        var zone=store.at(root.getBlockPos());
        var queue=new ArrayDeque<Step>();
        var seen=new HashSet<BlockPos>();
        queue.add(new Step(root,0));
        seen.add(root.getBlockPos());
        boolean metered=root.circuit.privateReading(root);
        boolean interrupted=false;
        String fault=null;
        while (!queue.isEmpty()) {
            var step=queue.remove();
            var n=step.node();
            var pos=n.getBlockPos();
            int type=metered && n.point.through>0 ? 1:0;
            Direction gap=null;
            for (var side:PowerGrid.SIDES) {
                if (!n.socket(side)) continue;
                var at=pos.relative(side);
                if (seen.contains(at) || !level.hasChunkAt(at) || store.at(at)!=zone ||
                        at.distToCenterSqr(p.position())>16*16) continue;
                // Only suggest a one-block gap between two visible, aligned ends of
                // the player's own line. Never step across the gap or inspect doors.
                if (n.type()==CABLE && Integer.bitCount(n.physical())<=1 && level.isEmptyBlock(at) &&
                        !n.insulated(side) && (n.physical()==0 || (n.physical() & 1<<side.getOpposite().ordinal())!=0)) {
                    var beyond=at.relative(side);
                    if (gap==null && !seen.contains(beyond) && level.hasChunkAt(beyond) && store.at(beyond)==zone &&
                            beyond.distToCenterSqr(p.position())<=16*16 && level.getBlockEntity(beyond) instanceof PowerNode end &&
                            !end.type().access() && end.active && p.getUUID().equals(end.owner()) &&
                            end.socket(side.getOpposite()) && !end.insulated(side.getOpposite()) &&
                            end.livePort() && end.circuit!=root.circuit) {
                        gap=side;
                        if(fault==null)fault="Красный маркер · между концами не хватает одного провода";
                        type=8+side.ordinal();
                    }
                    continue;
                }
                if (!(level.getBlockEntity(at) instanceof PowerNode next) || next.type().access() ||
                        !next.active || !p.getUUID().equals(next.owner()) || !next.livePort())continue;
                if(!next.socket(side.getOpposite())){
                    if(gap==null && n.type()==CABLE && next.circuit!=root.circuit &&
                        Integer.bitCount(n.physical())<=1 && next.type()!=MOTH && next.type()!=NOTICES && next.type()!=CALL){
                        gap=side;
                        if(fault==null)fault="Красный маркер · у прибора с этой стороны нет гнезда";
                    }
                    continue;
                }
                if (n.insulated(side) || next.insulated(side.getOpposite()) ||
                    !n.conducts(side) || !next.conducts(side.getOpposite())) {
                    if (gap==null) {
                        gap=side;
                        if(fault==null)fault=n.insulated(side) || next.insulated(side.getOpposite())?
                            "Красный маркер · соедини муфту кусачками":"Красный маркер · включи рычаг на щитке";
                    }
                    continue;
                }
                if (step.depth()>=15 || seen.size()>=48 || at.distToCenterSqr(p.position())>16*16 ||
                    !n.point.links().contains(next.point) || next.circuit!=root.circuit) continue;
                seen.add(at);
                queue.add(new Step(next,step.depth()+1));
            }
            if (gap!=null) { if(type<8)type=2+gap.ordinal(); interrupted=true; }
            p.connection.send(new ClientboundBlockEventPacket(pos,n.getBlockState().getBlock(),
                CUE,(type<<4)|step.depth()));
            if(metered)p.connection.send(new ClientboundBlockEventPacket(pos,n.getBlockState().getBlock(),LOAD,Math.min(254,n.point.through)));
            int contact=0;
            for(var side:PowerGrid.SIDES){
                var at=pos.relative(side);
                if(!level.hasChunkAt(at)||store.at(at)!=zone||at.distToCenterSqr(p.position())>16*16||
                    !(level.getBlockEntity(at) instanceof PowerNode next)||next.type().access()||
                    !p.getUUID().equals(next.owner())||next.circuit!=root.circuit||
                    !n.point.links().contains(next.point))continue;
                contact|=1<<side.ordinal();
            }
            p.connection.send(new ClientboundBlockEventPacket(pos,n.getBlockState().getBlock(),LINKS,contact));
        }
        p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.38f,interrupted?.72f:1.45f);
        if (fault!=null)p.displayClientMessage(net.minecraft.network.chat.Component.literal(fault),true);
        else if (metered && (root.face()==PowerNode.Face.DARK || root.circuit.shortfall>0) && root.circuit.consumed==0)
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Линия · "+root.diagnosis()),true);
        else p.displayClientMessage(net.minecraft.network.chat.Component.literal(metered?"Мультиметр · "+root.point.through+" FE/т · замер на 5 с":"Своя трасса · нагрузка закрыта в смешанной сети"),true);
    }
}
