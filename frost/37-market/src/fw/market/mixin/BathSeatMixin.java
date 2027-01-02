package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.BathSeat",remap=false)
abstract class BathSeatMixin {
    @Inject(method="getDismountLocationForPassenger",at=@At("HEAD"),cancellable=true)
    private void market$exit(net.minecraft.world.entity.LivingEntity rider,CallbackInfoReturnable<Vec3> ci){
        var f=SiteBook.moved("yeti");if(f==null)return;
        var seat=(net.minecraft.world.entity.Entity)(Object)this;
        var old=f.source(seat.position());
        if(Math.abs(old.y-65.48)<.1){
            var goal=f.map(old.x,65.05,old.z-1.8);
            for(double dz:new double[]{0,.35,-.3}){
                var point=goal.add(f.degrees()%180==0?0:dz,0,f.degrees()%180==0?dz:0);
                if(seat.level().noCollision(rider,rider.getDimensions(rider.getPose()).makeBoundingBox(point))){ci.setReturnValue(point);return;}
            }
            ci.setReturnValue(seat.position());
        }
    }
}
