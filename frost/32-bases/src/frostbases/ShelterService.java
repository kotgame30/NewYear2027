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
    final YardPractice yard = new YardPractice();
    final Guard.SnowTakes snowTakes = new Guard.SnowTakes();
    private Console console;
    private boolean paused, stopping;

    static ShelterService forLevel(Level level) {
        ShelterService s = current;
        return s != null && level instanceof ServerLevel w && w == s.server.overworld() ? s : null;
    }
    @SubscribeEvent public void start(ServerStartingEvent event) {
        server = event.getServer();
        yard.clear();
        snowTakes.clear();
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
        LastSeal.at(world()).sleep();
        vaults.clear();
        store.flush();
    }
    @SubscribeEvent public void stopped(ServerStoppedEvent event) {
        if (current == this) current = null;
        store = null; vaults = null; console = null; server = null; campaign = null;
        snowTakes.clear();
        disconnected.clear();
    }

    @SubscribeEvent public void tick(ServerTickEvent.Pre event) {
        if (current != this || stopping) return;
        if(YardPractice.ENABLED)yard.tick(this);
        paused = NeoForge.EVENT_BUS.post(new ShelterEvents.Session(server)).isCanceled();
        if (paused()) {
            LastSeal.at(world()).sleep();
            vaults.clear();
        } else {
            if (!server.getPlayerList().getPlayers().isEmpty()){
                store.now++;
                if(store.now%600==0)Impressions.at(world()).prune(store.now);
            }
            if (store.now % 600 == 0 && store.now != 0 && !server.getPlayerList().getPlayers().isEmpty()) store.flush();
            vaults.tick();
            LastSeal.at(world()).tick(this);
        }
        closeStale();
        vaults.animate();
    }

    Node.Display rest(Node node) {
        Base b = store.at(node.getBlockPos());
        if (b == null || !b.matches(node)) return Node.Display.NORMAL;
        if (b.detached()) return Node.Display.SEALED;
        if (node.core() && b.disabled()) return Node.Display.DAMAGED;
        if (node.core() && b.switchedOff()) return Node.Display.OFF;
        return Node.Display.NORMAL;
    }
    void reflectDevices(Base b) {
        if (!b.detached()) reflect(b.origin());
        if (b.vault() != null) reflect(b.vault().pos());
    }
    private void reflect(BlockPos pos) {
        if (world().hasChunkAt(pos) && world().getBlockEntity(pos) instanceof Node n) n.indicate(rest(n));
    }
    private void closeStale() {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof Panel m && !m.stillValid(p) ||
                    p.containerMenu instanceof AccessMenu door && !door.stillValid(p) ||
                    p.containerMenu instanceof PowerMenu meter && !meter.stillValid(p) || Protection.stale(p)) p.closeContainer();
        }
    }
    @SubscribeEvent public void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) {
            disconnected.remove(p.getUUID());
            yard.reset(p);
            invalidatePorts(store.owned(p.getUUID()));
        }
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (current != this || !(event.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        vaults.logout(p.getUUID());
        disconnected.add(p.getUUID());
        DyeTrail.left(p);
        yard.reset(p);
        FieldTools.stop(p);
        invalidatePorts(store.owned(p.getUUID()));
        console.forget(p);
        Protection.forget(p);
        closeStale();
        store.flush();
    }
    @SubscribeEvent public void hurt(LivingDamageEvent.Post event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p && event.getNewDamage() > 0) {
            vaults.interrupt(p.getUUID(), false);
            FieldTools.stop(p);
            if (p.containerMenu instanceof AccessMenu door) door.interrupt();
            if (p.containerMenu instanceof SabotageMenu bypass) bypass.interrupt();
        }
    }
    @SubscribeEvent public void death(LivingDeathEvent event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p) {
            yard.reset(p);vaults.interrupt(p.getUUID(), false);
        }
    }
    @SubscribeEvent public void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (current == this && event.getEntity() instanceof ServerPlayer p) {
            DyeTrail.left(p);
            yard.reset(p);vaults.interrupt(p.getUUID(), false);
        }
    }

    private void invalidatePorts(Base b) {
        if (b == null) return;
        ServerLevel w = server.overworld();
        b.chunks(key -> {
            var chunk = w.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk != null) for (var pos : List.copyOf(chunk.getBlockEntities().keySet()))
                if (b.contains(pos)) {
                    // With the final player gone there may be no further grid tick before save.
                    if (disconnected.contains(b.owner()) && w.getBlockEntity(pos) instanceof PowerNode node &&
                            node.type().door()) node.suspend();
                    w.invalidateCapabilities(pos);
                }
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
    boolean signedOut(UUID owner){return disconnected.contains(owner);}
    boolean player(ServerPlayer p) {
        return !(p instanceof FakePlayer) && !p.isSpectator() && p.isAlive() && !p.isRemoved() &&
            p.level() == world() && !paused() && !disconnected.contains(p.getUUID()) &&
            server.getPlayerList().getPlayer(p.getUUID()) == p && campaign.eligible(p);
    }
    boolean near(ServerPlayer p, Node n) {
        if (!player(p) || n.isRemoved() || n.getLevel() != world() || !world().hasChunkAt(n.getBlockPos())
              || world().getBlockEntity(n.getBlockPos()) != n) return false;
        if (!Assembly.complete(n)) return false;
        double reach = Math.min(Rules.REACH.get(), p.blockInteractionRange() + 0.5);
        for (var pos : Assembly.cells(n)) {
            Vec3 center = Vec3.atCenterOf(pos);
            if (p.getEyePosition().distanceToSqr(center) > reach * reach) continue;
            var hit = world().clip(new ClipContext(p.getEyePosition(), center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() == HitResult.Type.BLOCK && Assembly.resolve(world(), hit.getBlockPos()) == n) return true;
        }
        return false;
    }
    boolean live(ServerPlayer p, Node n, Base version) {
        return near(p, n) && store.at(n.getBlockPos()) == version && (version == null || online(version));
    }
    boolean acceptsPower(Node node) {
        Base b = store.at(node.getBlockPos());
        return b != null && !b.disabled() && !b.switchedOff() && b.matches(node) && online(b) &&
            world().hasChunkAt(node.getBlockPos()) && world().getBlockEntity(node.getBlockPos()) == node;
    }

    boolean mayExtend(BlockPos root, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        Base b = store.at(root);
        if (campaign.reserved(world(), pos) || store.at(pos) != b) return false;
        if (b == null) return true;
        if (!b.anchor(pos)) return true;
        if (state.is(FrostBases.CORE.get())) return b.tall() && !b.detached() && b.origin().equals(root) &&
            (pos.equals(root) || pos.equals(root.above()));
        return b.vault() != null && b.vault().pos().equals(root) && b.vault().facing() == state.getValue(Equipment.FACING);
    }

    private static final String GRACE="frostbases_snow_grace";
    @SubscribeEvent public void protection(PlayerEvent.PlayerRespawnEvent event){
        if(current==this && event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && !event.isEndConquered())
            p.getPersistentData().putLong(GRACE,store.until(Rules.GRACE.get()*20L));
    }
    boolean protectedPlayer(ServerPlayer p){
        return p.getPersistentData().getLong(GRACE)>store.now || campaign.recovering(p);
    }
    boolean reserved(BlockPos pos) { return campaign.reserved(world(), pos); }
    boolean mayWire(ServerPlayer p, BlockPos pos) {
        return player(p) && !campaign.reserved(world(), pos) && !RaidPolicy.held(world(), pos);
    }

    boolean mayPlace(ServerPlayer p, BlockPos pos, boolean core) {
        if (!player(p) || campaign.reserved(world(), pos)) return refuse(p, "Здесь установка недоступна");
        if (YardPractice.raiding(p)) return refuse(p, "Для монтажа верни роль хозяина.");
        Base b = store.at(pos);
        // Creative players can compare unregistered equipment side by side. Server registration,
        // inventory access and the per-owner limit still require an exact physical binding.
        if (p.isCreative() && (b == null || b.owner().equals(p.getUUID()) && !b.anchor(pos))) return true;
        if (core) {
            if (store.owned(p.getUUID()) == null && b == null) return true;
            if (b != null && !b.detached() && b.owner().equals(p.getUUID()) && b.origin().equals(pos)) return true;
            return refuse(p, "Нужно свободное место и одно основное ядро");
        }
        if (b != null && b.vault() != null && b.vault().pos().equals(pos) && b.owner().equals(p.getUUID())) return true;
        if (b == null || !b.owner().equals(p.getUUID()) || b.disabled() || b.switchedOff() ||
            (b.vault() != null && !b.vault().pos().equals(pos)))
            return refuse(p, "Установите сейф в границах своей базы с исправным ядром. Лимит — один сейф.");
        return true;
    }

    void interact(ServerPlayer p, Node n) {
        if (!near(p, n) || !p.containerMenu.getCarried().isEmpty()) return;
        Base b = store.at(n.getBlockPos());
        if(YardPractice.raiding(p) && (n.core() || b==null || !b.matches(n))){
            hint(p,"Нет доступа к управлению");return;
        }
        if (b == null) {
            if (n.core() && p.getUUID().equals(n.installer()) && store.owned(p.getUUID()) == null)
                console.setup(p, n, console.selection(p, n));
            else if (p.getUUID().equals(n.installer()) && !n.core()) LockTravel.test(this,p,n,null);
            else if (p.getUUID().equals(n.installer())) hint(p,
                "У тебя уже есть дом. Для переезда сними старое ядро через его панель.");
            else hint(p, "Устройство не зарегистрировано");
            return;
        }
        if (!online(b)) { if(!vaults.resume(p,n))hint(p, "Сейчас недоступно"); return; }
        if (!b.matches(n)) {
            if (!b.owner().equals(p.getUUID()) || !p.getUUID().equals(n.installer())) {
                hint(p, "Устройство не закреплено"); return;
            }
            // Recovery after a missing chunk write: only the owner at the exact former anchor.
            if (n.core() && !b.detached() && b.origin().equals(n.getBlockPos())) n.rebind(b.core());
            else if (!n.core() && b.vault() != null && b.vault().pos().equals(n.getBlockPos())) n.rebind(b.vault().id());
            else if (!n.core() && b.vault() == null && !b.disabled() && !b.switchedOff()) {
                console.bind(p, n, b); return;
            } else {
                hint(p, n.core() ? "У убежища уже есть ядро." :
                    b.disabled() || b.switchedOff() ? "Для монтажа включите исправное ядро." :
                    "Сейф уже установлен. Для замены снимите его крепления.");
                return;
            }
        }
        if (n.core()) {
            reflectFault(b);
            console.home(p, n, b);
        } else vaults.open(p, n, b);
    }

    boolean available(Base b) { return store.free(b) && campaign.fits(world(), b) &&
        BuildLedger.clearBuildings(world(),b,null); }
    void register(ServerPlayer p, Node n, int radius) {
        if (!live(p, n, null) || !n.core() || !p.getUUID().equals(n.installer()) ||
            (radius != Rules.SMALL.get() && radius != Rules.LARGE.get())) return;
        Base b = Base.create(p.getUUID(), n.id(), n.getBlockPos(), radius, n.tall());
        if (!store.free(b) || !campaign.allowed(world(), b)) {
            hint(p, "Границы недоступны. Уменьшите область или выберите другое место."); return;
        }
        if (!live(p, n, null) || !store.free(b)) return;
        if(!BuildLedger.clearBuildings(world(),b,null)){
            hint(p,"Область затрагивает чужую постройку или ещё не загружена. Перенеси ядро.");return;
        }
        b = store.register(b);
        reflectDevices(b);
        console.clearSurvey(p);
        invalidatePorts(b);
        signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
        post(p, n, b, REGISTERED);
        hint(p, b.vault() == null ? "Защита включится при выходе · мел оставит новые стены общими"
            : "Убежище зарегистрировано. Ваш сейф снова подключён.");
    }

    boolean canDismantle(ServerPlayer p, Node n, BlockPos hit) {
        Base b = store.at(n.getBlockPos());
        if (!p.isCreative() || !p.gameMode.isCreative() || b == null || !player(p) || !online(b)
                || !b.matches(n) || !b.owner().equals(p.getUUID()) || world().getBlockEntity(n.getBlockPos()) != n
                || Assembly.resolve(world(), hit) != n || !Assembly.complete(n) || !p.canInteractWithBlock(hit, 0)) return false;
        if (LastSeal.at(world()).active(b)) return refuse(p,"Печать уже запущена");
        if (vaults.busy(b)) return refuse(p, "Идёт вскрытие. Демонтаж заблокирован.");
        if (b.vault() != null && b.vault().until() > store.now)
            return refuse(p, "После рейда до демонтажа осталось " + ((b.vault().until() - store.now + 19) / 20) + " с");
        if (!n.core() && b.vault().slots().stream().anyMatch(stack -> !stack.isEmpty()))
            return refuse(p, "В сейфе есть вещи. Сначала заберите их по ПКМ.");
        return true;
    }
    boolean dismantle(ServerPlayer p, Node n, BlockPos hit) {
        if (!canDismantle(p, n, hit)) return false;
        Base old = store.at(n.getBlockPos());
        Base next = n.core() ? old.dismantled() : old.withoutVault();
        // No ejected loot. A filled safe retains its identity and one locked position, even with a full backpack.
        store.put(next);
        if (n.core()) console.clearSurvey(p);
        vaults.detach(old.id());
        reflectDevices(old);
        invalidatePorts(old);
        closeStale();
        post(p, n, old, n.core() ? CORE_REMOVED : VAULT_REMOVED);
        hint(p, !n.core() ? "Сейф снят. Можно установить другой." :
            next.released() ? "Ядро снято. Место свободно." : "Ядро снято. Вещи остались в вашем сейфе.");
        return true;
    }
    boolean ownerAt(ServerPlayer p, Node n, Base b) {
        return n.core() && b.matches(n) && b.owner().equals(p.getUUID()) && live(p, n, b);
    }
    boolean canResize(Base b, int radius) {
        if(LastSeal.at(world()).active(b))return false;
        if (radius != Rules.SMALL.get() && radius != Rules.LARGE.get()) return false;
        if (b.vault() != null && b.vault().positions().stream().anyMatch(pos ->
                Math.abs(pos.getX() - b.origin().getX()) > radius || Math.abs(pos.getZ() - b.origin().getZ()) > radius ||
                Math.abs(pos.getY() - b.origin().getY()) > Rules.heightFor(radius))) return false;
        Base next = b.resized(radius);
        return store.clearForResize(next) && campaign.fits(world(), next) &&
            (radius<=b.radius() || BuildLedger.clearBuildings(world(),next,b));
    }
    void resize(ServerPlayer p, Node n, Base b, int radius) {
        if (!ownerAt(p, n, b) || b.disabled() || b.switchedOff() || vaults.busy(b) || !canResize(b, radius)) {
            hint(p, "Размер сейчас недоступен"); return;
        }
        Base next = b.resized(radius);
        if (!campaign.allowed(world(), next) || !ownerAt(p, n, b) || !store.clearForResize(next) ||
            radius>b.radius() && !BuildLedger.clearBuildings(world(),next,b)) return;
        store.put(next);
        invalidatePorts(b); invalidatePorts(next);
        console.clearSurvey(p);
        post(p, n, next, RESIZED);
        console.home(p, n, next);
    }
    void switchPower(ServerPlayer p, Node n, Base b) {
        if (!ownerAt(p, n, b) || b.disabled()) return;
        Base next = b.switchPower(!b.switchedOff());
        store.put(next);
        n.indicate(rest(n));
        world().invalidateCapabilities(n.getBlockPos());
        signal(n, next.switchedOff() ? EquipmentSeries.Signal.OFF : EquipmentSeries.Signal.ON);
        post(p, n, next, next.switchedOff() ? SWITCHED_OFF : SWITCHED_ON);
        console.home(p, n, next);
    }
    boolean movable(Base b) {
        return !LastSeal.at(world()).active(b) && !vaults.busy(b) && (b.vault() == null || b.vault().slots().stream().allMatch(t -> t.isEmpty()) &&
            b.vault().until() <= store.now);
    }
    void release(ServerPlayer p, Node n, Base b, boolean vaultOnly) {
        if (!ownerAt(p, n, b) || b.disabled() || !b.switchedOff() || !movable(b) ||
                vaultOnly && b.vault() == null) {
            hint(p, "Сначала отключите ядро и освободите сейф. Дождитесь окончания рейда."); return;
        }
        Base next = vaultOnly ? b.withoutVault() : b.dismantled();
        store.put(next);
        reflectDevices(b);
        if (!vaultOnly) console.clearSurvey(p);
        invalidatePorts(b);
        closeStale();
        signal(n, EquipmentSeries.Signal.LATCH);
        post(p, n, b, vaultOnly ? VAULT_REMOVED : CORE_REMOVED);
        hint(p, vaultOnly ? "Крепление снято. Заберите сейф киркой." : "Регистрация снята. Оборудование можно забрать киркой.");
    }
    void disable(ServerPlayer p, Node n, Base b) {
        if (!b.matches(n) || !n.core() || !live(p, n, b)) return;
        if (b.disabled()) {
            if (YardPractice.owns(p,b.owner())) hint(p,"Для переезда почини ядро ремкомплектом");
            return;
        }
        if (YardPractice.owns(p,b.owner())) {
            hint(p, "ПКМ по ядру → Управление → Переезд."); return;
        }
        Base off = b.disabled(true);
        store.put(off);
        RaidSeal.breach(p);
        reflectFault(off);
        n.indicate(rest(n));
        signal(n, EquipmentSeries.Signal.POWER_LOST);
        post(p, n, off, DISABLED);
        hint(p, "Контроллер повреждён. Владение и замок сейфа сохранены.");
    }
    void repair(ServerPlayer p, Node n, Base b) {
        if (!live(p, n, b) || !n.core() || !b.matches(n) || !b.owner().equals(p.getUUID()) || !b.disabled()) return;
        int slot=-1;
        for(int i=0;i<36;i++){
            var stack=p.getInventory().getItem(i);
            if(Part.REPAIR_KIT.clean(stack) && stack.getCount()>=Rules.REPAIR.get()){slot=i;break;}
        }
        if(slot<0){hint(p,"Нужен ремкомплект × "+Rules.REPAIR.get());return;}
        var held=p.getInventory().getItem(slot);
        var repaired = b.disabled(false);
        UUID op = store.transfer(p, slot, held.copy(),
            held.copyWithCount(held.getCount() - Rules.REPAIR.get()), repaired);
        reflectFault(repaired);
        n.indicate(rest(n));
        signal(n, EquipmentSeries.Signal.ON);
        committed(p, n, repaired, REPAIRED, op);
        ToolPulse.repair(p,n.getBlockPos());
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
        if(stage==ShelterEvents.Stage.BREACH_STARTED || stage==ShelterEvents.Stage.BREACHED ||
            stage==ShelterEvents.Stage.RAID_TAKEN || stage==ShelterEvents.Stage.DISABLED)Combat.breach(p,b);
        NeoForge.EVENT_BUS.post(new ShelterEvents.Action(op, b.id(), p.getUUID(), n.id(), stage));
    }
}
