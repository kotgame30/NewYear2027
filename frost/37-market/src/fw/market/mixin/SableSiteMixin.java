package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.SableWorkshop",remap=false)
abstract class SableSiteMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void market$original(CallbackInfo ci){if(SiteActors.owns("sable"))ci.cancel();}
    @ModifyVariable(method="contains",at=@At("HEAD"),argsOnly=true)
    private static BlockPos market$bounds(BlockPos p){
        var f=SiteBook.moved("sable");return f==null?p:f.source(p);
    }
}
