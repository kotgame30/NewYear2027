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
    private final Set<Node> moving = new HashSet<>();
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
        Attempt a = attempts.get(n.id());
        if (a != null) {
            if (a.player != p) hint(p, "Замок занят. Прервите вскрытие, чтобы вернуть доступ.");
            else if (a.open && valid(a)) loot(a, a.version);
            else hint(p, "Оставайтесь у сейфа с киркой в руке");
            return;
        }
        boolean deposit = RaidPolicy.allows(s, p, n, b, DEPOSIT);
        boolean withdraw = RaidPolicy.allows(s, p, n, b, WITHDRAW);
        if (deposit || withdraw) {
            // The custom panel has no vanilla slots. Resync *all* personal items on entry,
            // including slots cleared by a kit change while another menu was on screen.
            if (deposit && !(p.containerMenu instanceof Panel panel && panel.view().style() == Panel.Style.GRID))
                p.inventoryMenu.sendAllDataToRemote();
            inventory(p, n, b, deposit, withdraw);
            return;
        }
        if (!RaidPolicy.allows(s, p, n, b, BREACH)) {
            signal(n, EquipmentSeries.Signal.ACCESS_DENIED);
            hint(p, "Замок сейчас недоступен"); return;
        }
        offer(p, n, b);
    }

    private void inventory(ServerPlayer p, Node n, Base b, boolean deposit, boolean withdraw) {
        var slots = b.vault().slots();
        String note = b.detached() ? "Ядро снято. Заберите вещи или установите рядом новое ядро." :
            deposit && withdraw ? "ЛКМ — вся стопка      ПКМ — одна вещь" :
            withdraw ? "Доступ на выдачу. ЛКМ — стопка, ПКМ — одна вещь." :
            "Пропуск на вклад. Содержимое закрыто.";
        var page = new Panel.Page(p, n, () -> !busy(b) && s.live(p, n, b) && b.matches(n) &&
            (!deposit || RaidPolicy.allows(s, p, n, b, DEPOSIT)) && (!withdraw || RaidPolicy.allows(s, p, n, b, WITHDRAW)),
            b.detached() ? "Личный резерв" : "Защищённый сейф",
            deposit ? "Ваш инвентарь" : "Только выдача", note);
        page.style = Panel.Style.GRID;
        if (withdraw) {
            page.cells = slots.size();
            for (int i = 0; i < slots.size(); i++) {
                final int slot = i;
                var stack = slots.get(i);
                page.add(Panel.Mark.BOX, "Забрать", stack,
                    stack.isEmpty() ? null : () -> take(p, n, b, slot, null, false),
                    stack.isEmpty() ? null : () -> take(p, n, b, slot, null, true));
            }
        }
        if (deposit) {
            // The shortcut and the pack use exactly the same server-side validation.
            addDeposit(page, p, n, b, p.getInventory().selected, true, withdraw);
            if (!withdraw && RaidPolicy.allows(s, p, n, b, BREACH) && tool(p.getMainHandItem()))
                page.option(Panel.Mark.PICK, "Вскрыть силой", () -> offer(p, n, b));
            page.pack = page.lines.size();
            for (int i = 0; i < 36; i++) addDeposit(page, p, n, b, (i + 9) % 36, false, withdraw);
        }
        page.open();
    }

    private void addDeposit(Panel.Page page, ServerPlayer p, Node n, Base b, int source, boolean shortcut, boolean visible) {
        var stack = p.getInventory().getItem(source).copy();
        boolean allowed = depositable(stack);
        // Blind deposits never provide a capacity probe for the contents. Only a real attempt can fail.
        int room = !visible || !allowed ? stack.getCount() : capacity(b.vault(), stack);
        String hint = stack.isEmpty() ? "Пусто" : !allowed ? "Этот предмет нельзя хранить" :
            room == 0 ? "Нет места в сейфе" : room < stack.getCount() ? "ПКМ — вложить одну вещь" : "Вложить";
        // Personal icons already exist on the client. Never echo arbitrary stack components into this packet.
        page.add(Panel.Mark.ADD, shortcut ? "Вложить из руки" : hint, ItemStack.EMPTY,
            allowed && room >= stack.getCount() ? () -> deposit(p, n, b, source, stack, shortcut, false) : null,
            allowed && room > 0 ? () -> deposit(p, n, b, source, stack, shortcut, true) : null);
    }
    private int capacity(Base.Vault vault, ItemStack stack) {
        int room = 0;
        for (var slot : vault.slots()) {
            if (slot.isEmpty()) room += stack.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(stack, slot)) room += slot.getMaxStackSize() - slot.getCount();
        }
        return room;
    }
    private void deposit(ServerPlayer p, Node n, Base b, int source, ItemStack expected, boolean shortcut, boolean single) {
        if (!RaidPolicy.allows(s, p, n, b, DEPOSIT) || shortcut && source != p.getInventory().selected ||
                !ItemStack.matches(p.getInventory().getItem(source), expected) || !depositable(expected)) {
            hint(p, "Предмет изменился. Откройте сейф снова."); return;
        }
        int amount = single ? 1 : expected.getCount();
        Base.Vault v = b.vault();
        if (capacity(v, expected) < amount) {
            hint(p, "Недостаточно места. Предмет остался у вас."); return;
        }
        // Merge only into matching stacks, then consume empty cells. Publish the entire operation once.
        int left = amount;
        for (boolean empty : new boolean[]{false, true}) {
            for (int i = 0; i < v.slots().size() && left > 0; i++) {
                ItemStack target = v.slots().get(i);
                if (target.isEmpty() != empty || !empty && !ItemStack.isSameItemSameComponents(expected, target)) continue;
                int moved = Math.min(left, expected.getMaxStackSize() - target.getCount());
                if (moved <= 0) continue;
                v = v.updated(i, expected.copyWithCount(target.getCount() + moved), false, s.store.now);
                left -= moved;
            }
        }
        if (left != 0) throw new IllegalStateException("Vault capacity changed during deposit");
        Base next = b.withVault(v);
        UUID op = s.store.transfer(p, source, expected, expected.copyWithCount(expected.getCount() - amount), next);
        committed(p, n, next, DEPOSITED, op);
        signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
        if (RaidPolicy.allows(s, p, n, next, WITHDRAW)) open(p, n, next);
        else hint(p, "Вклад сохранён");
    }

    private void take(ServerPlayer p, Node n, Base b, int index, Attempt a, boolean single) {
        boolean raid = a != null;
        if (!RaidPolicy.allows(s, p, n, b, raid ? BREACH : WITHDRAW) ||
            raid && (!a.open || !valid(a) || !a.offers.contains(index))) return;
        ItemStack source = b.vault().slots().get(index);
        if (source.isEmpty() || raid && !depositable(source)) return;
        ItemStack take = source.copyWithCount(raid || single ? 1 : source.getCount());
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
        } else if (next.released()) hint(p, "Все вещи у вас. Пустой сейф можно снять.");
        else open(p, n, next);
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
        var page = new Panel.Page(p, n, () -> RaidPolicy.allows(s, p, n, b, BREACH),
            "Механический замок", "Работа у сейфа  ·  " + Rules.BREACH.get() + " с",
            "Уход, урон и смена кирки прервут работу.");
        page.style = Panel.Style.BREACH;
        page.option(Panel.Mark.BOX, "До " + b.vault().budget(s.store.now) + " шт. на всех", null);
        page.option(Panel.Mark.PICK, "Износ кирки  ·  " + Rules.WEAR.get() + " ед.", null);
        page.option(Panel.Mark.PICK, "Начать вскрытие", tool(held) ? () -> begin(p, n, b, held) : null);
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
        signal(n, EquipmentSeries.Signal.ALARM);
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
        if (attempts.get(a.node.id()) != a) return false;
        // A power switch, unrelated pass or controller damage must not reset the timer.
        // Keep the offer only while the *same immutable* stock and budget are bound.
        Base live = s.store.at(a.node.getBlockPos());
        if (live == null || live.vault() != a.version.vault() || !live.id().equals(a.version.id())
                || !live.owner().equals(a.version.owner())) return false;
        a.version = live;
        return a.hand == a.player.getInventory().selected &&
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
            signal(a.node, EquipmentSeries.Signal.BREACHED);
            post(a.player, a.node, a.version, BREACHED);
            if (a.offers.isEmpty()) {
                attempts.remove(a.node.id());
                hint(a.player, "Доступной добычи нет");
            } else loot(a, a.version);
        }
    }
    private void loot(Attempt a, Base b) {
        var page = new Panel.Page(a.player, a.node, () -> valid(a) && a.version.vault() == b.vault(),
            "Замок вскрыт", "Осталось на всех  ·  " + b.vault().budget(s.store.now) + " шт.",
            "Выберите предмет. Одно нажатие — 1 шт.");
        page.style = Panel.Style.RAID;
        for (int i : a.offers) {
            var stack = b.vault().slots().get(i);
            if (!stack.isEmpty()) page.add(Panel.Mark.BOX, "Взять одну штуку", stack.copyWithCount(1), () -> take(a.player, a.node, a.version, i, a, true), null);
        }
        page.cells = page.lines.size();
        page.ticks = (int) (a.expires - s.store.now);
        page.open();
    }
    // Reconcile only active views. Closing and reopening a page in one tick never slams the door.
    void animate() {
        if (moving.isEmpty() && attempts.isEmpty() && s.world().getServer().getPlayerList().getPlayers().stream()
                .noneMatch(p -> p.containerMenu instanceof Panel)) return;
        Map<Node, Node.Display> next = new HashMap<>();
        for (var p : s.world().getServer().getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof Panel m && m.view().style() == Panel.Style.GRID && m.view().cells() > 0)
                next.put(m.device(), Node.Display.OPEN);
        }
        for (Attempt a : attempts.values()) {
            next.put(a.node, a.open ? Node.Display.BREACHED : Node.Display.ALARM);
            BlockPos at = a.version.origin();
            if (s.world().hasChunkAt(at) && s.world().getBlockEntity(at) instanceof Node core && a.version.matches(core)
                && !a.version.disabled() && !a.version.switchedOff()) next.put(core, Node.Display.ALARM);
        }
        for (Node n : moving) if (!next.containsKey(n) && !n.isRemoved()) {
            if (n.open()) signal(n, EquipmentSeries.Signal.CLOSE);
            n.indicate(s.rest(n));
        }
        next.forEach((n, state) -> {
            if (state == Node.Display.OPEN && !n.open()) signal(n, EquipmentSeries.Signal.OPEN);
            n.indicate(state);
        });
        moving.clear(); moving.addAll(next.keySet());
    }
    boolean busy(Base b) { return b.vault() != null && attempts.containsKey(b.vault().id()); }
    void detach(UUID shelter) {
        for (Attempt a : List.copyOf(attempts.values())) if (a.version.id().equals(shelter)) cancel(a);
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
