package frostbases;

import java.util.*;
import net.minecraft.core.*;

/** Flow never climbs a sill to reach the breach. Search backwards from the
 * breach, across wet cells and upwards only. A second search follows the
 * pressurised connection to the valve and may descend. Both share a budget. */
final class SluiceLeak {
    final BlockPos lip;
    final Direction side;
    private final Station f;
    private final UUID token;
    private final Set<BlockPos> wet;
    private final ArrayDeque<BlockPos> todo=new ArrayDeque<>();
    private final Map<BlockPos,BlockPos> via=new HashMap<>();
    private final List<ArrayDeque<BlockPos>> layers=new ArrayList<>();
    private final Set<BlockPos> feed=new HashSet<>();
    private int top=-1;
    private boolean pressure,connected,ready;
    private BlockPos candidate,cursor;

    SluiceLeak(Station f,UUID token,Set<BlockPos> wet,BlockPos lip,Direction side){
        this.f=f;this.token=token;this.wet=wet;this.lip=lip;this.side=side;
        via.put(lip,lip);todo.add(lip);
    }
    private boolean valid(BlockPos p){
        return wet.contains(p) && f.here(p) && f.level().getBlockEntity(p) instanceof FloodWater.Cell cell &&
            cell.from(f.at,token) && !RaidPolicy.held(f.level(),p) && !f.service().reserved(p) &&
            f.service().store.at(p)==f.service().store.at(f.at);
    }
    // Return the farthest surface bucket before its support or the lip.
    // Once the search is complete, recheck its path before each transfer.
    BlockPos probe(int budget,boolean assist){
        while(budget-->0 && !ready){
            if(todo.isEmpty()){
                if(pressure || !assist){ready=true;break;}
                pressure=true;feed.add(lip);todo.add(lip);
            }
            var p=todo.removeFirst();
            if(!valid(p))continue;
            if(pressure){
                if(p.equals(f.at.relative(f.n.front()))){connected=ready=true;break;}
            }else{
                int y=p.getY()-lip.getY();
                while(layers.size()<=y)layers.add(new ArrayDeque<>());
                layers.get(y).addLast(p);
                top=Math.max(y,top);
            }
            for(var d:PowerGrid.SIDES){
                if(!pressure && d==Direction.DOWN)continue;
                var q=p.relative(d);
                if(wet.contains(q) && (pressure?feed.add(q):via.putIfAbsent(q,p)==null))todo.addLast(q);
            }
        }
        if(!ready)return null;
        while(top>=0 && layers.get(top).isEmpty())top--;
        if(top<0)return null;
        if(candidate==null)candidate=cursor=layers.get(top).getLast();
        while(budget-->0){
            if(!valid(cursor)){invalid=true;return null;}
            if(cursor.equals(lip))return candidate;
            cursor=via.get(cursor);
        }
        return null;
    }
    private boolean invalid;
    boolean invalid(){return invalid;}
    boolean connected(){return connected;}
    void lost(){
        layers.get(top).removeLast();
        candidate=cursor=null;
        connected=false;
    }
}
