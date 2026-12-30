package fw.season.inject;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Match the exact fractional border before the local controller predicts a move.
 * Server checks still run for other vehicles and for clients without this projection. */
@Mixin(Boat.class)
abstract class BoatLimit {
    @ModifyArg(method="tick", at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/vehicle/Boat;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"), index=1)
    private Vec3 season$steer(Vec3 motion){
        var hull=(Boat)(Object)this;
        var level=hull.level();
        if(!level.isClientSide || level.dimension()!=Level.OVERWORLD ||
            !(hull.getControllingPassenger() instanceof Player rider) || !rider.isReducedDebugInfo())return motion;
        var b=level.getWorldBorder();
        double pad=hull.getPassengers().size()>1 ? .95 : hull.getBbWidth()*.5+.01;
        double dx=season$along(hull.getX(),motion.x,b.getMinX()+pad,b.getMaxX()-pad);
        double dz=season$along(hull.getZ(),motion.z,b.getMinZ()+pad,b.getMaxZ()-pad);
        if(dx==motion.x && dz==motion.z)return motion;
        hull.setDeltaMovement(dx==motion.x?motion.x:0,motion.y,dz==motion.z?motion.z:0);
        return new Vec3(dx,motion.y,dz);
    }
    @org.spongepowered.asm.mixin.Unique
    private static double season$along(double start,double step,double low,double high){
        if(step>0 && start+step>high)return Math.max(0,high-start);
        if(step<0 && start+step<low)return Math.min(0,low-start);
        return step;
    }
}
