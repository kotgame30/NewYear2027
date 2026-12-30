package fw.honors.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fw.honors.Ledger;
import net.minecraft.server.level.ServerPlayer;
import northatlas.AtlasMod;
import northatlas.Sites;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The second read is in the accepted, previously unseen NPC branch.
 * Mirror the discovery immediately without changing the original bit field. */
@Mixin(value=AtlasMod.class,remap=false)
abstract class DiscoveryMixin {
    @ModifyExpressionValue(method="discover",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,
        target="Lnorthatlas/AtlasData$Page;seen:I",ordinal=1))
    private static int honor$discover(int previous,@Local(argsOnly=true) ServerPlayer player,@Local Sites site){
        Ledger.atlas(player,false,previous|site.bit(),0);
        return previous;
    }
}
