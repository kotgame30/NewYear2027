package fw.aware.mixin;
import com.tiviacz.travelersbackpack.common.ServerActions;
import fw.aware.TrailPocket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo @Mixin(value=ServerActions.class,remap=false)
abstract class PackUnload {
    @Inject(method="unequipBackpack",at=@At("HEAD"),cancellable=true)
    private static void frosteye$supplies(Player p,CallbackInfoReturnable<Boolean> ci){
        if(p instanceof ServerPlayer sp&&p.isAlive()&&TrailPocket.occupied(p)){
            p.displayClientMessage(Component.literal("Сначала разгрузите вьючный карман"),true);ci.setReturnValue(false);
        }
    }
}
