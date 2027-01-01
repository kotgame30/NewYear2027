package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.BathHouse",remap=false)
abstract class BathSiteMixin {
    @Inject(method="ensure",at=@At("HEAD"),cancellable=true)
    private static void market$original(ServerLevel l,CallbackInfoReturnable<Boolean> ci){if(SiteActors.owns("yeti"))ci.setReturnValue(true);}
    @Inject(method="sit",at=@At("HEAD"),cancellable=true)
    private static void market$sit(ServerPlayer p,BlockPos pos,CallbackInfoReturnable<Boolean> ci){
        if(SiteActors.owns("yeti"))ci.setReturnValue(SiteGuard.sit(p,pos));
    }
    @Inject(method="warmth",at=@At("HEAD"),cancellable=true)
    private static void market$warmth(ServerLevel level,CallbackInfo ci){if(SiteActors.owns("yeti"))ci.cancel();}
}
