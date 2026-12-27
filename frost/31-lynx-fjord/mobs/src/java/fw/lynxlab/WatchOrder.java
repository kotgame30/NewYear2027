package fw.lynxlab;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.core.BlockPos;

/** Per-victim bookings, on the server thread. Never change a swing already shown. */
final class WatchOrder {
    static final class Beats {
        private final ArrayList<Long> strikes=new ArrayList<>(4);
        boolean book(long now, int windup){
            strikes.removeIf(t->t<=now-12);
            long next=now+windup;
            for(long t:strikes)if(Math.abs(t-next)<12)return false;
            strikes.add(next);
            return true;
        }
    }
    private static final Map<ServerPlayer,Beats> windows=new WeakHashMap<>();
    static boolean book(ServerPlayer target,int windup){
        return target!=null&&windows.computeIfAbsent(target,k->new Beats()).book(target.level().getGameTime(),windup);
    }
    static boolean atPost(PathfinderMob mob,ServerPlayer p,double leash){
        var tags=mob.getPersistentData();
        if(!tags.contains("post"))return true;
        var post=BlockPos.of(tags.getLong("post"));
        return post.closerToCenterThan(p.position(),leash)&&Math.abs(p.getY()-post.getY())<6;
    }
    static double distance(PathfinderMob m, ServerPlayer p){
        double r=m.distanceToSqr(p);
        if(r<6.25||m.getLastHurtByMob()==p)return r;
        // A visible reserve guards its post. A second player can draw its own pair.
        int engaged=0;
        for(var a:p.level().getEntitiesOfClass(PathfinderMob.class,p.getBoundingBox().inflate(10,4,10),
                a->a!=m&&a.isAlive()&&(a instanceof SnowHound||a instanceof Patrol))){
            UUID target=a instanceof SnowHound dog?dog.focus:((Patrol)a).focus;
            if(p.getUUID().equals(target)&&++engaged>=2)return Double.POSITIVE_INFINITY;
        }
        return r+engaged*11;
    }
}
