package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import static frostbases.PowerType.*;

/** Short-lived server traversal. A changed valve, cut branch or newly frozen room
 * invalidates the path on the next stroke, even if the FE grid did not change. */
final class AirRoute {
    record Port(BlockPos collar,Direction side,boolean leak){
        BlockPos mouth(){return collar.relative(side);}
        Vec3 centre(){return collar.getCenter().relative(side,.515);}
    }
    final List<Port> ports=new ArrayList<>();
    final List<AirUnit> joints=new ArrayList<>();
    boolean blocked,overflow,remote;
    private record Step(BlockPos at,Direction from){}

    static boolean same(Station f,BlockPos pos){
        var level=f.level();
        if(!f.here(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos))return false;
        var service=f.service();
        if(service==null || service.reserved(pos))return false;
        var home=service.store.at(f.at);
        return service.store.at(pos)==home && (home==null ||
            !home.detached() && !home.anchor(pos) && home.owner().equals(f.n.owner()) && service.online(home));
    }

    /** Room air. A closed gate blocks both cells, including the upper painted panel.
     * Grilles do not let an unrelated fan search the inside of a duct. */
    static boolean permeable(Level w,BlockPos pos){
        var s=w.getBlockState(pos);
        if(!s.getFluidState().isEmpty())return false;
        if(s.isAir())return true;
        var b=s.getBlock();
        if(b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock ||
            b instanceof GateBlock || b instanceof PowerFoot && s.hasProperty(BlockStateProperties.OPEN))
            return s.getValue(BlockStateProperties.OPEN);
        if(b instanceof PowerBlock || b instanceof PowerFoot || b instanceof GateLeaf)return false;
        return s.getCollisionShape(w,pos).isEmpty();
    }

    static AirRoute find(Station f){
        var path=new AirRoute();
        var d=f.n.front();
        var entry=f.at.relative(d);
        if(!same(f,entry)){path.blocked=true;return path;}
        if(permeable(f.level(),entry)){
            path.ports.add(new Port(f.at,d,false));
            return path;
        }
        path.remote=true;
        var seen=new HashSet<BlockPos>();
        var next=new ArrayDeque<Step>();
        next.add(new Step(entry,d.getOpposite()));
        int limit=f.type==DIFFUSER?Rules.JET_PORTS.get():Rules.AIR_PORTS.get();
        while(!next.isEmpty()){
            var step=next.removeFirst();
            var pos=step.at();
            if(seen.contains(pos) || !same(f,pos))continue;
            var state=f.level().getBlockState(pos);
            if(!AirBlock.accepts(state,step.from()) ||
               !(f.level().getBlockEntity(pos) instanceof PowerNode node) ||
               !node.type().airway() || !node.active || node.isRemoved() || node.grid!=f.n.grid ||
               !Objects.equals(node.owner(),f.n.owner()) || !node.livePort())continue;
            if(seen.size()>=Rules.AIR_DUCT.get()){path.overflow=true;break;}
            seen.add(pos);
            var unit=node.station.air;
            path.joints.add(unit);
            if(node.type()==DAMPER && !state.getValue(BlockStateProperties.OPEN)){path.blocked=true;continue;}
            if(node.type()==GRILLE || unit.breach!=null){
                var port=new Port(pos,unit.breach!=null?unit.breach:node.front(),unit.breach!=null);
                if(!same(f,port.mouth()) || !permeable(f.level(),port.mouth())){path.blocked=true;continue;}
                if(path.ports.size()>=limit){path.overflow=true;break;}
                path.ports.add(port);
                continue; // a split interrupts this branch, not the parallel bypass
            }
            for(var side:PowerGrid.SIDES)if(side!=step.from() && (node.type()==DUCT ||
                   side.getAxis()==node.front().getAxis())){
                var around=pos.relative(side);
                if(!seen.contains(around) && f.here(around) &&
                    f.level().getBlockState(around).getBlock() instanceof PowerBlock b && b.type.airway())
                    next.add(new Step(around,side.getOpposite()));
            }
        }
        if(path.overflow)path.ports.clear();
        path.blocked|=path.ports.isEmpty();
        return path;
    }
}
