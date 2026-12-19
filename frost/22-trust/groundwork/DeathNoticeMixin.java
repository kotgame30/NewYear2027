package groundwork.mixin;

import groundwork.Integrated;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Unique;

/** Leave the victim's death screen and vanilla team visibility alone. Never forward an item hover to others. */
@Mixin(ServerPlayer.class)
abstract class DeathNoticeMixin {
    @Unique private Component frost$publicDeath(Component original) {
        if(!Integrated.privateAwards())return original;
        ServerPlayer victim=(ServerPlayer)(Object)this;
        Component name=Component.literal(victim.getGameProfile().getName());
        if(victim.getKillCredit() instanceof ServerPlayer killer && killer!=victim)
            return Component.translatable("death.attack.player",name,Component.literal(killer.getGameProfile().getName()));
        if(original.getContents() instanceof TranslatableContents text && text.getKey().endsWith(".item"))
            return Component.translatable("death.attack.generic",name);
        return original;
    }

    @ModifyArg(method="die",at=@At(value="INVOKE",target="Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"),index=0)
    private Component frost$all(Component original){return frost$publicDeath(original);}

    @ModifyArg(method="die",at=@At(value="INVOKE",target="Lnet/minecraft/server/players/PlayerList;broadcastSystemToTeam(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;)V"),index=1)
    private Component frost$team(Component original){return frost$publicDeath(original);}

    @ModifyArg(method="die",at=@At(value="INVOKE",target="Lnet/minecraft/server/players/PlayerList;broadcastSystemToAllExceptTeam(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;)V"),index=1)
    private Component frost$others(Component original){return frost$publicDeath(original);}
}
