package frostbases;

import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;
import static frostbases.Panel.Mark.*;
import net.minecraft.server.level.ServerPlayer;
import static frostbases.Base.Access.*;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.ShelterService.*;
import static frostbases.api.ShelterEvents.Stage.*;

/** All options are minted by the server for one physical controller and one revision. */
final class Console {
    private final ShelterService s;

    Console(ShelterService s) { this.s = s; }

    private record Preview(UUID node, int radius, long expires) {}
    private final Map<UUID, Preview> previews = new HashMap<>();
    private final Map<UUID, Preview> selected = new HashMap<>();
    void forget(ServerPlayer p) { previews.remove(p.getUUID()); selected.remove(p.getUUID()); }
    void clearSurvey(ServerPlayer p) {
        if (previews.containsKey(p.getUUID()))
            PacketDistributor.sendToPlayer(p, new Survey(BlockPos.ZERO, 0, 0, 0));
        forget(p);
    }
    int selection(ServerPlayer p, Node n) {
        Preview prev = selected.get(p.getUUID());
        return prev != null && prev.node.equals(n.id()) && prev.radius == Rules.LARGE.get() ?
            Rules.LARGE.get() : Rules.SMALL.get();
    }
    private boolean showing(ServerPlayer p, Base b) {
        Preview current = previews.get(p.getUUID());
        return current != null && current.node.equals(b.core()) && current.radius == b.radius() && current.expires > s.store.now;
    }
    private void outline(ServerPlayer p, Base b) {
        boolean hide = showing(p, b);
        int ticks = hide ? 0 : Rules.PREVIEW.get() * 20;
        if (hide) previews.remove(p.getUUID());
        else previews.put(p.getUUID(), new Preview(b.core(), b.radius(), s.store.now + ticks));
        PacketDistributor.sendToPlayer(p, new Survey(b.origin(), b.radius(), b.height(), ticks));
        hint(p, hide ? "Разметка убрана" : size(b) + "  ·  только вам на " + Rules.PREVIEW.get() + " с");
    }
    private void surveyOption(Panel.Page page, ServerPlayer p, Base b) {
        page.option(EYE, showing(p, b) ? "Скрыть границы" : "Показать в мире", () -> outline(p, b));
    }

    void setup(ServerPlayer p, Node n, int r) {
        selected.put(p.getUUID(), new Preview(n.id(), r, 0));
        var b = Base.create(p.getUUID(), n.id(), n.getBlockPos(), r, n.tall());
        boolean available = s.available(b);
        var page = new Panel.Page(p, n, () -> s.live(p, n, null) && p.getUUID().equals(n.installer()),
            "Новое убежище", size(b), available ?
            "Пока вы в игре, чужие могут ломать стены и открывать обычные сундуки." :
            "Недоступная область. Уменьшите размер или перенесите ядро.");
        page.style = Panel.Style.SETUP;
        page.radius = r; page.height = b.height();
        for (int radius : new LinkedHashSet<>(List.of(Rules.SMALL.get(), Rules.LARGE.get()))) {
            String label = size(Base.create(p.getUUID(), n.id(), n.getBlockPos(), radius, n.tall()));
            page.option(radius == r ? CHECK : SIZE, label, radius == r ? null : () -> {
                if (showing(p, b)) clearSurvey(p);
                setup(p, n, radius);
            });
        }
        surveyOption(page, p, b);
        page.option(LOCK, "Закрепить область", available ? () -> s.register(p, n, r) : null);
        page.open();
    }
    void bind(ServerPlayer p, Node n, Base b) {
        var valid = (BooleanSupplier) () -> s.live(p, n, b) && !b.disabled() && !b.switchedOff() && b.vault() == null &&
            !n.core() && p.getUUID().equals(n.installer()) && b.owner().equals(p.getUUID());
        var page = new Panel.Page(p, n, valid, "Монтаж сейфа", "Физический замок",
            p.isCreative() ? "В творческом режиме пустой сейф можно снять ударом." :
                "После монтажа сейф нельзя унести. Замок работает без энергии.");
        page.style = Panel.Style.BIND;
        page.option(BOX, "Ячеек хранения   " + Rules.SLOTS.get(), null);
        page.option(KEY, "Доступ по пропускам", null);
        page.option(LOCK, "Закрепить сейф", () -> {
            if (!valid.getAsBoolean()) return;
            var installed = b.withVault(Base.Vault.empty(n));
            s.store.put(installed);
            signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
            post(p, n, installed, VAULT_INSTALLED);
            s.vaults.open(p, n, installed);
        });
        page.option(BACK, "Отложить монтаж", () -> hint(p, "До закрепления сейф можно снять киркой"));
        page.open();
    }

