package frostbases;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.phys.Vec3;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.ShelterService.*;
import static frostbases.api.ShelterEvents.Stage.*;

/** Expiring sessions are deliberately not restored. Confirmed loot and the shared budget always are. */
final class VaultActions {
    private final ShelterService s;
    private final Map<UUID, Attempt> attempts = new HashMap<>();
    VaultActions(ShelterService s) { this.s = s; }

    private static boolean depositable(ItemStack stack) {
        if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft") ||
            stack.getCount() > stack.getMaxStackSize() || stack.is(Items.FILLED_MAP) || stack.is(Items.BUNDLE) ||
            stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK) ||
            stack.getItem() instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock) return false;
        // Deny unknown components, mod identities, bundled items, embedded inventories, maps and custom currency.
        for (var entry : stack.getComponentsPatch().entrySet()) {
            var key = entry.getKey();
            if (key != DataComponents.DAMAGE && key != DataComponents.ENCHANTMENTS && key != DataComponents.REPAIR_COST)
                return false;
        }
        return !stack.has(DataComponents.CONTAINER) && !stack.has(DataComponents.BUNDLE_CONTENTS)
            && !stack.has(DataComponents.BLOCK_ENTITY_DATA) && !stack.has(DataComponents.CUSTOM_DATA);
    }

    void open(ServerPlayer p, Node n, Base b) {
        boolean deposit = RaidPolicy.allows(s, p, n, b, DEPOSIT);
        boolean withdraw = RaidPolicy.allows(s, p, n, b, WITHDRAW);
        if (deposit || withdraw) {
            inventory(p, n, b, deposit, withdraw);
            return;
        }
        Attempt a = attempts.get(n.id());
        if (a != null && a.player == p) {
            if (a.open && valid(a)) loot(a, b);
            else hint(p, "Оставайтесь у сейфа с киркой в руке");
            return;
        }
        if (a != null || !RaidPolicy.allows(s, p, n, b, BREACH)) {
            hint(p, "Замок сейчас недоступен"); return;
        }
        offer(p, n, b);
    }

    private void inventory(ServerPlayer p, Node n, Base b, boolean deposit, boolean withdraw) {
        ItemStack held = p.getMainHandItem().copy();
        int selected = p.getInventory().selected;
        var slots = b.vault().slots();
        int free = slots.indexOf(ItemStack.EMPTY);
        boolean fits = deposit && free >= 0 && depositable(held);
        String note = !deposit ? "Доступ только на изъятие." :
            free < 0 ? "Свободных ячеек нет." : held.isEmpty() ? "Для вклада возьмите предмет в руку." :
            !depositable(held) ? "Этот предмет нельзя хранить в сейфе." : "Вклад переносит всю стопку из руки.";
        var page = new Panel.Page(p, () -> s.live(p, n, b) && b.matches(n) &&
            (!deposit || RaidPolicy.allows(s, p, n, b, DEPOSIT)) && (!withdraw || RaidPolicy.allows(s, p, n, b, WITHDRAW)),
            "Защищённый сейф", withdraw ? "Выберите ячейку, чтобы забрать стопку" : "Пропуск на вклад без просмотра", note);
        if (withdraw) {
            page.style = Panel.Style.GRID;
            page.cells = slots.size();
            for (int i = 0; i < slots.size(); i++) {
                final int slot = i;
                var stack = slots.get(i);
                page.add("Забрать стопку", stack, stack.isEmpty() ? null : () -> take(p, n, b, slot, null));
            }
        }
        if (deposit) page.add("Вложить из руки", held, fits ? () -> {
            if (!RaidPolicy.allows(s, p, n, b, DEPOSIT) || selected != p.getInventory().selected ||
                    !ItemStack.matches(p.getMainHandItem(), held) || !depositable(held) || !slots.get(free).isEmpty()) {
                hint(p, "Предмет изменился. Откройте сейф снова."); return;
            }
            Base next = b.withVault(b.vault().updated(free, held, false, s.store.now));
            UUID op = s.store.transfer(p, selected, held, ItemStack.EMPTY, next);
            committed(p, n, next, DEPOSITED, op);
            signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
            hint(p, "Вклад сохранён");
            if (withdraw) open(p, n, next);
        } : null);
        if (!withdraw && RaidPolicy.allows(s, p, n, b, BREACH) && tool(held))
            page.option("Вскрыть силой", () -> offer(p, n, b));
        page.open();
    }

    private void take(ServerPlayer p, Node n, Base b, int index, Attempt a) {
        boolean raid = a != null;
        if (!RaidPolicy.allows(s, p, n, b, raid ? BREACH : WITHDRAW) ||
            raid && (!a.open || !valid(a) || !a.offers.contains(index))) return;
        ItemStack source = b.vault().slots().get(index);
        if (source.isEmpty() || raid && !depositable(source)) return;
        ItemStack take = source.copyWithCount(raid ? 1 : source.getCount());
        int dest = destination(p, take);
        if (dest == -1) {
            hint(p, "Нужно место для всей выдачи. Ничего не списано.");
            return;
        }
        var previous = p.getInventory().getItem(dest).copy();
        ItemStack result = take.copyWithCount(take.getCount() + previous.getCount());
        ItemStack left = source.getCount() == take.getCount() ? ItemStack.EMPTY :
            source.copyWithCount(source.getCount() - take.getCount());
        Base next = b.withVault(b.vault().updated(index, left, raid, s.store.now));
        UUID op = s.store.transfer(p, dest, previous, result, next);
        committed(p, n, next, raid ? RAID_TAKEN : WITHDRAWN, op);
        signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
        if (raid) {
            a.version = next;
            a.expires = Math.min(a.expires, next.vault().until());
            if (!valid(a) || a.offers.stream().allMatch(i -> next.vault().slots().get(i).isEmpty())) {
                attempts.remove(n.id());
                hint(p, "Добыча получена. Замок закрылся.");
            } else loot(a, next);
        } else open(p, n, next);
    }

    private static int destination(ServerPlayer p, ItemStack take) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack slot = inv.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, take)
                && slot.getCount() + take.getCount() <= slot.getMaxStackSize()) return i;
        }
        return inv.getFreeSlot();
    }

    private boolean tool(ItemStack stack) {
        return stack.is(ItemTags.PICKAXES) && stack.isDamageableItem() &&
            stack.getMaxDamage() - stack.getDamageValue() > Rules.WEAR.get();
    }
    private void offer(ServerPlayer p, Node n, Base b) {
        var held = p.getMainHandItem().copy();
        var page = new Panel.Page(p, () -> RaidPolicy.allows(s, p, n, b, BREACH),
            "Механический замок", "Работа у сейфа  ·  " + Rules.BREACH.get() + " с",
            "Уход, урон и смена кирки прервут работу.");
        page.option("До " + b.vault().budget(s.store.now) + " шт. на всех за окно рейда", null);
        page.option("Цена попытки  ·  " + Rules.WEAR.get() + " прочности", null);
        page.option("Начать вскрытие", tool(held) ? () -> begin(p, n, b, held) : null);
        if (!tool(held)) page.option("Возьмите исправную кирку", null);
        page.open();
    }
    private void begin(ServerPlayer p, Node n, Base b, ItemStack held) {
        if (!RaidPolicy.allows(s, p, n, b, BREACH) || attempts.containsKey(n.id()) ||
            !tool(held) || !ItemStack.matches(held, p.getMainHandItem())) return;
        interrupt(p.getUUID(), false);
        p.getMainHandItem().hurtAndBreak(Rules.WEAR.get(), p, EquipmentSlot.MAINHAND);
        var a = new Attempt(p, n, b, s.store.now);
        attempts.put(n.id(), a);
        signal(n, EquipmentSeries.Signal.ACCESS_DENIED);
        post(p, n, b, BREACH_STARTED);
        hint(p, "Вскрытие началось. Оставайтесь у сейфа.");
    }

    private static final class Attempt {
        final ServerPlayer player;
        final Node node;
        final Vec3 start;
        final ItemStack pick;
        final int hand;
        final long finish;
        final List<Integer> offers = new ArrayList<>();
        Base version;
        long expires;
        boolean open;
        Attempt(ServerPlayer p, Node n, Base b, long now) {
            player = p; node = n; version = b; start = p.position();
            pick = p.getMainHandItem().copy();
            hand = p.getInventory().selected;
            finish = now + Rules.BREACH.get() * 20L;
        }
    }

    private boolean valid(Attempt a) {
        return attempts.get(a.node.id()) == a && a.hand == a.player.getInventory().selected &&
            ItemStack.matches(a.pick, a.player.getMainHandItem()) &&
            a.start.distanceToSqr(a.player.position()) <= Rules.MOVEMENT.get() * Rules.MOVEMENT.get() && (!a.open || s.store.now < a.expires) &&
            RaidPolicy.allows(s, a.player, a.node, a.version, BREACH);
    }
    void tick() {
        for (Attempt a : List.copyOf(attempts.values())) {
            if (!valid(a)) { cancel(a); continue; }
            if (a.open) continue;
            long left = a.finish - s.store.now;
            if (left > 0) {
                if (left % 20 == 0) hint(a.player, "Вскрытие  ·  " + (left / 20) + " с");
                continue;
            }
            a.open = true;
            a.expires = s.store.now + Rules.CHOICE.get() * 20L;
            Base.Vault v = a.version.vault();
            if (v.until() > s.store.now) a.expires = Math.min(a.expires, v.until());
            for (int i = 0; i < v.slots().size() && a.offers.size() < Rules.OFFERS.get(); i++)
                if (depositable(v.slots().get(i))) a.offers.add(i);
            post(a.player, a.node, a.version, BREACHED);
            if (a.offers.isEmpty()) {
                attempts.remove(a.node.id());
                hint(a.player, "Доступной добычи нет");
            } else loot(a, a.version);
        }
    }
    private void loot(Attempt a, Base b) {
        var page = new Panel.Page(a.player, () -> a.version == b && valid(a),
            "Замок вскрыт", "Осталось на всех  ·  " + b.vault().budget(s.store.now) + " шт.",
            "Выберите предмет. Одно нажатие — 1 шт.");
        page.style = Panel.Style.RAID;
        for (int i : a.offers) {
            var stack = b.vault().slots().get(i);
            if (!stack.isEmpty()) page.add("Взять одну штуку", stack.copyWithCount(1), () -> take(a.player, a.node, b, i, a));
        }
        page.cells = page.lines.size();
        page.ticks = (int) (a.expires - s.store.now);
        page.open();
    }
    void clear() { attempts.clear(); }
    void interrupt(UUID who, boolean ownerToo) {
        for (Attempt a : List.copyOf(attempts.values()))
            if (a.player.getUUID().equals(who) || ownerToo && a.version.owner().equals(who)) cancel(a);
    }
    private void cancel(Attempt a) {
        if (attempts.remove(a.node.id(), a)) {
            hint(a.player, a.open ? "Замок закрылся" : "Вскрытие прервано");
            post(a.player, a.node, a.version, BREACH_ABORTED);
        }
    }
}
