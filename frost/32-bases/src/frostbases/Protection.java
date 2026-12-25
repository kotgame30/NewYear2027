package frostbases;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.*;
import static frostbases.RaidPolicy.*;

/** Local events plus narrow interceptors for vanilla paths that bypass player events. */
public final class Protection {
    private record Use(Level world, BlockPos pos, int tick, AbstractContainerMenu opened) {}
    private static final Map<ServerPlayer, Use> USES = new WeakHashMap<>();
    private record Journey(Entity carrier,AbstractContainerMenu menu){}
    private static final Map<ServerPlayer,Journey> TRAVEL=new WeakHashMap<>();
    static void forget(ServerPlayer p) { USES.remove(p);TRAVEL.remove(p); }
    public static void boarding(Player who,Entity carrier){
        if(who instanceof ServerPlayer p && p.containerMenu!=p.inventoryMenu && ShelterService.forLevel(p.level())!=null)
            TRAVEL.put(p,new Journey(carrier,p.containerMenu));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void left(PlayerInteractEvent.LeftClickBlock e) {
        if (frozen(e.getLevel(), e.getPos())) e.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void breaking(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof Level w)) return;
        BlockPos pos = e.getPos();
        if (frozen(w, pos) || closedDouble(w, pos) || CreateBridge.locked(w,pos)) { e.setCanceled(true); return; }
        ShelterService s = ShelterService.forLevel(w);
        if (s == null || !held(w, pos)) return;
        if (e.getPlayer() instanceof ServerPlayer p && Assembly.resolve(w, pos) != null) {
            Node n = Assembly.resolve(w, pos);
            // The event may still be vetoed. Mutate the ledger only in the real removal callback.
            if (p.isCreative()) {
                if (!s.canDismantle(p, n, pos)) e.setCanceled(true);
                return;
            }
            if (n.core()) s.disable(p, n, s.store.at(pos));
            else {
                var home=s.store.at(pos);
                if(home!=null && home.owner().equals(p.getUUID()))
                    ShelterService.hint(p,home.detached()?"Забери вещи из сейфа по ПКМ":
                        home.disabled()?"Почини ядро ремкомплектом, чтобы снять крепления":
                        !home.switchedOff()?"Опустоши сейф · у ядра открой «Управление» и отключи его":
                        "Опустоши сейф · на ядре выбери «Снять сейф»");
                else ShelterService.hint(p, "Сейф закреплён. Используйте ручной резонатор или заряженный бур.");
            }
        }
        e.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void place(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof Level w)) return;
        if (frozen(w, e.getPos()) || closedDouble(w, e.getPos()) ||
            e instanceof BlockEvent.EntityMultiPlaceEvent multi && multi.getReplacedBlockSnapshots().stream()
                .anyMatch(x -> frozen(w, x.getPos()))) e.setCanceled(true);
    }
    private static boolean closedDouble(Level w, BlockPos pos) {
        return ShelterService.forLevel(w) != null && w.hasChunkAt(pos) &&
            w.getBlockState(pos).getBlock() instanceof ChestBlock && closedInventory(w, pos);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void right(PlayerInteractEvent.RightClickBlock e) {
        Level w = e.getLevel();
        if (!(e.getEntity() instanceof ServerPlayer p) || ShelterService.forLevel(w) == null) return;
        BlockPos pos = e.getPos();
        if (frozen(w,pos) && e.getItemStack().isEmpty() && DoorControl.exitFrozen(p,pos)) {
            e.setCanceled(true); e.setCancellationResult(InteractionResult.SUCCESS); return;
        }
        // Check the adjacent placement target as well, including buckets and cross-boundary beds.
        if (frozen(w, pos) || closedDouble(w, pos) ||
            (e.getFace() != null && !e.getItemStack().isEmpty() && frozen(w, pos.relative(e.getFace())))) {
            e.setCanceled(true); e.setCancellationResult(InteractionResult.FAIL); return;
        }
        // A service wrench removes only one's own trap, through the ordinary
        // break event and loot path; hostile players still have to mine it.
        if(p.isShiftKeyDown() && Part.SPANNER.is(e.getItemStack()) &&
            w.getBlockEntity(pos) instanceof PowerNode n && (n.type().guard() || n.type()==PowerType.DIFFUSER)){
            var service=ShelterService.forLevel(w);
            if(n.permitted(p) && p.mayBuild() && !service.reserved(pos) &&
                p.containerMenu.getCarried().isEmpty()){
                if(p.gameMode.destroyBlock(pos))ShelterService.hint(p,"Прибор снят · забери комплект");
            }else ShelterService.hint(p,"Быстрый демонтаж доступен владельцу.");
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);return;
        }
        if (FieldTools.repair(p,pos,e.getItemStack())) {
            e.setCancellationResult(InteractionResult.SUCCESS); e.setCanceled(true); return;
        }
        USES.put(p, new Use(w, pos.immutable(), p.tickCount, null));
    }
    @SubscribeEvent public void opened(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Use u = USES.get(p);
        if (u != null && u.tick == p.tickCount && u.opened == null)
            USES.put(p, new Use(u.world, u.pos, u.tick, e.getContainer()));
    }
    @SubscribeEvent public void closed(PlayerContainerEvent.Close e) {
        if(e.getEntity() instanceof ServerPlayer user && TRAVEL.get(user) instanceof Journey trip &&
            trip.menu==e.getContainer())TRAVEL.remove(user);
        if (e.getEntity() instanceof ServerPlayer p && USES.get(p) instanceof Use u && u.opened == e.getContainer())
            forget(p);
    }
    /** Covers a menu opened on an online chest just before the owner disconnected. */
    public static boolean stale(Player who) {
        if (!(who instanceof ServerPlayer p) || p.containerMenu == p.inventoryMenu || p.containerMenu instanceof Panel)
            return false;
        var trip=TRAVEL.get(p);
        if(trip!=null && trip.menu==p.containerMenu && (!trip.carrier.isAlive() || trip.carrier.level()!=p.level()
            || CreateBridge.protectedCargo(trip.carrier)))return true;
        Use u = USES.get(p);
        if (u != null && u.opened == p.containerMenu &&
            (frozen(u.world, u.pos) || closedDouble(u.world, u.pos))) return true;
        for (var slot : p.containerMenu.slots)
            if (slot.container instanceof BlockEntity be && be.getLevel() != null &&
                    closedInventory(be.getLevel(), be.getBlockPos())) return true;
        return false;
    }

    @SubscribeEvent public void piston(PistonEvent.Pre e) {
        if (!(e.getLevel() instanceof Level w)) return;
        if (held(w, e.getPos()) || held(w, e.getFaceOffsetPos())) { e.setCanceled(true); return; }
        var resolver = e.getStructureHelper();
        if (resolver == null || !resolver.resolve()) return;
        for (var pos : resolver.getToPush())
            if (!canMove(w, pos, pos.relative(resolver.getPushDirection()))) { e.setCanceled(true); return; }
        for (var pos : resolver.getToDestroy()) if (held(w, pos)) { e.setCanceled(true); return; }
    }
    @SubscribeEvent public void explosion(ExplosionEvent.Detonate e) {
        e.getAffectedBlocks().removeIf(pos -> held(e.getLevel(), pos) || closedDouble(e.getLevel(), pos) || CreateBridge.locked(e.getLevel(),pos));
        e.getAffectedEntities().removeIf(Protection::protectedObject);
    }
    @SubscribeEvent public void fluid(BlockEvent.FluidPlaceBlockEvent e) {
        if (e.getLevel() instanceof Level w && held(w, e.getPos())) e.setCanceled(true);
    }
    @SubscribeEvent public void alter(BlockEvent.BlockToolModificationEvent e) {
        if (e.getLevel() instanceof Level w && held(w, e.getPos())) e.setCanceled(true);
    }
    private static boolean protectedObject(Entity e) {
        return (e instanceof HangingEntity || e instanceof ArmorStand || e instanceof net.minecraft.world.Container)
            && frozen(e.level(), e.blockPosition());
    }
    @SubscribeEvent public void useEntity(PlayerInteractEvent.EntityInteract e) {
        if (protectedObject(e.getTarget())) { e.setCanceled(true); e.setCancellationResult(InteractionResult.FAIL); }
    }
    @SubscribeEvent public void specific(PlayerInteractEvent.EntityInteractSpecific e) {
        if (protectedObject(e.getTarget())) { e.setCanceled(true); e.setCancellationResult(InteractionResult.FAIL); }
    }
    @SubscribeEvent public void attack(AttackEntityEvent e) {
        if (protectedObject(e.getTarget())) e.setCanceled(true);
    }
    @SubscribeEvent public void hurt(LivingIncomingDamageEvent e) {
        if (protectedObject(e.getEntity())) e.setCanceled(true);
    }

    /** Backstop only at registered positions. Ordinary crops and leaves may age, no world-wide claim. */
    public static boolean denyWrite(Level w, BlockPos pos, BlockState next) {
        ShelterService s = ShelterService.forLevel(w);
        if (s == null || !s.world().getServer().isSameThread()) return false;
        Base b = s.store.at(pos);
        if (b == null || !b.anchor(pos) && s.online(b)) return false;
        if (!w.hasChunkAt(pos)) return true;
        BlockState old = w.getBlockState(pos);
        if(!b.anchor(pos) && FloodWater.returning(w,pos,old,next))return false;
        if (old == next) return false;
        if (DoorControl.sealing(w,pos,old,next)) return false;
        if (b.anchor(pos)) {
            if (old.getBlock() instanceof Assembly) return true;
            if (old.getBlock() instanceof Equipment)
                return !next.is(old.getBlock()) || !s.online(b) ||
                    old.getValue(Equipment.SERIES) != next.getValue(Equipment.SERIES) ||
                    old.getValue(Equipment.TALL) != next.getValue(Equipment.TALL) ||
                    old.getValue(Equipment.FACING) != next.getValue(Equipment.FACING);
            return !s.online(b) || !(next.getBlock() instanceof Equipment || next.getBlock() instanceof Assembly);
        }
        // Only the very same machine may turn its own light off during suspension.
        if (old.getBlock() instanceof PowerBlock && old.is(next.getBlock()) &&
                w.getBlockEntity(pos) instanceof PowerNode node && node.dimming(next)) return false;
        return !old.is(next.getBlock()) ||
            !(old.getBlock() instanceof CropBlock || old.getBlock() instanceof LeavesBlock);
    }
}
