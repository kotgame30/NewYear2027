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
    private record Joint(AirUnit unit,BlockPos previous){}
    private final Map<BlockPos,Joint> joints=new HashMap<>();
    void flow(Port port,long now,int direction,int mix){
        BlockPos at=port.collar();
        Direction towardsExit=port.side();
        for(int hops=0;hops<joints.size();hops++){
            var joint=joints.get(at);
            if(joint==null)break;
            var previous=joint.previous();
            var upstream=Direction.fromDelta(previous.getX()-at.getX(),previous.getY()-at.getY(),previous.getZ()-at.getZ());
            if(upstream==null)break;
            joint.unit().flow(now,direction,mix,upstream,towardsExit);
            towardsExit=upstream.getOpposite();
            if(hops==0 && port.leak())joint.unit().leak(now,port.side());
            at=previous;
        }
    }
    boolean blocked,overflow,remote;
    private record Step(BlockPos at,Direction from){}

    // A single, synchronous traversal may sample the owner's availability
    // once. Each visited cell still has its own chunk, territory and vetoes.
    record Area(Station source,ShelterService service,Base home,boolean live){
        static Area begin(Station f){
            var s=f.service();
            var b=s==null?null:s.store.at(f.at);
            boolean on=s!=null && !s.paused() && !s.reserved(f.at) && (b==null ||
                !b.detached() && !b.anchor(f.at) && b.owner().equals(f.n.owner()) && s.online(b));
            return new Area(f,s,b,on);
        }
        boolean contains(BlockPos p){
            if(!live || !source.here(p))return false;
            var w=source.level();
            return !w.isOutsideBuildHeight(p) && w.getWorldBorder().isWithinBounds(p) &&
                service.store.at(p)==home && (home==null || !home.anchor(p)) &&
                !service.reserved(p) && !RaidPolicy.pairedFrozen(w,p,service);
        }
        UUID id(){return home==null?null:home.id();}
    }
    static boolean same(Station f,BlockPos pos){
        var level=f.level();
        if(!f.here(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos))return false;
        var service=f.service();
        if(service==null || service.paused() || service.reserved(pos) || RaidPolicy.pairedFrozen(level,pos,service))return false;
        var home=service.store.at(f.at);
        return service.store.at(pos)==home && (home==null ||
            !home.detached() && !home.anchor(pos) && home.owner().equals(f.n.owner()) && service.online(home));
    }

    static boolean clear(Station f,Vec3 from,Vec3 to){
        var area=Area.begin(f);
        return BlockGetter.traverseBlocks(from,to,area,(sector,p)->sector.contains(p)?null:Boolean.FALSE,unit->Boolean.TRUE);
    }
    private void outlet(Station f,Port port,int limit){
        if(!same(f,port.mouth()) || !permeable(f.level(),port.mouth())){blocked=true;return;}
        for(var previous:ports)if(previous.mouth().equals(port.mouth()))return;
        if(ports.size()>=limit){overflow=true;return;}
        ports.add(port);
    }

    /** Room air. A closed gate blocks both cells, including the upper painted panel.
     * Grilles do not let an unrelated fan search the inside of a duct. */
    static boolean permeable(Level w,BlockPos pos){
        var s=w.getBlockState(pos);
        if(!s.getFluidState().isEmpty())return false;
        if(s.isAir())return true;
        var b=s.getBlock();
        if(TrapGeometry.grate(s))return true;
        if(b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock ||
            b instanceof GateBlock || b instanceof GateLeaf || b instanceof PowerFoot && s.hasProperty(BlockStateProperties.OPEN))
            return s.getValue(BlockStateProperties.OPEN);
        if(b instanceof PowerBlock || b instanceof PowerFoot || b instanceof GateLeaf)return false;
        return s.getCollisionShape(w,pos).isEmpty();
    }

    static AirRoute find(Station f){
        var path=new AirRoute();
        var area=Area.begin(f);
        var d=f.n.front();
        var entry=f.at.relative(d);
        if(!area.contains(entry)){path.blocked=true;return path;}
        if(permeable(f.level(),entry)){
            path.ports.add(new Port(f.at,d,false));
            return path;
        }
        path.remote=true;
        var seen=new HashSet<BlockPos>();
        var next=new ArrayDeque<Step>();
        next.add(new Step(entry,d.getOpposite()));
        int limit=f.type==DIFFUSER?Rules.JET_PORTS.get():Rules.AIR_PORTS.get();
        while(!next.isEmpty() && !path.overflow){
            var step=next.removeFirst();
            var pos=step.at();
            if(seen.contains(pos) || !area.contains(pos))continue;
            var state=f.level().getBlockState(pos);
            if(!AirBlock.accepts(state,step.from()) ||
               !(f.level().getBlockEntity(pos) instanceof PowerNode node) ||
               !node.type().airway() || !node.active || node.isRemoved() || node.grid!=f.n.grid ||
               !Objects.equals(node.owner(),f.n.owner()) || !node.livePort())continue;
            if(seen.size()>=Rules.AIR_DUCT.get()){path.overflow=true;break;}
            seen.add(pos);
            var unit=node.station.air;
            path.joints.put(pos,new Joint(unit,pos.relative(step.from())));
            if(node.type()==DAMPER && !state.getValue(BlockStateProperties.OPEN)){path.blocked=true;continue;}
            if(node.type()==GRILLE || unit.breach!=null){
                var port=new Port(pos,unit.breach!=null?unit.breach:node.front(),unit.breach!=null);
                path.outlet(f,port,limit);
                continue; // a split interrupts this branch, not the parallel bypass
            }
            for(var side:PowerGrid.SIDES)if(side!=step.from() &&
                    (node.type()==DUCT?AirBlock.port(state,side):side.getAxis()==node.front().getAxis())){
                var around=pos.relative(side);
                if(seen.contains(around) || !area.contains(around))continue;
                if(f.level().getBlockState(around).getBlock() instanceof PowerBlock b){
                    if(b.type.airway())next.add(new Step(around,side.getOpposite()));
                    else if(b.type.door())path.outlet(f,new Port(pos,side,true),limit);
                }else path.outlet(f,new Port(pos,side,true),limit);
            }
        }
        if(path.overflow)path.ports.clear();
        path.blocked|=path.ports.isEmpty();
        return path;
    }
}
