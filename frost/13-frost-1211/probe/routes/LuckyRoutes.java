package luckyprobe;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

// Optional test probe only. Distances are horizontal lengths, not travel times.
final class LuckyRoutes {
    private static final int R=215, W=2*R+1, CENTER=R*W+R, CLOSED=-10000;
    private static final String[] LABELS={"N","NE","E","SE","S","SW","W","NW"};
    private record Step(int index,double cost) {}
    private record Site(double cost, List<Integer> approaches) {}

    static void check(ServerLevel world,BlockPos spawn,List<String> rows) {
        int[] height=new int[W*W];
        for(int z=-R;z<=R;z++)for(int x=-R;x<=R;x++){
            int i=CENTER+z*W+x;
            height[i]=surface(world,spawn.getX()+x,spawn.getZ()+z);
        }
        if(height[CENTER]!=spawn.getY())throw new IllegalStateException("Start surface mismatch");
        double[] cost=walk(height,CENTER,Double.POSITIVE_INFINITY);
        List<List<Site>> groups=new ArrayList<>();
        for(int i=0;i<8;i++)groups.add(new ArrayList<>());
        for(String row:rows.subList(1,rows.size())){
            String[] f=row.split("\t");
            int dx=Integer.parseInt(f[0])-spawn.getX(), y=Integer.parseInt(f[1]), dz=Integer.parseInt(f[2])-spawn.getZ();
            if(Math.hypot(dx,dz)>200)continue;
            var pos=spawn.offset(dx,y-spawn.getY(),dz);
            var block=BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos).getBlock()).toString();
            String expected=switch(f[3]){
                case "NORMAL" -> "lucky_block";
                case "FAVORABLE" -> "aurora_block";
                case "VOLATILE" -> "eclipse_block";
                default -> throw new IllegalStateException("Unknown lucky variant");
            };
            if(!block.equals("luckygroundwork:"+expected))throw new IllegalStateException("Manifest and terrain disagree");
            int index=CENTER+dz*W+dx;
            double best=Double.POSITIVE_INFINITY;
            List<Integer> approaches=new ArrayList<>();
            for(int offset:new int[]{1,-1,W,-W}){
                int near=index+offset;
                if(Math.abs(height[near]-y)<=1 && Double.isFinite(cost[near])){
                    best=Math.min(best,cost[near]);
                    approaches.add(near);
                }
            }
            if(best+1.00001<Math.hypot(dx,dz))throw new IllegalStateException("Impossible shortcut");
            groups.get(Math.floorMod((int)Math.round(Math.atan2(dx,-dz)*4/Math.PI),8)).add(new Site(best,approaches));
        }
        for(int i=0;i<8;i++){
            var sites=groups.get(i);
            var routes=sites.stream().map(Site::cost).sorted().toList();
            double tour=triple(height,cost,sites);
            if(Double.isFinite(tour) && (routes.size()<3 || tour+1e-6<routes.get(2)))
                throw new IllegalStateException("Impossible 3-stop tour");
            System.out.printf("FROST ROUTES %s sites=%d dry=%d within200=%d first=%s third=%s triple=%s%n",
                LABELS[i],routes.size(),routes.stream().filter(Double::isFinite).count(),
                routes.stream().filter(d->d<=200).count(),distance(routes,0),distance(routes,2),
                Double.isFinite(tour)?Long.toString(Math.round(tour)):"-");
        }
    }

    // At a fixed stop for the middle site, the first and last stops can be optimized
    // independently. Orthogonal steps and flat diagonals are symmetric. Keep the same
    // neighbour for arrival/departure and keep terrain intact between stops.
    private static double triple(int[] height,double[] fromStart,List<Site> sites){
        if(sites.size()<3)return Double.POSITIVE_INFINITY;
        double best=Double.POSITIVE_INFINITY;
        double minimum=sites.stream().mapToDouble(Site::cost).min().orElseThrow();
        for(var middle:sites)for(int stop:middle.approaches){
            double[] fromMiddle=walk(height,stop,best-minimum);
            for(var first:sites)if(first!=middle)for(int a:first.approaches){
                double partial=fromStart[a]+fromMiddle[a];
                if(partial>=best)continue;
                for(var last:sites)if(last!=first && last!=middle)
                    for(int b:last.approaches)best=Math.min(best,partial+fromMiddle[b]);
            }
        }
        return best;
    }

    private static String distance(List<Double> routes,int i){
        return i<routes.size() && Double.isFinite(routes.get(i))?Long.toString(Math.round(routes.get(i))):"-";
    }

    private static int surface(ServerLevel world,int x,int z){
        var chunk=world.getChunk(x>>4,z>>4);
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
        BlockPos feet=new BlockPos(x,y,z);
        if(chunk.getBlockState(feet.below()).is(Blocks.SNOW))feet=feet.below();
        var ground=chunk.getBlockState(feet.below());
        if(!ground.isSolid() || !ground.getFluidState().isEmpty() || ground.is(Blocks.POWDER_SNOW))return CLOSED;
        for(var p:List.of(feet,feet.above())){
            var state=chunk.getBlockState(p);
            if(!state.getFluidState().isEmpty() || !(state.isAir() || state.is(Blocks.SNOW)
                    || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)))return CLOSED;
        }
        return feet.getY();
    }

    private static double[] walk(int[] height,int source,double limit){
        double[] cost=new double[height.length];
        Arrays.fill(cost,Double.POSITIVE_INFINITY);
        var queue=new PriorityQueue<>(Comparator.comparingDouble(Step::cost));
        queue.add(new Step(source,0));
        cost[source]=0;
        while(!queue.isEmpty()){
            var step=queue.remove();
            int i=step.index();
            if(step.cost()>cost[i])continue;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                int x=i%W+dx,z=i/W+dz;
                if(x<0 || z<0 || x>=W || z>=W || (dx==0 && dz==0))continue;
                int next=z*W+x;
                if(Math.abs(height[next]-height[i])>1)continue;
                boolean diagonal=dx!=0 && dz!=0;
                // Require a clear, level square for diagonals to avoid clipping corners.
                if(diagonal && (height[i+dx]!=height[i] || height[i+dz*W]!=height[i]
                        || height[next]!=height[i]))continue;
                double total=cost[i]+(diagonal?Math.sqrt(2):1);
                if(total<limit && total<cost[next]){
                    cost[next]=total;
                    queue.add(new Step(next,total));
                }
            }
        }
        return cost;
    }
}