    void home(ServerPlayer p, Node n, Base b) {
        if (b.disabled() && b.owner().equals(p.getUUID())) {
            var page = new Panel.Page(p, n, () -> s.live(p, n, b) && b.matches(n),
                "Ядро повреждено", "Управление отключено", p.isCreative() ?
                    "В креативе удар снимет даже повреждённое ядро. Сейф сохранится." :
                    "Возьмите железо в основную руку. Владение и защита после выхода сохранены.");
            page.style = Panel.Style.FAULT;
            page.option(LOCK, "Ручной замок исправен", null);
            page.option(REPAIR, "Ремонт за " + Rules.REPAIR.get() + " слит.", () -> s.repair(p, n, b));
            surveyOption(page, p, b);
            page.open();
            return;
        }
        if (b.switchedOff() && b.owner().equals(p.getUUID())) {
            manage(p, n, b);
            return;
        }
        if (!RaidPolicy.allows(s, p, n, b, READ_CONTROLLER)) {
            hint(p, "Нет доступа к управлению"); return;
        }
        boolean owner = p.getUUID().equals(b.owner());
        var page = new Panel.Page(p, n, () -> RaidPolicy.allows(s, p, n, b, READ_CONTROLLER),
            "Ядро убежища", size(b), !owner ? "Гостевой просмотр. Управление доступно владельцу." :
                p.isCreative() ? "Креатив · ЛКМ по ядру снимет базу. Вещи останутся в сейфе." :
                "Защита включится после выхода. Заряд нужен только устройствам.");
        page.style = Panel.Style.HOME;
        page.radius = b.radius(); page.height = b.height(); page.capacity = Rules.CAPACITY.get();
        if (owner) {
            if (b.vault() != null) {
                page.slots = b.vault().slots().size();
                page.occupied = (int) b.vault().slots().stream().filter(t -> !t.isEmpty()).count();
            }
            surveyOption(page, p, b);
            page.option(BOX, b.vault() == null ? "Как установить сейф" : "Проверить замок", () -> lock(p, n, b));
            page.option(ADD, "Выдать пропуск", () -> people(p, n, b, 0));
            page.option(KEY, "Пропуска  ·  " + active(b).size(), () -> permissions(p, n, b, 0));
            page.option(REPAIR, "Управление", () -> manage(p, n, b));
        } else {
            page.option(CHECK, "Связь с ядром", null);
            page.option(LOCK, "Защита после выхода", null);
            page.option(BOX, b.vault() == null ? "Сейф не установлен" : "Сейф подключён", null);
        }
        page.open();
    }
    private Panel.Page service(ServerPlayer p, Node n, Base b, String title, String summary, String note) {
        return new Panel.Page(p, n, () -> s.ownerAt(p, n, b) && !b.disabled(), title, summary, note);
    }
    private void manage(ServerPlayer p, Node n, Base b) {
        boolean off = b.switchedOff();
        var page = service(p, n, b, off ? "Ядро отключено" : "Управление", p.getGameProfile().getName(),
            off ? "Замок, пропуска сейфа и защита после выхода работают. Вход энергии отключён." :
                "Для переезда или снятия креплений сначала отключите ядро.");
        page.option(SCOPE, off ? "Включить ядро" : "Отключить ядро", () -> s.switchPower(p, n, b));
        int other = b.radius() == Rules.SMALL.get() ? Rules.LARGE.get() : Rules.SMALL.get();
        if (!off && other != b.radius())
            page.option(SIZE, "Изменить границы", () -> resize(p, n, b, other));
        if (off && b.vault() != null) page.option(BOX, "Снять сейф", () -> release(p, n, b, true));
        page.option(REPAIR, "Переезд и ликвидация", () -> release(p, n, b, false));
        if (!off) page.option(BACK, "Назад", () -> home(p, n, b));
        page.open();
    }
    private void resize(ServerPlayer p, Node n, Base b, int r) {
        boolean free = s.canResize(b, r) && !s.vaults.busy(b);
        String note = !free ? "Область занята, идёт рейд или сейф не помещается целиком." :
            r < b.radius() ? "За новыми границами защита после выхода перестанет действовать!" :
            "Внутрь попадут и обычные постройки. Сейф и пропуска сохранятся.";
        var page = service(p, n, b, "Изменить границы", size(b) + " сейчас", note);
        page.style = Panel.Style.SETUP; page.radius = r; page.height = b.height();
        page.option(SIZE, size(Base.create(p.getUUID(), n.id(), n.getBlockPos(), r, n.tall())), null);
        if (free) {
            surveyOption(page, p, b.resized(r));
            page.option(CHECK, "Применить размер", () -> s.resize(p, n, b, r));
        }
        page.option(BACK, "Назад", () -> manage(p, n, b));
        page.open();
    }
    private void release(ServerPlayer p, Node n, Base b, boolean vaultOnly) {
        boolean empty = b.vault() == null || b.vault().slots().stream().allMatch(t -> t.isEmpty());
        boolean safe = s.movable(b);
        String reason = !b.switchedOff() ? "Отключите ядро" : !empty ? "Заберите вещи" :
            !safe ? "Рейд ещё не окончен" : "Можно снять крепления";
        String detail = !b.switchedOff() ? "Отключение не отменит защиту и не освободит место." :
            !empty ? "Заберите содержимое у сейфа. Дистанционной выдачи нет." :
            !safe ? "Во время вскрытия и до конца окна добычи перенос закрыт." :
            vaultOnly ? "Пропуска сейфа перестанут действовать. Ядро останется на месте." :
            "Для переезда снимите регистрацию, заберите приборы киркой и установите их на новом месте.";
        var page = service(p, n, b, vaultOnly ? "Снять сейф" : "Переезд и ликвидация", reason, detail);
        if (!b.switchedOff()) page.option(SCOPE, "Отключить ядро", () -> s.switchPower(p, n, b));
        else if (safe) page.option(REVOKE, vaultOnly ? "Снять крепления" : "Ликвидировать базу", () -> {
            var confirmation = service(p, n, b, "Подтверждение", vaultOnly ? "Снятие сейфа" : "Снятие регистрации",
                vaultOnly ? "Пустой сейф можно будет забрать киркой." :
                "Защита и все пропуска исчезнут. Постройки и приборы останутся!");
            confirmation.option(BACK, "Отмена", () -> manage(p, n, b));
            confirmation.option(REVOKE, vaultOnly ? "Да, снять сейф" : "Да, снять защиту", () -> s.release(p, n, b, vaultOnly));
            confirmation.open();
        });
        else page.option(LOCK, "Демонтаж закрыт", null);
        page.option(BACK, "Назад", () -> manage(p, n, b));
        page.open();
    }
    private void lock(ServerPlayer p, Node n, Base b) {
        Base.Vault vault = b.vault();
        var page = acl(p, n, b, vault == null ? "Монтаж сейфа" : "Проверка замка",
            vault == null ? "Один сейф на убежище" : "Механический замок",
            vault == null ? "Обычные сундуки могут обыскать целиком." :
                "Содержимое доступно только у самого сейфа. Лимит общий для всех рейдеров.");
        if (vault == null) {
            page.option(BOX, "Сделайте сейф на верстаке", null);
            page.option(SIZE, "Поставьте в границах базы", null);
            page.option(LOCK, "ПКМ по сейфу для крепления", null);
        } else {
            boolean loaded = s.world().hasChunkAt(vault.pos());
            boolean intact = loaded && s.world().getBlockEntity(vault.pos()) instanceof Node node && b.matches(node);
            page.option(LOCK, !loaded ? "Участок не загружен" : intact ? "На месте" : "Проверьте крепление", null);
            long used = vault.slots().stream().filter(t -> !t.isEmpty()).count();
            page.option(BOX, "Занято  " + used + " из " + vault.slots().size(), null);
            page.option(PICK, "Могут забрать  " + vault.budget(s.store.now) + " шт.", null);
            if (vault.until() > s.store.now)
                page.option(TIME, "Сброс через " + ((vault.until()-s.store.now+1199) / 1200) + " мин.", null);
        }
        page.option(BACK, "Назад", () -> home(p, n, b));
        page.open();
    }
    private Panel.Page acl(ServerPlayer p, Node n, Base b, String title, String summary, String note) {
        return new Panel.Page(p, n, () -> RaidPolicy.allows(s, p, n, b, CONFIGURE), title, summary, note);
    }
    private void people(ServerPlayer p, Node n, Base b, int start) {
        var list = s.world().getServer().getPlayerList().getPlayers().stream()
            .filter(q -> q != p && s.player(q)).toList();
        if (start >= list.size()) start = 0;
        var page = acl(p, n, b, "Новый пропуск", "Выберите игрока", "Разрешение действует на один прибор.");
        if (list.isEmpty()) page.option(INFO, "Нет гостей в игре", null);
        for (var guest : list.subList(start, Math.min(start + 3, list.size())))
            page.option(USER, guest.getGameProfile().getName(), () -> scope(p, n, b, guest));
        int next = start + 3;
        if (list.size() > 3) page.option("Другие игроки", () -> people(p, n, b, next));
        page.option(BACK, "Назад", () -> home(p, n, b));
        page.open();
    }
    private void scope(ServerPlayer p, Node n, Base b, ServerPlayer guest) {
        var page = acl(p, n, b, "Какое право дать?", guest.getGameProfile().getName(), b.vault() != null ? "Вклад скрывает содержимое. Выдача позволяет забрать всё." : "Право на сейф появится после его монтажа.");
        for (var right : Base.Access.values()) {
            boolean available = right == STATUS || b.vault() != null;
            page.option(right == STATUS ? EYE : right == Base.Access.DEPOSIT ? ADD : BOX, label(right), available ? () -> duration(p, n, b, guest, right) : null);
        }
        page.option(BACK, "Назад", () -> people(p, n, b, 0));
        page.open();
    }
    private void duration(ServerPlayer p, Node n, Base b, ServerPlayer guest, Base.Access right) {
        var page = acl(p, n, b, "Срок пропуска", label(right), "Общая пауза останавливает таймер.");
        for (int t : new int[]{Rules.SHORT.get(), Rules.LONG.get()})
            page.option(TIME, t + " мин. игры", () -> confirm(p, n, b, guest, right, t));
        page.option(BACK, "Назад", () -> scope(p, n, b, guest));
        page.open();
    }
    private void confirm(ServerPlayer p, Node n, Base b, ServerPlayer guest, Base.Access right, int minutes) {
        String name = guest.getGameProfile().getName();
        var page = acl(p, n, b, "Подтвердить доступ", name + "  ·  " + minutes + " мин.",
            right == Base.Access.WITHDRAW ? "Гость сможет забрать всё из сейфа!" : "Другие права гостя останутся в силе.");
        page.option(right == STATUS ? EYE : right == Base.Access.DEPOSIT ? ADD : BOX, label(right), null);
        page.option(CHECK, "Выдать пропуск", () -> {
            if (!s.player(guest)) { hint(p, "Игрок уже вышел"); return; }
            if (right == Base.Access.WITHDRAW && s.vaults.busy(b)) {
                hint(p, "Дождитесь конца вскрытия, чтобы выдать право на изъятие.");
                return;
            }
            UUID device = right == STATUS ? n.id() : b.vault().id();
            Base updated = b.change(guest.getUUID(), name, device, right, s.store.now + minutes * 1200L, s.store.now);
            s.store.put(updated);
            post(p, n, updated, ACCESS_CHANGED);
            hint(p, "Выдан пропуск для " + name);
            hint(guest, p.getGameProfile().getName() + " · " + label(right) + " · " + minutes + " мин.");
        });
        page.option(BACK, "Назад", () -> duration(p, n, b, guest, right));
        page.open();
    }
    private List<Base.Grant> active(Base b) {
        return b.grants().stream().filter(g -> g.until() > s.store.now).toList();
    }
    private void permissions(ServerPlayer p, Node n, Base b, int start) {
        var list = active(b);
        if (start >= list.size()) start = 0;
        var page = acl(p, n, b, "Пропуска", "Нажмите для отзыва", "Отзыв сразу закрывает доступ.");
        if (list.isEmpty()) page.option("Нет действующих пропусков", null);
        for (var g : list.subList(start, Math.min(start + 3, list.size()))) {
            long left = (g.until() - s.store.now + 1199) / 1200;
            page.option(REVOKE, g.name() + " · " + shortLabel(g.access()) + " · " + left + " мин.", () -> {
                var next = b.change(g.subject(), g.name(), g.device(), g.access(), 0, s.store.now);
                s.store.put(next);
                post(p, n, next, ACCESS_CHANGED);
                permissions(p, n, next, 0);
            });
        }
        int next = start + 3;
        if (list.size() > 3) page.option("Следующая страница", () -> permissions(p, n, b, next));
        page.option(BACK, "Назад", () -> home(p, n, b));
        page.open();
    }
    private static String label(Base.Access a) {
        return switch (a) {
            case STATUS -> "Просмотр ядра";
            case DEPOSIT -> "Только вклад в сейф";
            case WITHDRAW -> "Выдача из сейфа";
        };
    }
    private static String shortLabel(Base.Access a) {
        return switch (a) { case STATUS -> "ядро"; case DEPOSIT -> "вклад"; case WITHDRAW -> "выдача"; };
    }
    private static String size(Base b) {
        int side = b.radius() * 2 + 1;
        return side + " × " + (b.height() * 2 + 1) + " × " + side;
    }
}
