package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Pseudo
@Mixin(targets="northatlas.AtlasScreen",remap=false)
abstract class AtlasPinsMixin {
    @Redirect(method="chart",require=0,expect=0,at=@At(value="FIELD",target="Lnorthatlas/Sites;x:I"))
    private int market$x(@Coerce Object site){return fw.market.client.SiteView.pin(site,true);}
    @Redirect(method="chart",require=0,expect=0,at=@At(value="FIELD",target="Lnorthatlas/Sites;z:I"))
    private int market$z(@Coerce Object site){return fw.market.client.SiteView.pin(site,false);}
}
