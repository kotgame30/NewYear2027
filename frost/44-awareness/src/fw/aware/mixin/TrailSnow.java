package fw.aware.mixin;

import fw.aware.Trail;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import northatlas.SurvivalSkills;

@Mixin(value=PowderSnowBlock.class,remap=false)
abstract class TrailSnow {
    @Inject(method="canEntityWalkOnPowderSnow",at=@At("HEAD"),cancellable=true)
    private static void frosteye$surface(Entity e,CallbackInfoReturnable<Boolean> result){
        if(e instanceof Player p&&Trail.active(p,SurvivalSkills.SNOW)>=2)result.setReturnValue(true);
    }
    @Redirect(method="entityInside",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;makeStuckInBlock(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/Vec3;)V"))
    private void frosteye$slow(Entity e,BlockState state,Vec3 v){
        int r=e instanceof Player p?Trail.active(p,SurvivalSkills.SNOW):0;
        if(r>0)v=new Vec3(v.x+(1-v.x)*.5*r,v.y,v.z+(1-v.z)*.5*r);
        e.makeStuckInBlock(state,v);
    }
}
