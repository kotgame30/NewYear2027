package frostbases;

import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.*;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import static frostbases.PowerType.*;

/** Short owner-initiated continuity test. Send one vanilla event per inspected
 * component only to that player. There is no permanent listener on individual cables. */
public final class LineProbe {
    private static final int CUE=148;
    private static final Map<ServerPlayer,Long> NEXT=new WeakHashMap<>();
    private static BiConsumer<PowerNode,Integer> receive=(n,data)->{};
    private record Step(PowerNode node,int depth) {}
    static boolean supports(PowerType type) { return type==CABLE || type==DISTRIBUTOR || type==METER; }
    public static void onDisplay(BiConsumer<PowerNode,Integer> listener) { receive=listener; }
    static boolean event(BlockEntity n,int id,int data) {
        if (id!=CUE || !(n instanceof PowerNode node) || !n.getLevel().isClientSide) return false;
        receive.accept(node,data);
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
        boolean metered=root.circuit.readable(root);
        boolean interrupted=false;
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
                    !(level.getBlockEntity(at) instanceof PowerNode next) || next.type().access() ||
                    !next.active || !p.getUUID().equals(next.owner()) || !next.socket(side.getOpposite()) ||
                    !next.livePort()) continue;
                if (n.insulated(side) || next.insulated(side.getOpposite()) ||
                    !n.conducts(side) || !next.conducts(side.getOpposite())) {
                    if (gap==null) gap=side;
                    continue;
                }
                if (step.depth()>=15 || seen.size()>=48 || at.distToCenterSqr(p.position())>16*16 ||
                    !n.point.links().contains(next.point) || next.circuit!=root.circuit) continue;
                seen.add(at);
                queue.add(new Step(next,step.depth()+1));
            }
            if (gap!=null) { type=2+gap.ordinal(); interrupted=true; }
            p.connection.send(new ClientboundBlockEventPacket(pos,n.getBlockState().getBlock(),
                CUE,(type<<4)|step.depth()));
        }
        p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.38f,interrupted?.72f:1.45f);
        PhysicalPanel.hint(p,interrupted?"probe_gap":metered?"probe_load":"probe_own");
    }
}
