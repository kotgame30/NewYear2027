package frostbases;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Clean air has a small physical effect even when the injection valve is shut.
 * Only loose paper and feathers dropped by the operator can be used as telltales.
 * No living targets, inventories, hoppers, projectiles, or other players' drops. */
final class AirCurrent {
    private AirCurrent(){}
    private static boolean light(Station f,ItemEntity item){
        if(!item.isAlive() || item.isPassenger() || item.isNoGravity() || item.hasPickUpDelay() ||
            item.isInWater() || !Sensors.valid(f,item))return false;
        var stack=item.getItem();
        if(!stack.is(Items.PAPER) && !stack.is(Items.FEATHER) || !stack.getComponentsPatch().isEmpty())return false;
        var owner=item.getOwner();
        return owner!=null && owner.isAlive() && owner.getUUID().equals(f.n.owner());
    }
    static void breathe(Station f,AirRoute route,boolean supply,int rate,long time){
        int count=route.ports.size();
        if(rate<=0 || count==0)return;
        // Bound both queries and acceleration. A manifold divides one fan's
        // flow. A loose sheet can only take one impulse per stroke here.
        int tested=Math.min(4,count);
        double pressure=Math.clamp((double)rate/Rules.AIR_RATE.get(),.18,1.8);
        double reach=Math.min(3.1,1.85+1.15*pressure/Math.sqrt(count));
        var moved=new ArrayList<ItemEntity>(4);
        var nearby=new ArrayList<ItemEntity>(3);
        for(int i=0;i<tested && moved.size()<4;i++){
            var port=route.ports.get(Math.floorMod(time/5+i,count));
            Vec3 from=port.centre(),axis=Vec3.atLowerCornerOf(port.side().getNormal());
            var zone=new AABB(from,from.add(axis.scale(reach))).inflate(.61);
            nearby.clear();
            f.level().getEntities(EntityTypeTest.forClass(ItemEntity.class),zone,
                e->light(f,e) && !moved.contains(e),nearby,3);
            for(var item:nearby){
                Vec3 pos=item.getBoundingBox().getCenter(),relative=pos.subtract(from);
                double distance=relative.dot(axis);
                if(distance<.06 || distance>reach || relative.lengthSqr()-distance*distance>.61*.61 ||
                    !AirRoute.clear(f,from,pos) || !Sensors.open(f,from,pos,ClipContext.Fluid.ANY))continue;
                double sign=supply?1:-1;
                Vec3 speed=item.getDeltaMovement();
                double room=.136-speed.dot(axis)*sign;
                if(room<=0 || speed.lengthSqr()>.0484)continue;
                double push=Math.min(room,(.095-.04*distance/reach)*pressure/Math.sqrt(count));
                if(axis.y*sign>0)push=Math.min(room,push+.050);
                Vec3 impulse=axis.scale(sign*push);
                // Leave a margin even for a slide over ice at the edge of a base.
                Vec3 limit=pos.add(axis.scale(sign*1.6));
                if(!AirRoute.clear(f,pos,limit) || !AirRoute.same(f,BlockPos.containing(pos.add(speed.add(impulse).scale(6)))))continue;
                item.push(impulse.x,impulse.y,impulse.z);
                moved.add(item);
                if(moved.size()==4)break;
            }
        }
    }
}
