package fw.aware;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Short local sight line. Same discrete integration and contact padding as a
 * regular Arrow, never a homing ray. All results are in world coordinates. */
final class BowArc {
    interface Pen { void line(Vec3 from,Vec3 to,double travelled); }
    record Stop(Vec3 at,double distance,BlockHitResult wall,boolean target){}
    /** Arrow hitbox has a half-block side. Ignore the thin dry perimeter
     * used by fluid contact; normalise the current for a non-player body. */
    private static Vec3 water(Player p,Vec3 at){
        var level=p.level();
        var cursor=new BlockPos.MutableBlockPos();
        double h=0,base=at.y+.001;
        Vec3 flow=Vec3.ZERO;
        int n=0;
        for(int x=(int)Math.floor(at.x-.249);x<at.x+.249;x++)
            for(int y=(int)Math.floor(base);y<at.y+.499;y++)
                for(int z=(int)Math.floor(at.z-.249);z<at.z+.249;z++){
                    cursor.set(x,y,z);
                    var state=level.getFluidState(cursor);
                    if(!state.is(FluidTags.WATER))continue;
                    double depth=y+state.getHeight(level,cursor)-base;
                    if(depth<0)continue;
                    h=Math.max(h,depth);
                    Vec3 v=state.getFlow(level,cursor);
                    flow=flow.add(h<.4?v.scale(h):v);n++;
                }
        if(h<=0)return null;
        return flow.lengthSqr()>0?flow.scale(1.0/n).normalize().scale(.014):Vec3.ZERO;
    }
    static Stop trace(Player p,Vec3 eye,Vec3 direction,double max,Pen pen){
        var level=p.level();
        Vec3 pos=eye.subtract(0,.1f,0),motion=p.getKnownMovement();
        Vec3 v=direction.normalize().scale(3).add(motion.x,p.onGround()?0:motion.y,motion.z);
        double total=0;
        for(int tick=0;tick<36&&total<max-.0001;tick++){
            Vec3 current=water(p,pos);
            if(current!=null)v=v.add(current);
            double speed=v.length();
            if(speed<.0001||!level.hasChunkAt(BlockPos.containing(pos)))break;
            Vec3 to=pos.add(v.scale(Math.min(1,(max-total)/speed)));
            var block=level.clip(new ClipContext(pos,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            boolean wall=block.getType()==HitResult.Type.BLOCK,body=false;
            if(wall)to=block.getLocation();
            // Don't expose hidden actors. Stop at the first inflated hitbox,
            // not the entity's feet reported by the vanilla projectile event.
            for(var e:level.getEntities(p,new AABB(pos,to).inflate(1.0),e->e.canBeHitByProjectile()
                    &&!e.isInvisibleTo(p)&&!e.isPassengerOfSameVehicle(p))){
                var box=e.getBoundingBox().inflate(.3f);
                if(box.contains(pos))return new Stop(pos,total,null,true);
                var contact=box.clip(pos,to);
                if(contact.isPresent()){to=contact.get();body=true;}
            }
            pen.line(pos,to,total);
            total+=pos.distanceTo(to);
            if(body||wall)return new Stop(to,total,body?null:block,body);
            v=v.scale(current!=null?.6f:.99f).subtract(0,.05,0);
            pos=to;
        }
        return new Stop(pos,total,null,false);
    }
}
