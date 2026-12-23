package frostbases;

import java.io.IOException;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import frostbases.api.ShelterEvents;
import static frostbases.api.ShelterEvents.Stage.*;

final class ShelterService {
    private static volatile ShelterService current;
    private final Set<UUID> disconnected = new HashSet<>();
    private MinecraftServer server;
    private Campaign campaign;
    BaseStore store;
    VaultActions vaults;
    private Console console;
    private boolean paused, stopping;

    static ShelterService forLevel(Level level) {
        ShelterService s = current;
        return s != null && level instanceof ServerLevel w && w == s.server.overworld() ? s : null;
    }
    @SubscribeEvent public void start(ServerStartingEvent event) {
        server = event.getServer();
        try { store = new BaseStore(server); }
        catch (IOException e) { throw new IllegalStateException("Cannot open FrostBases ledger safely", e); }
        campaign = new Campaign();
        console = new Console(this);
        vaults = new VaultActions(this);
        paused = stopping = false;
        disconnected.clear();
        current = this;
    }
    @SubscribeEvent public void saving(LevelEvent.Save event) {
        if (current == this && event.getLevel() == server.overworld()) store.flush();
    }
    @SubscribeEvent public void stop(ServerStoppingEvent event) {
        if (current != this) return;
        stopping = true;
        vaults.clear();
        store.flush();
    }
    @SubscribeEvent public void stopped(ServerStoppedEvent event) {
        if (current == this) current = null;
        store = null; vaults = null; console = null; server = null; campaign = null;
        disconnected.clear();
    }

