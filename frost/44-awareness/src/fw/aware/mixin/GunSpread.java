package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import com.tacz.guns.item.ModernKineticGunItem;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
@Mixin(value=ModernKineticGunItem.class,remap=false)
abstract class GunSpread {
    @ModifyVariable(method="doBulletSpread",at=@At("HEAD"),argsOnly=true,ordinal=1)
    private float frosteye$cone(float base,ShooterDataHolder holder,ItemStack stack,LivingEntity who,
            Projectile bullet,int pellet,float speed,float spread,float pitch,float yaw){
        return Firearms.prepare(who,stack,bullet,pellet,base,holder);
    }
}
