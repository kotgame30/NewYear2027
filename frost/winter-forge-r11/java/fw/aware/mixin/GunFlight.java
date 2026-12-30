package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import com.tacz.guns.entity.EntityKineticBullet;
@Mixin(value=EntityKineticBullet.class,remap=false)
abstract class GunFlight implements Firearms.Flight,fw.aware.NightArms.Bullet {
    @Shadow private net.minecraft.world.phys.Vec3 startPos;
    @Unique private fw.aware.NightArms.Round frosteye$round;
    @Unique private int frosteye$pellet;
    @Override public void frosteye$arm(fw.aware.NightArms.Round r,int pellet){frosteye$round=r;frosteye$pellet=pellet;}
    @Override public fw.aware.NightArms.Round frosteye$round(){return frosteye$round;}
    @Override public int frosteye$pellet(){return frosteye$pellet;}
    @Override public void frosteye$origin(net.minecraft.world.phys.Vec3 origin){startPos=origin;}
    @org.spongepowered.asm.mixin.injection.Inject(method="onHitBlock",at=@org.spongepowered.asm.mixin.injection.At("HEAD"))
    private void frosteye$stone(net.minecraft.world.phys.BlockHitResult h,net.minecraft.world.phys.Vec3 a,net.minecraft.world.phys.Vec3 b,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        fw.aware.NightArms.wall((EntityKineticBullet)(Object)this,h);
    }
    @org.spongepowered.asm.mixin.injection.Inject(method="onHitEntity",at=@org.spongepowered.asm.mixin.injection.At("HEAD"))
    private void frosteye$body(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        fw.aware.NightArms.contact((EntityKineticBullet)(Object)this);
    }
    @Shadow private float distanceAmount;
    @Shadow private float armorIgnore;
    @Unique private Firearms.Shot frosteye$ticket;
    // distanceAmount is local to this projectile. Never modify the shared damage table.
    @Override public void frosteye$mark(float factor,Firearms.Shot group){
        distanceAmount*=factor;frosteye$ticket=group;
        if(group!=null&&group.armor>0)armorIgnore=Math.min(1,armorIgnore+group.armor);
    }
    @Inject(method="onBulletTick",at=@At("HEAD"))
    private void frosteye$suppress(CallbackInfo ci){
        if(frosteye$ticket!=null)fw.aware.GunMaster.fly((EntityKineticBullet)(Object)this,frosteye$ticket);
    }
    @Override public Firearms.Shot frosteye$group(){return frosteye$ticket;}
}