    @SubscribeEvent public void tick(ServerTickEvent.Pre event) {
        if (current != this || stopping) return;
        paused = NeoForge.EVENT_BUS.post(new ShelterEvents.Session(server)).isCanceled();
        if (paused()) {
            vaults.clear();
        } else {
            if (!server.getPlayerList().getPlayers().isEmpty()) store.now++;
            if (store.now % 600 == 0 && store.now != 0 && !server.getPlayerList().getPlayers().isEmpty()) store.flush();
            vaults.tick();
        }
        closeStale();
    }
    private void closeStale() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof Panel m && !m.stillValid(p) || Protection.stale(p)) p.closeContainer();
        }
    }
    @SubscribeEvent public void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) {
            disconnected.remove(p.getUUID());
            invalidatePorts(store.owned(p.getUUID()));
        }
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (current != this || !(event.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        disconnected.add(p.getUUID());
        vaults.interrupt(p.getUUID(), true);
        invalidatePorts(store.owned(p.getUUID()));
        Protection.forget(p);
        closeStale();
        store.flush();
    }
    @SubscribeEvent public void hurt(LivingDamageEvent.Post event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p && event.getNewDamage() > 0)
            vaults.interrupt(p.getUUID(), false);
    }
    @SubscribeEvent public void death(LivingDeathEvent event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p) vaults.interrupt(p.getUUID(), true);
    }
    @SubscribeEvent public void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p) vaults.interrupt(p.getUUID(), false);
    }

    private void invalidatePorts(Base b) {
        if (b == null) return;
        ServerLevel w = server.overworld();
        b.chunks(key -> {
            var chunk = w.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk != null) for (var pos : List.copyOf(chunk.getBlockEntities().keySet()))
                if (b.contains(pos)) w.invalidateCapabilities(pos);
        });
    }
    ServerLevel world() { return server.overworld(); }
    boolean paused() { return stopping || paused || store.locked() || campaign.frozen(world()); }
    boolean online(Base b) {
        if (paused() || disconnected.contains(b.owner())) return false;
        ServerPlayer owner = server.getPlayerList().getPlayer(b.owner());
        return owner != null && !(owner instanceof FakePlayer) && owner.connection != null &&
            owner.connection.getConnection().isConnected() && campaign.eligible(owner);
    }
    boolean player(ServerPlayer p) {
        return !(p instanceof FakePlayer) && !p.isSpectator() && p.isAlive() && !p.isRemoved() &&
            p.level() == world() && !paused() && !disconnected.contains(p.getUUID()) &&
            server.getPlayerList().getPlayer(p.getUUID()) == p && campaign.eligible(p);
    }
    boolean near(ServerPlayer p, Node n) {
        if (!player(p) || n.isRemoved() || n.getLevel() != world() || !world().hasChunkAt(n.getBlockPos())
              || world().getBlockEntity(n.getBlockPos()) != n) return false;
        Vec3 center = Vec3.atCenterOf(n.getBlockPos());
        double reach = Math.min(Rules.REACH.get(), p.blockInteractionRange() + 0.5);
        if (p.getEyePosition().distanceToSqr(center) > reach * reach) return false;
        var hit = world().clip(new ClipContext(p.getEyePosition(), center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(n.getBlockPos());
    }
    boolean live(ServerPlayer p, Node n, Base version) {
        return near(p, n) && store.at(n.getBlockPos()) == version && (version == null || online(version));
    }
    boolean acceptsPower(Node node) {
        Base b = store.at(node.getBlockPos());
        return b != null && !b.disabled() && b.matches(node) && online(b) &&
            world().hasChunkAt(node.getBlockPos()) && world().getBlockEntity(node.getBlockPos()) == node;
    }

    boolean mayPlace(ServerPlayer p, BlockPos pos, boolean core) {
        if (!player(p) || campaign.reserved(world(), pos)) return refuse(p, "Здесь установка недоступна");
        Base b = store.at(pos);
        if (core) {
            if (store.owned(p.getUUID()) == null && b == null) return true;
            if (b != null && b.owner().equals(p.getUUID()) && b.origin().equals(pos)) return true;
            return refuse(p, "Нужно свободное место и одно основное ядро");
        }
        if (b == null || !b.owner().equals(p.getUUID()) || b.disabled() ||
            (b.vault() != null && !b.vault().pos().equals(pos)))
            return refuse(p, "Установите сейф в границах своей базы с исправным ядром. Лимит — один сейф.");
        return true;
    }

    void interact(ServerPlayer p, Node n) {
        if (!near(p, n) || !p.containerMenu.getCarried().isEmpty()) return;
        Base b = store.at(n.getBlockPos());
        if (b == null) {
            if (n.core() && p.getUUID().equals(n.installer()) && store.owned(p.getUUID()) == null)
                console.setup(p, n, Rules.SMALL.get());
            else hint(p, "Устройство не зарегистрировано");
            return;
        }
        if (!online(b)) { hint(p, "Сейчас недоступно"); return; }
        if (!b.matches(n)) {
            if (!b.owner().equals(p.getUUID()) || !p.getUUID().equals(n.installer())) {
                hint(p, "Устройство не закреплено"); return;
            }
            // Recovery after a missing chunk write: only the owner at the exact former anchor.
            if (n.core() && b.origin().equals(n.getBlockPos())) n.rebind(b.core());
            else if (!n.core() && b.vault() != null && b.vault().pos().equals(n.getBlockPos())) n.rebind(b.vault().id());
            else if (!n.core() && b.vault() == null && !b.disabled()) {
                console.bind(p, n, b); return;
            } else { hint(p, "Это место уже занято другим устройством"); return; }
        }
        if (n.core()) {
            reflectFault(b);
            console.home(p, n, b);
        } else vaults.open(p, n, b);
    }

    void register(ServerPlayer p, Node n, int radius) {
        if (!live(p, n, null) || !n.core() || !p.getUUID().equals(n.installer()) ||
            (radius != Rules.SMALL.get() && radius != Rules.LARGE.get())) return;
        Base b = Base.create(p.getUUID(), n.id(), n.getBlockPos(), radius);
        if (!store.free(b) || !campaign.allowed(world(), b)) {
            hint(p, "Границы недоступны. Уменьшите область или выберите другое место."); return;
        }
        store.put(b);
        invalidatePorts(b);
        signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
        post(p, n, b, REGISTERED);
        hint(p, "Убежище зарегистрировано. Защита включится при выходе.");
    }
    void disable(ServerPlayer p, Node n, Base b) {
        if (!b.matches(n) || !n.core() || b.disabled() || !live(p, n, b)) return;
        Base off = b.disabled(true);
        store.put(off);
        reflectFault(off);
        signal(n, EquipmentSeries.Signal.POWER_LOST);
        post(p, n, off, DISABLED);
        hint(p, "Контроллер повреждён. Владение и замок сейфа сохранены.");
    }
    void repair(ServerPlayer p, Node n, Base b) {
        if (!live(p, n, b) || !n.core() || !b.matches(n) || !b.owner().equals(p.getUUID()) || !b.disabled()) return;
        var held = p.getMainHandItem();
        if (!held.is(Items.IRON_INGOT) || held.getCount() < Rules.REPAIR.get()) {
            hint(p, "Возьмите слитки железа в основную руку"); return;
        }
        var repaired = b.disabled(false);
        UUID op = store.transfer(p, p.getInventory().selected, held.copy(),
            held.copyWithCount(held.getCount() - Rules.REPAIR.get()), repaired);
        reflectFault(repaired);
        committed(p, n, repaired, REPAIRED, op);
        hint(p, "Контроллер отремонтирован");
    }
    private void reflectFault(Base b) {
        if (!world().hasChunkAt(b.origin())) return;
        var state = world().getBlockState(b.origin());
        if (state.is(FrostBases.CORE.get()) && state.getValue(Equipment.FAULT) != b.disabled()) {
            world().setBlock(b.origin(), state.setValue(Equipment.FAULT, b.disabled()), 3);
            world().invalidateCapabilities(b.origin());
        }
    }
    static boolean refuse(ServerPlayer p, String message) { hint(p, message); return false; }
    static void hint(ServerPlayer p, String text) { p.displayClientMessage(Component.literal(text), true); }
    static void signal(Node n, EquipmentSeries.Signal type) {
        var sound = BuiltInRegistries.SOUND_EVENT.get(FrostBases.key(n.series().soundPath(type)));
        n.getLevel().playSound(null, n.getBlockPos(), sound, SoundSource.BLOCKS, 0.55f, 1f);
    }
    static void post(ServerPlayer p, Node n, Base b, ShelterEvents.Stage stage) {
        committed(p, n, b, stage, UUID.randomUUID());
    }
    static void committed(ServerPlayer p, Node n, Base b, ShelterEvents.Stage stage, UUID op) {
        NeoForge.EVENT_BUS.post(new ShelterEvents.Action(op, b.id(), p.getUUID(), n.id(), stage));
    }
}
