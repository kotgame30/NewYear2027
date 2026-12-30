package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import com.tacz.guns.entity.EntityKineticBullet;
@Mixin(value=EntityKineticBullet.class,remap=false)
abstract class GunFlight implements Firearms.Flight {
    @Shadow private float distanceAmount;
    @Unique private Firearms.Shot frosteye$ticket;
    // distanceAmount is local to this projectile. Never modify the shared damage table.
    @Override public void frosteye$mark(float factor,Firearms.Shot group){
        distanceAmount*=factor;frosteye$ticket=group;
    }
    @Inject(method="onBulletTick",at=@At("HEAD"))
    private void frosteye$suppress(CallbackInfo ci){
        if(frosteye$ticket!=null)fw.aware.GunMaster.fly((EntityKineticBullet)(Object)this,frosteye$ticket);
    }
    @Override public Firearms.Shot frosteye$group(){return frosteye$ticket;}
}
