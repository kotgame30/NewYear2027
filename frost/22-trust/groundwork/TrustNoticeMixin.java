package groundwork.mixin;

import groundwork.Integrated;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the advancement, its criteria and the private toast. Only the public announcement can reveal a prize. */
@Mixin(PlayerList.class)
abstract class TrustNoticeMixin {
    @Inject(method="broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V",at=@At("HEAD"),cancellable=true)
    private void privateAdvancement(Component text,boolean overlay,CallbackInfo callback){
        if(!overlay&&Integrated.privateAwards()&&text.getContents() instanceof TranslatableContents t
                &&t.getKey().startsWith("chat.type.advancement."))callback.cancel();
    }
}
