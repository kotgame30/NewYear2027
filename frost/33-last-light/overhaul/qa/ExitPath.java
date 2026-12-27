package d03;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Walk-only recovery for the QA pilot. A fight can end on either side of the tree.
 * Use the live collision shapes, not a command, to find a way around roots and easels.
 */
final class ExitPath {
    static boolean clear(Level l, AABB area){return !l.getBlockCollisions(null,area).iterator().hasNext();}
    static boolean stand(Level l,BlockPos b){
        double x=b.getX()+.5,y=b.getY(),z=b.getZ()+.5;
        var body=new AABB(x-.401,y+.003,z-.401,x+.401,y+1.84,z+.401);
        return clear(l,body)&&!clear(l,body.move(0,-.013,0));
    }
    static double radius(BlockPos p){return Math.hypot(p.getX()-2168,p.getZ()+2832);}
    static boolean radial(BlockPos from,BlockPos to){
        double a=radius(from),b=radius(to);
        return b>8.5||b>a;
    }
    static List<Vec3> adapt(Level l, Vec3 start, List<Vec3> old){
        if(start.y>=120)return old;
        boolean direct=Math.abs(start.y-65)<1.02;
        Vec3 first=old.getFirst();
        if(direct)for(int j=0;j<129;j++){
            BlockPos b=BlockPos.containing(start.lerp(first,j/128.).x,65,start.lerp(first,j/128.).z);
            if(!stand(l,b)||radius(b)<8.7){direct=false;break;}
        }
        if(direct)return old;
        var todo=new ArrayDeque<BlockPos>();
        var prev=new HashMap<BlockPos,BlockPos>();
        BlockPos at=BlockPos.containing(start),goal=BlockPos.containing(old.getLast());
        if(!stand(l,at)){
            for(int y=65;y<=69;y++){
                var test=new BlockPos(at.getX(),y,at.getZ());
                if(stand(l,test)){at=test;break;}
            }
        }
        todo.add(at);prev.put(at,at);
        while(!todo.isEmpty()){
            BlockPos b=todo.removeFirst();
            if(b.equals(goal)){
                var route=new ArrayList<Vec3>();
                for(BlockPos k=b;!k.equals(at);k=prev.get(k))route.add(Vec3.atBottomCenterOf(k));
                Collections.reverse(route);
                System.out.printf("D03 DETOUR %s path=%s n=%d%n",start,route.isEmpty()?"plate":route.getFirst(),route.size());
                return route.isEmpty()?List.of(Vec3.atBottomCenterOf(b)):route;
            }
            for(var side:List.of(b.south(),b.east(),b.west(),b.north())){
                if(side.getX()<2140||side.getX()>2196||side.getZ()< -2859||side.getZ()> -2803||!radial(b,side))continue;
                for(int dy:new int[]{0,-1,1}){
                    var next=side.above(dy);
                    if(next.getY()<65||next.getY()>69||prev.containsKey(next)||!stand(l,next))continue;
                    prev.put(next,b);
                    todo.addLast(next);
                    break;
                }
            }
        }
        throw new IllegalStateException("QA could not find a walkable exit at "+start);
    }
}
