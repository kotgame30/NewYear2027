package lynx.qa;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.core.Direction;

final class Walk {
    private final Level level;
    private final Map<BlockPos,Integer> cells=new HashMap<>();
    private final Map<BlockPos,Boolean> walk=new HashMap<>();
    private final boolean allowDrop;
    Walk(Level l,boolean drop){level=l;allowDrop=drop;}
    int type(BlockPos p){
        return cells.computeIfAbsent(p,q->{
            if(!level.hasChunkAt(q))return -1;
            var b=level.getBlockState(q);
            if(b.isAir()||b.is(Blocks.SNOW)||b.is(Blocks.LIGHT)||b.is(Blocks.LEVER))return 0;
            if(b.is(Blocks.BARRIER)||b.is(Blocks.CHAIN)||b.is(Blocks.COBWEB)||b.is(Blocks.LANTERN)
                ||b.is(Blocks.IRON_BARS)||b.getBlock() instanceof FenceBlock||!b.getFluidState().isEmpty())return -1;
            var shape=b.getCollisionShape(level,q);
            if(shape.isEmpty())return 0;
            return shape.max(Direction.Axis.Y)<=1?1:-1;
        });
    }
    boolean valid(BlockPos p){
        return walk.computeIfAbsent(p,q->type(q)==0&&type(q.above())==0&&type(q.below())==1);
    }
    record Node(BlockPos p,double cost,double score){}
    BlockPos nearest(BlockPos p){
        if(valid(p))return p;
        BlockPos best=null;
        double d=20;
        for(var b:BlockPos.betweenClosed(p.offset(-3,-3,-3),p.offset(3,3,3)))if(b.distSqr(p)<d&&valid(b.immutable())){
            best=b.immutable();d=b.distSqr(p);
        }
        return best;
    }
    static int h(BlockPos p,BlockPos end){return Math.abs(p.getX()-end.getX())+Math.abs(p.getZ()-end.getZ());}
    static final List<Direction> sides=List.of(Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH);
    List<BlockPos> path(BlockPos s,BlockPos e){
        BlockPos start=nearest(s),end=nearest(e);
        if(start==null||end==null)return List.of();
        PriorityQueue<Node> q=new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<BlockPos,Double> cost=new HashMap<>();
        Map<BlockPos,BlockPos> parent=new HashMap<>();
        q.add(new Node(start,0,h(start,end)));cost.put(start,0.);
        while(!q.isEmpty()&&cost.size()<19000){
            var n=q.poll();var p=n.p;
            if(cost.get(p)<n.cost)continue;
            if(p.equals(end)){
                List<BlockPos> r=new ArrayList<>();
                while(p!=null){r.add(p);p=parent.get(p);}
                return r.reversed();
            }
            for(var side:sides){
                var b=p.relative(side);
                if(!valid(b)){
                    if(valid(b.below())&&type(b.above())==0)b=b.below();
                    else if(allowDrop&&valid(b.below(2))&&type(b)==0&&type(b.above())==0)b=b.below(2);
                    else if(valid(b.above())&&type(p.above(2))==0)b=b.above();
                    else continue;
                }
                double c=n.cost+1+(b.getY()==p.getY()?0:.24);
                if(cost.getOrDefault(b,1e9)<=c)continue;
                for(var adj:sides){
                    var next=b.relative(adj);
                    if(!valid(next)&&!valid(next.above())&&!valid(next.below()))c+=.66;
                }
                if(Math.abs(b.getX()-3910)<=4&&Math.abs(b.getZ()+242)<=4&&b.getY()==99)c+=11;
                if(cost.getOrDefault(b,1e9)<=c)continue;
                cost.put(b,c);parent.put(b,p);
                q.add(new Node(b,c,c+h(b,end)));
            }
        }
        return List.of();
    }
}
