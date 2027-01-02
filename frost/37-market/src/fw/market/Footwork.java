package fw.market;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/**
 * Short, flat paths within one surveyed forecourt. Vanilla pathfinding treats the
 * parked Gelik as air. Here the chassis, spare wheel, open doors, other shoppers
 * and block shapes all occupy space in the same graph. No terrain changes.
 */
final class Footwork {
    enum Goal { WALK, ANGLE, SPACE, RETURN }
    enum Result { MOVING, THERE, BLOCKED }
    private static final double STRIDE=.50, LIMIT=6.25, R=.338;
    private static final int N=25,M=N*N;
    private final Foma f;
    private final ArrayDeque<Vec3> route=new ArrayDeque<>();
    private Goal goal;
    private Vec3 anchor,progress;
    private LivingEntity enemy;
    private long planned,retry,advanced;
    private int stalls;

    Footwork(Foma f){this.f=f;}
    void cancel(){
        goal=null;enemy=null;anchor=progress=null;stalls=0;retry=0;route.clear();
    }
    private static double distance(Vec3 a,Vec3 b){
        double x=a.x-b.x,z=a.z-b.z;
        return Math.sqrt(x*x+z*z);
    }
    private boolean floor(Vec3 p){
        var level=f.level();
        var tile=BlockPos.containing(p);
        if(!level.isLoaded(tile)||!level.getWorldBorder().isWithinBounds(tile))return false;
        var state=level.getBlockState(tile);
        var ground=tile.below();
        return state.getFluidState().isEmpty()&&!state.is(Blocks.POWDER_SNOW)&&
            level.getBlockState(ground).isFaceSturdy(level,ground,Direction.UP);
    }
    // The entire graph lies in one horizontal plane. A full grid search may
    // sample the same ground tile dozens of times. Never reuse it next tick.
    private final class Surface {
        private static final int WIDTH=15;
        private final int left,back;
        private final byte[] cells=new byte[WIDTH*WIDTH];
        Surface(Vec3 origin){
            var tile=BlockPos.containing(origin);
            left=tile.getX()-WIDTH/2;back=tile.getZ()-WIDTH/2;
        }
        boolean solid(Vec3 p){
            int x=(int)Math.floor(p.x)-left,z=(int)Math.floor(p.z)-back;
            if(x<0||x>=WIDTH||z<0||z>=WIDTH)return floor(p);
            int i=z*WIDTH+x;
            if(cells[i]==0)cells[i]=(byte)(floor(p)?1:-1);
            return cells[i]>0;
        }
    }
    private boolean collider(Entity e){
        return e.isAlive()&&!e.isSpectator()&&(e instanceof Gelik g?g.obstacle():
            e instanceof LivingEntity||e.canBeCollidedWith()||e.isVehicle());
    }
    private boolean sweep(Vec3 a,Vec3 b,List<AABB> edges,Surface surface){
        int steps=Math.max(1,(int)Math.ceil(distance(a,b)/.28));
        for(int i=1;i<=steps;i++){
            Vec3 p=i==steps?b:a.lerp(b,(double)i/steps);
            if(!(surface==null?floor(p):surface.solid(p)))return false;
        }
        Vec3 u=a.add(0,1,0),v=b.add(0,1,0);
        double x0=Math.min(a.x,b.x),x1=Math.max(a.x,b.x),z0=Math.min(a.z,b.z),z1=Math.max(a.z,b.z);
        for(AABB box:edges){
            if(x1<box.minX||x0>box.maxX||z1<box.minZ||z0>box.maxZ)continue;
            if(box.contains(u)){
                // Somebody walked up against the actor. Allow only a step out.
                if(v.distanceToSqr(box.getCenter())<=u.distanceToSqr(box.getCenter()))return false;
            }else if(box.contains(v)||box.clip(u,v).isPresent())return false;
        }
        return true;
    }
    private List<AABB> barriers(AABB search,double y){
        List<AABB> edges=new ArrayList<>();
        var level=f.level();
        for(var shape:level.getBlockCollisions(f,search))for(var box:shape.toAabbs())add(edges,box,y);
        for(var e:level.getEntities(f,search,this::collider))add(edges,e.getBoundingBox(),y);
        return edges;
    }
    private static void add(List<AABB> into,AABB box,double y){
        if(box.maxY>y+.135&&box.minY<y+1.96)into.add(new AABB(box.minX-R,y,box.minZ-R,box.maxX+R,y+2,box.maxZ+R));
    }
    private Vec3 flat(Vec3 v){return new Vec3(v.x,f.local(0,0,0).y,v.z);}
    private static boolean occupied(Vec3 v,List<AABB> boxes){
        for(var box:boxes)if(box.contains(v.x,v.y+1,v.z))return true;
        return false;
    }
    private record Node(int i,double distance){}
    private boolean find(Vec3 start,Vec3 to){
        var origin=f.local(0,0,0);
        boolean exact=enemy==null;
        if(exact){
            // A guest in the destination doorway makes every route to that
            // exact point impossible. Retry later instead of exploring the lot.
            if(!floor(to))return false;
            var lane=barriers(corridor(start,to),origin.y);
            if(occupied(to,lane))return false;
            if(sweep(start,to,lane,null)){route.add(to);return true;}
        }else if(!f.guard.perceived(enemy))return false;
        var area=AABB.ofSize(origin.add(0,1,0),14,1.98,14);
        var edges=barriers(area,origin.y);
        var surface=new Surface(origin);
        var sight=exact?null:f.guard.firingPositions(area,enemy);
        boolean backing=goal==Goal.SPACE;
        double ideal=enemy instanceof net.minecraft.world.entity.monster.Creeper?5.8:4.4;
        double minimum=backing?Math.max(2.6,distance(start,to)+.64):1.55;
        var points=new Vec3[M];
        var cost=new double[M];Arrays.fill(cost,Double.POSITIVE_INFINITY);
        var parents=new int[M];
        var queue=new PriorityQueue<Node>(Comparator.comparingDouble(Node::distance));
        for(int i=0;i<M;i++){
            double x=(i%N-N/2)*STRIDE,z=(i/N-N/2)*STRIDE;
            if(x*x+z*z>LIMIT*LIMIT)continue;
            Vec3 v=origin.add(x,0,z);
            if(!surface.solid(v)||occupied(v,edges))continue;
            points[i]=v;
            double initial=distance(v,start);
            if(initial<=1.12&&sweep(start,v,edges,surface)){
                cost[i]=initial;parents[i]=-1;queue.add(new Node(i,initial));
            }
        }
        int end=-1;
        double best=Double.POSITIVE_INFINITY;
        while(!queue.isEmpty()){
            var head=queue.poll();int i=head.i;
            if(head.distance>best)break;
            if(head.distance!=cost[i])continue;
            Vec3 v=points[i];double d=distance(v,to);
            if(exact){
                if(d<1.6&&cost[i]+d<best&&sweep(v,to,edges,surface)){
                    best=cost[i]+d;end=i;
                }
            }else{
                double rating=cost[i]+Math.max(0,ideal-d)*(backing?2.45:.90)+Math.max(0,d-7)*.55;
                if(d>minimum&&d<10.5&&rating<best&&cost[i]>.36&&sight.usable(v)){
                    // A small margin on each side avoids choosing the first pixel
                    // past the spare wheel, without ruling out a narrow gap.
                    Vec3 offset=new Vec3(v.z-to.z,0,to.x-v.x).scale(.24/d);
                    if(!sight.usable(v.add(offset))||!sight.usable(v.subtract(offset)))rating+=1.05;
                    if(rating<best){best=rating;end=i;}
                }
            }
            int x=i%N,z=i/N;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                if((dx|dz)==0||x+dx<0||x+dx>=N||z+dz<0||z+dz>=N)continue;
                int k=i+dx+dz*N;
                double price=cost[i]+(dx*dz!=0?.70710678:STRIDE);
                if(points[k]==null||price>=cost[k]||price>=best)continue;
                if(!sweep(v,points[k],edges,surface))continue;
                parents[k]=i;cost[k]=price;queue.add(new Node(k,price));
            }
        }
        if(end<0)return false;
        var path=new ArrayList<Vec3>();
        if(exact)path.add(to);
        for(int i=end;i>=0;i=parents[i])path.add(points[i]);
        // Keep only corners with a clear, full-body segment between them.
        for(int i=path.size()-1;i>=0;i--){
            for(int j=0;j<i;j++)if(sweep(start,path.get(j),edges,surface)){i=j;break;}
            start=path.get(i);route.add(start);
        }
        return true;
    }
    Result walk(Vec3 point,boolean returning){
        return follow(returning?Goal.RETURN:Goal.WALK,flat(point),null);
    }
    Result flank(LivingEntity target,boolean retreat){
        return follow(retreat?Goal.SPACE:Goal.ANGLE,flat(target.position()),target);
    }
    boolean finishingFlank(LivingEntity target){
        return goal==Goal.ANGLE&&enemy==target&&!route.isEmpty()&&flank(target,false)==Result.MOVING;
    }
    private static AABB corridor(Vec3 a,Vec3 b){
        return new AABB(a,b).inflate(R+.014,0,R+.014).expandTowards(0,1.96,0);
    }
    private Result follow(Goal intent,Vec3 to,LivingEntity target){
        long now=Ledger.now();
        var start=flat(f.position());
        if(intent!=goal||enemy!=target||target==null&&distance(to,anchor)>.12){
            cancel();goal=intent;enemy=target;anchor=to;
        }
        if(enemy==null&&distance(to,start)<.10){cancel();f.routine.halt();return Result.THERE;}
        if(target!=null&&now-planned>10&&distance(to,anchor)>1.35){route.clear();retry=0;}
        if(progress==null||distance(start,progress)>.23){
            progress=start;advanced=now;stalls=0;
        }else if(now-advanced>12){
            route.clear();advanced=now;stalls++;
        }
        if(stalls>2||now<retry){f.routine.halt();return Result.BLOCKED;}
        if(route.isEmpty()){
            anchor=to;planned=now;
            if(!find(start,to)){
                retry=now+9;f.routine.halt();return Result.BLOCKED;
            }
        }
        // The last few centimetres do not matter at the destination, but
        // cutting a corner early can put the shoulder back into the door and
        // trigger a full replan. The graph allows .013 m beyond body width.
        while(!route.isEmpty()&&distance(route.getFirst(),start)<(route.size()==1?.098:.012))route.removeFirst();
        if(route.isEmpty()){cancel();f.routine.halt();return Result.THERE;}
        var delta=route.getFirst().subtract(start);
        double speed=intent==Goal.WALK?.106:intent==Goal.SPACE?.137:.151;
        double remaining=delta.length();
        double stride=Math.min(speed,remaining*(route.size()==1?.78:1));
        Vec3 move=delta.scale(stride/remaining);
        Vec3 next=start.add(move);
        if(!sweep(start,next,barriers(corridor(start,next),start.y),null)){
            route.clear();retry=now+2;f.routine.halt();return Result.BLOCKED;
        }
        f.setDeltaMovement(move.x,f.getDeltaMovement().y,move.z);
        return Result.MOVING;
    }
}
