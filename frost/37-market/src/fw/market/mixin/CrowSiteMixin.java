package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.CrowTower",remap=false)
abstract class CrowSiteMixin {
    @Inject(method="ensure",at=@At("HEAD"),cancellable=true)
    private static void market$original(ServerLevel level,CallbackInfoReturnable<Boolean> ci){
        if(SiteActors.owns("crow"))ci.setReturnValue(true);
    }
}
