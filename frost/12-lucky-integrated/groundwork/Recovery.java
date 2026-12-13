package groundwork;

import java.io.IOException;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

final class Recovery {
    private final Integrated mod;

    Recovery(Integrated mod) { this.mod=mod; }

    private long survivalSeconds() {
        return System.currentTimeMillis()/1000-mod.store.view().getLongOr("frozenSeconds",0);
    }

    void death(LivingDeathEvent event) {
        if (!mod.ready() || mod.arena.active() || event.isCanceled()
                || !(event.getEntity() instanceof ServerPlayer p) || !Integrated.survival(p)
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker) || p==attacker
                || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)
                || mod.settings.cooldown()==0) return;
        var old = mod.store.view().getCompoundOrEmpty("recovery").getCompoundOrEmpty(p.getStringUUID());
        long seconds=survivalSeconds();
        if (old.getLongOr("eligible",0)>seconds || old.contains("pending")) return;
        var next = mod.store.edit();
        var record = SurvivalStore.child(SurvivalStore.child(next,"recovery"),p.getStringUUID());
        record.putString("pending",UUID.randomUUID().toString());
        record.putLong("eligible",seconds+mod.settings.cooldown());
        try { mod.store.commit(next); }
        catch(IOException failure) { Integrated.error("Recovery kit was not queued",failure); }
    }

    void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) tryKit(p);
    }

    void tryKit(ServerPlayer p) {
        if (!mod.ready() || mod.arena.active() || !p.isAlive() || !Integrated.survival(p)) return;
        var data=p.getPersistentData();
        var record = mod.store.view().getCompoundOrEmpty("recovery").getCompoundOrEmpty(p.getStringUUID());
        String id = record.getStringOr("pending","");
        if (id.isEmpty()) return;
        if (!data.getStringOr("lucky_kit","").equals(id)) {
            String former = data.getStringOr("lucky_kit","");
            long formerShield = data.getLongOr("lucky_shield",0);
            boolean ok = mod.inventoryTransaction(p,() -> {
                if (!Integrated.insert(p,new ItemStack(Items.BREAD,3)) || !Integrated.insert(p,new ItemStack(Items.STONE_AXE))) return false;
                data.putString("lucky_kit",id);
                data.putLong("lucky_shield",survivalSeconds()+mod.settings.shield());
                return true;
            },() -> {
                data.putString("lucky_kit",former);
                data.putLong("lucky_shield",formerShield);
            });
            if (!ok) return;
            p.sendSystemMessage(Component.literal("На восстановление: топор и 3 хлеба. Защита от игроков — "+
                mod.settings.shield()+" сек. или до твоей атаки."));
            System.out.println("LUCKY RECOVERY KIT "+p.getGameProfile().getName());
        }
        var next=mod.store.edit();
        SurvivalStore.child(SurvivalStore.child(next,"recovery"),p.getStringUUID()).remove("pending");
        try { mod.store.commit(next); }
        catch(IOException failure) { Integrated.error("Recovery remains queued",failure); }
    }

    void damage(LivingIncomingDamageEvent event) {
        if (!mod.ready() || event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p)
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker) || attacker==p) return;
        long seconds = survivalSeconds();
        var data = attacker.getPersistentData();
        if (data.getLongOr("lucky_shield",0)>seconds) {
            long old = data.getLongOr("lucky_shield",0);
            data.remove("lucky_shield");
            try { SurvivalStore.persist(mod.server,attacker); }
            catch(IOException failure) {
                data.putLong("lucky_shield",old);
                event.setCanceled(true);
                Integrated.error("Shield state could not be saved",failure);
                return;
            }
            attacker.sendSystemMessage(Component.literal("Ты атаковал: защита восстановления снята."));
        }
        if (p.getPersistentData().getLongOr("lucky_shield",0)>seconds) event.setCanceled(true);
    }
}
