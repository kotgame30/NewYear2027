package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.SableTailor",remap=false)
abstract class SableMotionMixin {
    @Inject(method="atSeat",at=@At("HEAD"),cancellable=true)
    private void market$seat(CallbackInfoReturnable<Boolean> cir){
        var f=SiteBook.moved("sable");
        if(f!=null){
            var e=(net.minecraft.world.entity.Entity)(Object)this;
            var p=f.source(e.position());
            cir.setReturnValue(Math.abs(p.x-(f.origin().getX()-1.5))<.065&&Math.abs(p.z-(f.origin().getZ()-.5))<.025);
        }
    }
    @ModifyArgs(method="tick",at=@At(value="INVOKE",target="Lgroundwork/SableTailor;walk(DD)Z"))
    private void market$aisle(Args args){
        var f=SiteBook.moved("sable");if(f==null)return;
        var point=f.map((Double)args.get(0),f.origin().getY(),(Double)args.get(1));
        args.set(0,point.x);args.set(1,point.z);
    }
    @ModifyConstant(method={"tick","face(Lnet/minecraft/server/level/ServerPlayer;)V"},constant=@Constant(floatValue=180.0f))
    private float market$turn(float angle){
        var f=SiteBook.moved("sable");return f==null?angle:f.yaw(angle);
    }
}
