package privateatlas.mixin;
import hunternif.mc.impl.atlas.core.watcher.DeathWatcher;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=DeathWatcher.class,remap=false)
abstract class DisableServerDeathMark {
    @Inject(method="onPlayerDeath",at=@At("HEAD"),cancellable=true)
    private static void privateAtlas$skip(Player p,CallbackInfo ci){if(!p.level().isClientSide())ci.cancel();}
}
