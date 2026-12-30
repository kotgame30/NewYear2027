package fw.aware.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The backpack opens ToolsScreen during ClientTick.Pre, consuming Z before the
 * skills' post-tick gate. Only replace that mod's original default. Explicit
 * options.txt bindings are applied later by Minecraft and remain untouched.
 */
@Pseudo
@Mixin(targets="com.tiviacz.travelersbackpack.handlers.ModClientEventHandler",remap=false)
abstract class BackpackKey {
    @ModifyArg(method="<clinit>",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/KeyMapping;<init>(Ljava/lang/String;ILjava/lang/String;)V"),
        index=1,require=0)
    private static int frosteye$tools(String action,int current,String category){
        return current==90&&"key.travelersbackpack.cycle_tool".equals(action)?71:current;
    }
}
