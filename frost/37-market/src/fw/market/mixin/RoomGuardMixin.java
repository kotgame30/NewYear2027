package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.NpcBuildGuard",remap=false)
abstract class RoomGuardMixin {
    @Inject(method="contains",at=@At("HEAD"),cancellable=true)
    private static void market$guard(@Coerce Object site,BlockPos p,CallbackInfoReturnable<Boolean> ci){
        String id=switch(((Enum<?>)site).name()){
            case "BANYA"->"yeti";case "CROW"->"crow";case "WALRUS"->"walrus";case "SABLE"->"sable";default->"";
        };
        if(!id.isEmpty()&&SiteActors.owns(id))ci.setReturnValue(SiteGuard.at(id,p));
    }
}
