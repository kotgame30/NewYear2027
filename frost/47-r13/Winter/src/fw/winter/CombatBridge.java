package fw.winter;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import com.alrex.parcool.common.Parkourability;
import com.alrex.parcool.common.action.impl.*;
import net.bettercombat.api.MinecraftClient_BetterCombat;
import net.bettercombat.logic.WeaponRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import static com.alrex.parcool.common.action.ParCoolActions.*;

@EventBusSubscriber(modid="frostwinter", value=Dist.CLIENT)
public final class CombatBridge {
    private CombatBridge() {}

    // The first input owns the motion until it ends. Let Better Combat finish
    // both the upswing and the hitting phase, without resetting its combo.
    @SubscribeEvent
    public static void beforeMove(ParCoolActionEvent.TryToStart event) {
        Minecraft client = Minecraft.getInstance();
        if (event.getPlayer() != client.player) return;
        var action = event.getAction();
        if (!(action instanceof Slide || action instanceof HangOn || action instanceof ClimbUp
                || action instanceof Vault || action instanceof Crawl)) return;
        // ParCool starts a slide through Crawl. Holding the ledge key before
        // a jump should not pin a stationary player to the ground.
        if (action instanceof Crawl && (!client.player.onGround() ||
                (!client.player.isSprinting() && !client.player.hasPose(net.minecraft.world.entity.Pose.SWIMMING)))) {
            event.setCanceled(true);
            return;
        }
        var combat = (MinecraftClient_BetterCombat)(Object)client;
        if (combat.getUpswingTicks() > 0 || combat.isWeaponSwingInProgress()) event.setCanceled(true);
    }

    public static boolean busyWithWeapon(LocalPlayer player) {
        if (player == null || player.isSpectator()) return false;
        var parkour = Parkourability.get(player);
        if (parkour == null || !(parkour.get(SLIDE).isDoing() || parkour.get(VAULT).isDoing()
                || parkour.get(HANG_ON).isDoing() || parkour.get(CLIMB_UP).isDoing())) return false;
        var weapon = WeaponRegistry.getAttributes(player.getMainHandItem());
        return weapon != null && weapon.attacks() != null && weapon.attacks().length != 0;
    }
}
