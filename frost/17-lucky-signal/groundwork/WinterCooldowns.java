package groundwork;

import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Keep the two 0.8.6 game-time deadlines on the replacement player. Never copy a whole player tag. */
@EventBusSubscriber(modid="luckygroundwork")
public final class WinterCooldowns {
    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var previous = event.getOriginal().getPersistentData();
        var current = player.getPersistentData();
        for (String key : new String[]{"FrostBanyaNextWarmth", "FrostCrowNextTrade"}) {
            if (previous.contains(key, Tag.TAG_LONG)) current.putLong(key,previous.getLong(key));
        }
    }
}
