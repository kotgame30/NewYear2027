package fw.aware.mixin;
import fw.aware.DefenseTargets;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="fw.rimewild.Combat",remap=false)
abstract class FrostDisk {
    @Inject(method="disk",at=@At("HEAD"))
    private static void frosteye$begin(@Coerce Mob m,Vec3 at,double r,double h,double damage,double force,CallbackInfo ci){
        if(m instanceof DefenseTargets.ForestLink link)link.frosteye$ground(true);
    }
    @Inject(method="disk",at=@At("RETURN"))
    private static void frosteye$end(@Coerce Mob m,Vec3 at,double r,double h,double damage,double force,CallbackInfo ci){
        if(m instanceof DefenseTargets.ForestLink link)link.frosteye$ground(false);
    }
}
