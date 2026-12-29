package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.Integrated",remap=false)
abstract class DockSiteMixin {
    @Inject(method="prepareShop",at=@At("HEAD"),cancellable=true)
    private void market$original(CallbackInfo ci){if(SiteActors.owns("grinch"))ci.cancel();}
    @Inject(method="spawnTrader",at=@At("HEAD"),cancellable=true)
    private void market$delay(BlockPos pos,CallbackInfo ci){if(SiteActors.owns("grinch"))ci.cancel();}
}
