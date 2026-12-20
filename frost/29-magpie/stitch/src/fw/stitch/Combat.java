package fw.stitch;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import fw.stitch.StitchRules.Action;

public final class Combat {
    // Session-local identity prevents an old loop passing to a replacement entity after a respawn.
    private record Loop(ServerLevel level, ServerPlayer owner, long end) {}
    private final Map<LivingEntity,Loop> loops = new IdentityHashMap<>();
    private final Map<ServerPlayer,Swing> attempts = new IdentityHashMap<>();

    private static final class Swing {
        final LivingEntity target;
        final long tick;
        final float charge;
        final double angle;
        float hp;
        float raw;
        DamageSource source;
        Loop loop;
        Action proposal = Action.REJECT;

        Swing(ServerPlayer attacker, LivingEntity target) {
            this.target = target;
            tick = attacker.serverLevel().getGameTime();
            charge = attacker.getAttackStrengthScale(.5f); // same partial tick as Player.attack
            angle = StitchRules.bearing(target.yBodyRot, attacker.getX()-target.getX(), attacker.getZ()-target.getZ());
            hp = target.getHealth();
        }

        void log(ServerPlayer player, Action action, float after) {
            Stitch.LOG.info(String.format(Locale.ROOT,
                    "[STITCH] t=%d action=%s owner=%d target=%d charge=%.3f angle=%.1f raw=%.2f hp=%.2f->%.2f dealt=%.2f",
                    tick, action, player.getId(), target.getId(), charge, angle, raw, hp, after, hp - after));
        }
    }

    public Combat(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, this::attack);
        bus.addListener(EventPriority.LOWEST, this::incoming);
        bus.addListener(this::confirmed);
        bus.addListener(this::tick);
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> remove(e.getEntity(), "DEATH"));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> remove(e.getEntity(), "LEAVE"));
        bus.addListener((EntityLeaveLevelEvent e) -> remove(e.getEntity(), "LEAVE"));
        bus.addListener((ServerStoppedEvent e) -> { attempts.clear(); loops.clear(); });
    }

    private void attack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof LivingEntity target)
                || !player.getMainHandItem().is(Stitch.item()) || !Stitch.active(player.serverLevel())
                || !BlueAccess.canStitch(player,target)
                || !player.isAlive() || player.isSpectator() || player == target || !target.isAlive()
                || target.isSpectator() || target instanceof ArmorStand || target.level() != player.level()) return;
        Swing previous = attempts.put(player, new Swing(player, target));
        if (previous != null) reject(player, previous);
    }

    private void incoming(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player
                || !source.is(DamageTypes.PLAYER_ATTACK)) return;
        Swing swing = attempts.get(player);
        LivingEntity target = event.getEntity();
        if (swing == null || swing.target != target || swing.source != null || swing.tick != target.level().getGameTime()
                || !player.getMainHandItem().is(Stitch.item()) || !Stitch.active(player.serverLevel())) return;
        swing.source = source;
        swing.hp = target.getHealth();
        Loop loop = loops.get(target);
        if (loop != null && swing.tick >= loop.end()) {
            clear(target, loops.remove(target), "EXPIRE");
            loop = null;
        }
        swing.loop = loop;
        swing.proposal = StitchRules.propose(swing.charge, swing.angle, loop != null, loop != null && loop.owner() == player,
                target.isDamageSourceBlocked(source), target.invulnerableTime > 10, event.getAmount());
        // One normal DamageSource: the extra damage is neither a second hit nor a true-damage effect.
        if (swing.proposal == Action.CUT) event.setAmount(event.getAmount() + StitchRules.BONUS);
        swing.raw = event.getAmount();
    }

    private void confirmed(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        Swing swing = attempts.get(player);
        LivingEntity target = event.getEntity();
        if (swing == null || swing.target != target || swing.source != event.getSource()) return;
        attempts.remove(player);
        Action result = StitchRules.confirm(swing.proposal, swing.hp, target.getHealth(), event.getNewDamage(), event.getBlockedDamage());
        if (result == Action.MARK && target.isAlive()) {
            long end = swing.tick + StitchRules.WINDOW;
            if (loops.putIfAbsent(target, new Loop(player.serverLevel(), player, end)) == null)
                StitchSync.mark(player, target, end);
        } else if (result == Action.CUT && loops.remove(target, swing.loop)) {
            StitchSync.cut(player, target);
        }
        swing.log(player, result, target.getHealth());
    }

    // Fully blocked/cancelled hits often have no Post event. Never infer success from a swing.
    private static void reject(ServerPlayer player, Swing swing) {
        swing.log(player, swing.proposal == Action.SHIELD ? Action.SHIELD : Action.REJECT, swing.hp);
    }

    private void tick(ServerTickEvent.Post event) {
        if (!attempts.isEmpty()) {
            attempts.forEach(Combat::reject);
            attempts.clear();
        }
        if (!loops.isEmpty()) loops.entrySet().removeIf(entry -> {
            Loop loop = entry.getValue();
            boolean expired = loop.level().getGameTime() >= loop.end();
            if (!expired && Stitch.active(loop.level()) && BlueAccess.canStitch(loop.owner(),entry.getKey())) return false;
            clear(entry.getKey(), loop, expired ? "EXPIRE" : "LEAVE");
            return true;
        });
    }

    private void remove(Entity entity, String reason) {
        if (!(entity instanceof LivingEntity) || !(entity.level() instanceof ServerLevel)) return;
        if (!attempts.isEmpty()) attempts.entrySet().removeIf(e -> e.getKey() == entity || e.getValue().target == entity);
        if (!loops.isEmpty()) loops.entrySet().removeIf(entry -> {
            if (entry.getKey() != entity && entry.getValue().owner() != entity) return false;
            clear(entry.getKey(), entry.getValue(), reason);
            return true;
        });
    }

    private static void clear(LivingEntity target, Loop loop, String reason) {
        int ownerId = loop.owner().getId(), targetId = target.getId();
        StitchSync.clear(loop.level(), ownerId, targetId);
        Stitch.LOG.info("[STITCH] t={} action={} owner={} target={}",
                loop.level().getGameTime(), reason, ownerId, targetId);
    }
}
