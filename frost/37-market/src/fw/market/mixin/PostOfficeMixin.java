package fw.market.mixin;

import fw.market.SiteActors;
import fw.market.SiteGuard;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Groundwork keeps a second, immutable construction box around its old
 * merchant dock. Once the post office has moved, SiteGuard protects the
 * actual building (including its working doors). Release only the part of
 * the former dock that no longer belongs to the merchant. The square and
 * the campaign's world freeze are separate checks in Groundwork.
 */
@Mixin(targets="groundwork.Waystation",remap=false)
abstract class PostOfficeMixin {
    @Inject(method="contains",at=@At("RETURN"),cancellable=true)
    private static void market$relocated(BlockPos pos,CallbackInfoReturnable<Boolean> result){
        if(result.getReturnValueZ()&&SiteActors.owns("grinch")&&!SiteGuard.at("grinch",pos))
            result.setReturnValue(false);
    }
}
