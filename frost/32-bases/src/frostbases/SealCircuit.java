package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import static frostbases.PowerType.*;

/** Trace the contacts of a real live component. Only the spur ending at a
 * usable door gets a travelling pulse. Other lamps keep the ordinary alarm.
 * No contact changes, free light, route packets or door commands. */
final class SealCircuit {
    private record Trace(PowerNode node,Trace parent,int steps){}
    private final Map<BlockPos,Integer> delays=new HashMap<>();
    private PowerCircuit circuit;
    private Base home;
    private long checked;
    private int lamps,lit,onRoute;
    private boolean manual,exit,horn;

    void clear(){
        delays.clear();circuit=null;home=null;checked=0;
        lamps=lit=onRoute=0;manual=exit=horn=false;
    }
    int lamp(PowerNode n,int alarm){
        return n.circuit==circuit?alarm|(delays.getOrDefault(n.getBlockPos(),0)<<2):alarm;
    }
    void read(CompoundTag t){
        t.putInt("lamps",lamps);t.putInt("fed",lit);t.putInt("guides",onRoute);
        t.putBoolean("exit",exit);t.putBoolean("manual",manual);t.putBoolean("horn",horn);
    }
    private boolean own(Station f,BlockPos pos){
        return home.contains(pos) && f.here(pos) && f.service().store.at(pos)==home &&
            !f.service().reserved(pos) && !RaidPolicy.held(f.level(),pos);
    }
    private boolean clearSide(Station f,BlockPos pos){
        var w=f.level();
        for(int i=0;i<2;i++){
            var at=pos.above(i);
            if(!f.here(at) || w.isOutsideBuildHeight(at) || !w.getWorldBorder().isWithinBounds(at) ||
                f.service().reserved(at) || RaidPolicy.held(w,at))return false;
            var b=f.service().store.at(at);
            if(b!=null && b!=home)return false;
            var state=w.getBlockState(at);
            if(!state.getFluidState().isEmpty() || !state.getCollisionShape(w,at).isEmpty())return false;
        }
        var floor=pos.below();
        return f.here(floor) && w.getBlockState(floor).isFaceSturdy(w,floor,Direction.UP);
    }
    // A lamp beside either half or in the lintel counts. Closed electric
    // doors and secret latches are never advertised as a free way out.
    private int door(Station f,BlockPos lamp){
        int kind=0;
        for(var side:PowerGrid.SIDES){
            if(side==Direction.UP)continue;
            var pos=lamp.relative(side);
            if(!own(f,pos))continue;
            var door=GateBlock.root(f.level(),pos);
            if(door==null || !home.owner().equals(door.owner()) || !door.complete(f.level()) ||
                door.access.closing() || door.type()!=HATCH && !door.access.isOpen())continue;
            var foot=door.getBlockPos();
            if(!own(f,foot) || !own(f,foot.above()) ||
                !clearSide(f,foot.relative(door.front())) || !clearSide(f,foot.relative(door.front().getOpposite())))continue;
            if(door.type()==HATCH)return 2;
            kind=1;
        }
        return kind;
    }
    void inspect(Station f,Base b){
        long now=f.clock();
        if(home==b && circuit==f.n.circuit && now>=checked && now-checked<10)return;
        clear();
        home=b;circuit=f.n.circuit;checked=now;
        if(b==null || circuit==null || circuit.oversize || !f.n.active || !b.owner().equals(f.n.owner()) || !own(f,f.at))return;
        var seen=new HashSet<BlockPos>();
        var queue=new ArrayDeque<Trace>();
        var lights=new ArrayList<Trace>();
        queue.add(new Trace(f.n,null,0));seen.add(f.at);
        Trace end=null;
        int best=0;
        int limit=Rules.GRID.get();
        while(!queue.isEmpty()){
            var route=queue.removeFirst();
            var n=route.node;
            if(n.type()==LAMP){
                lamps++;
                if(n.enabled() && n.allocated>=Rules.LIGHT.get()){
                    lit++;lights.add(route);
                    int rank=door(f,n.getBlockPos());
                    if(rank>best){best=rank;end=route;}
                }
                continue;
            }
            if(n.type()==HORN && n.station.live && n.station.mode!=1 && n.station.linked(f))horn=true;
            for(var side:PowerGrid.SIDES){
                if(seen.size()>=limit)break;
                var pos=n.getBlockPos().relative(side);
                if(seen.contains(pos) || !own(f,pos) || !(f.level().getBlockEntity(pos) instanceof PowerNode other) ||
                    !other.active || other.circuit!=circuit || !b.owner().equals(other.owner()) ||
                    !n.point.links().contains(other.point))continue;
                seen.add(pos);
                queue.addLast(new Trace(other,route,route.steps+1));
            }
        }
        if(end==null)return;
        manual=best==2;exit=true;
        var path=new HashSet<PowerNode>();
        for(var step=end;step!=null;step=step.parent)path.add(step.node);
        int last=-1,phase=0;
        // A wall lamp attaches directly to the chosen cable or to a short
        // bracket. Equal taps have the same phase regardless of block order.
        for(var light:lights){
            var tap=light.parent;
            if(tap!=null && !path.contains(tap.node))tap=tap.parent;
            if(tap==null || !path.contains(tap.node))continue;
            if(tap.steps!=last){last=tap.steps;phase+=3;}
            delays.put(light.node.getBlockPos(),1+Math.floorMod(phase-1,63));
            onRoute++;
        }
    }
}
