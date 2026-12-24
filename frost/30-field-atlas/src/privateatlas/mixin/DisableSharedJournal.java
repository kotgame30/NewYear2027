package privateatlas.mixin;
import hunternif.mc.impl.atlas.core.PlayerEventHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=PlayerEventHandler.class,remap=false)
abstract class DisableSharedJournal {
    @Inject(method="onPlayerLogin",at=@At("HEAD"),cancellable=true)
    private static void privateAtlas$skipSync(ServerPlayer p,CallbackInfo ci){ci.cancel();}
    @Inject(method="onPlayerTick",at=@At("HEAD"),cancellable=true)
    private static void privateAtlas$skipScan(Player p,CallbackInfo ci){ci.cancel();}
}
