package frostbases;

import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import static frostbases.Base.Access.*;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.ShelterService.*;
import static frostbases.api.ShelterEvents.Stage.*;

/** All options are minted by the server for one physical controller and one revision. */
final class Console {
    private final ShelterService s;

    Console(ShelterService s) { this.s = s; }

    void setup(ServerPlayer p, Node n, int r) {
        var b = Base.create(p.getUUID(), n.id(), n.getBlockPos(), r);
        int other = r == Rules.SMALL.get() ? Rules.LARGE.get() : Rules.SMALL.get();
        var page = new Panel.Page(p, () -> s.live(p, n, null) && p.getUUID().equals(n.installer()),
            "Новое убежище", "Область вокруг ядра  ·  " + size(b), "Пока вы в игре, стены и сундуки уязвимы.");
        if (r != other) page.option("Выбрать размер " + size(Base.create(p.getUUID(), n.id(), n.getBlockPos(), other)),
            () -> setup(p, n, other));
        page.option("Показать границы только мне", () -> outline(p, b));
        page.option("Закрепить эту область", () -> s.register(p, n, r));
        page.option("Отказаться", () -> hint(p, "До регистрации ядро можно снять киркой"));
        page.open();
    }
    void bind(ServerPlayer p, Node n, Base b) {
        var valid = (BooleanSupplier) () -> s.live(p, n, b) && !b.disabled() && b.vault() == null &&
            !n.core() && p.getUUID().equals(n.installer()) && b.owner().equals(p.getUUID());
        var page = new Panel.Page(p, valid, "Монтаж сейфа", Rules.SLOTS.get() + " яч.  ·  один сейф на убежище",
            "Перенести закреплённый сейф нельзя.");
        page.option("Закрепить на этом месте", () -> {
            if (!valid.getAsBoolean()) return;
            var installed = b.withVault(Base.Vault.empty(n.id(), n.getBlockPos()));
            s.store.put(installed);
            signal(n, EquipmentSeries.Signal.ACCESS_GRANTED);
            post(p, n, installed, VAULT_INSTALLED);
            s.vaults.open(p, n, installed);
        });
        page.option("Оставить без крепления", () -> hint(p, "До закрепления сейф можно снять киркой"));
        page.open();
    }

    void home(ServerPlayer p, Node n, Base b) {
        if (b.disabled() && b.owner().equals(p.getUUID())) {
            var page = new Panel.Page(p, () -> s.live(p, n, b) && b.matches(n),
                "Ядро повреждено", "Сейф и офлайн-защита действуют", "Слитки железа держите в руке.");
            page.option("Ремонт за " + Rules.REPAIR.get() + " слит.", () -> s.repair(p, n, b));
            page.open();
            return;
        }
        if (!RaidPolicy.allows(s, p, n, b, READ_CONTROLLER)) {
            hint(p, "Нет доступа к управлению"); return;
        }
        boolean owner = p.getUUID().equals(b.owner());
        var page = new Panel.Page(p, () -> RaidPolicy.allows(s, p, n, b, READ_CONTROLLER),
            "Ядро убежища", "Контроллер исправен  ·  " + n.charge() + " FE",
            owner ? "Защита от рейда действует после выхода." : "Гостевой просмотр. Изменения недоступны.");
        page.option("Границы  ·  " + size(b), owner ? () -> outline(p, b) : null);
        page.option(b.vault() == null ? "Сейф не установлен" : "Сейф закреплён", null);
        if (owner) {
            page.option("Выдать пропуск", () -> people(p, n, b, 0));
            page.option("Действующие пропуска  ·  " + active(b).size(), () -> permissions(p, n, b, 0));
        }
        page.open();
    }
    private Panel.Page acl(ServerPlayer p, Node n, Base b, String title, String summary, String note) {
        return new Panel.Page(p, () -> RaidPolicy.allows(s, p, n, b, CONFIGURE), title, summary, note);
    }
    private void people(ServerPlayer p, Node n, Base b, int start) {
        var list = s.world().getServer().getPlayerList().getPlayers().stream()
            .filter(q -> q != p && s.player(q)).toList();
        if (start >= list.size()) start = 0;
        var page = acl(p, n, b, "Новый пропуск", "Выберите игрока", "Разрешение действует на один прибор.");
        if (list.isEmpty()) page.option("Сейчас нет доступных гостей", null);
        for (var guest : list.subList(start, Math.min(start + 3, list.size())))
            page.option(guest.getGameProfile().getName(), () -> scope(p, n, b, guest));
        int next = start + 3;
        if (list.size() > 3) page.option("Другие игроки", () -> people(p, n, b, next));
        page.option("Назад", () -> home(p, n, b));
        page.open();
    }
    private void scope(ServerPlayer p, Node n, Base b, ServerPlayer guest) {
        var page = acl(p, n, b, "Какое право дать?", guest.getGameProfile().getName(), "Доступ к ядру не открывает сейф.");
        for (var right : Base.Access.values()) {
            boolean available = right == STATUS || b.vault() != null;
            page.option(label(right), available ? () -> duration(p, n, b, guest, right) : null);
        }
        page.option("Назад", () -> people(p, n, b, 0));
        page.open();
    }
    private void duration(ServerPlayer p, Node n, Base b, ServerPlayer guest, Base.Access right) {
        var page = acl(p, n, b, "Срок пропуска", label(right), "Общая пауза останавливает таймер.");
        for (int t : new int[]{Rules.SHORT.get(), Rules.LONG.get()})
            page.option(t + " мин. игры", () -> confirm(p, n, b, guest, right, t));
        page.option("Назад", () -> scope(p, n, b, guest));
        page.open();
    }
    private void confirm(ServerPlayer p, Node n, Base b, ServerPlayer guest, Base.Access right, int minutes) {
        String name = guest.getGameProfile().getName();
        var page = acl(p, n, b, "Подтвердить доступ", name + "  ·  " + minutes + " мин.",
            right == Base.Access.WITHDRAW ? "Гость сможет забрать всё из сейфа!" : "Другие права гостя останутся в силе.");
        page.option(label(right), null);
        page.option("Выдать пропуск", () -> {
            if (!s.player(guest)) { hint(p, "Игрок уже вышел"); return; }
            UUID device = right == STATUS ? n.id() : b.vault().id();
            Base updated = b.change(guest.getUUID(), name, device, right, s.store.now + minutes * 1200L, s.store.now);
            s.store.put(updated);
            post(p, n, updated, ACCESS_CHANGED);
            hint(p, "Выдан пропуск для " + name);
            hint(guest, p.getGameProfile().getName() + " · " + label(right) + " · " + minutes + " мин.");
        });
        page.option("Назад", () -> duration(p, n, b, guest, right));
        page.open();
    }
    private List<Base.Grant> active(Base b) {
        return b.grants().stream().filter(g -> g.until() > s.store.now).toList();
    }
    private void permissions(ServerPlayer p, Node n, Base b, int start) {
        var list = active(b);
        if (start >= list.size()) start = 0;
        var page = acl(p, n, b, "Пропуска", "Выберите разрешение для отзыва", "Отзыв сразу закрывает доступ.");
        if (list.isEmpty()) page.option("Нет действующих пропусков", null);
        for (var g : list.subList(start, Math.min(start + 3, list.size()))) {
            long left = (g.until() - s.store.now + 1199) / 1200;
            page.option(g.name() + " · " + shortLabel(g.access()) + " · " + left + " мин.", () -> {
                var next = b.change(g.subject(), g.name(), g.device(), g.access(), 0, s.store.now);
                s.store.put(next);
                post(p, n, next, ACCESS_CHANGED);
                permissions(p, n, next, 0);
            });
        }
        int next = start + 3;
        if (list.size() > 3) page.option("Следующая страница", () -> permissions(p, n, b, next));
        page.option("Назад", () -> home(p, n, b));
        page.open();
    }
    private static String label(Base.Access a) {
        return switch (a) {
            case STATUS -> "Ядро · смотреть состояние";
            case DEPOSIT -> "Сейф · класть без просмотра";
            case WITHDRAW -> "Сейф · смотреть и забирать";
        };
    }
    private static String shortLabel(Base.Access a) {
        return switch (a) { case STATUS -> "ядро"; case DEPOSIT -> "вклад"; case WITHDRAW -> "выдача"; };
    }
    private static String size(Base b) {
        int side = b.radius() * 2 + 1;
        return side + " × " + (b.height() * 2 + 1) + " × " + side;
    }
    private void outline(ServerPlayer p, Base b) {
        BlockPos lo = b.min(), hi = b.max();
        int span = 2 * b.radius() + 1, height = 2 * b.height() + 1;
        for (int x : new int[]{lo.getX(), hi.getX() + 1}) for (int z : new int[]{lo.getZ(), hi.getZ() + 1}) {
            dot(p, x, lo.getY(), z, 0, 1, 0, height);
            for (int y : new int[]{lo.getY(), hi.getY() + 1, b.origin().getY() + 1}) {
                if (x == lo.getX()) dot(p, x, y, z, 1, 0, 0, span);
                if (z == lo.getZ()) dot(p, x, y, z, 0, 0, 1, span);
            }
        }
        hint(p, "Границы " + size(b) + " · от ядра " + b.radius() + " в стороны, " + b.height() + " вверх и вниз");
    }
    private void dot(ServerPlayer p, int x, int y, int z, int dx, int dy, int dz, int length) {
        for (int i = 0; i <= length; i += 2)
            s.world().sendParticles(p, ParticleTypes.END_ROD, true, x + dx * i, y + dy * i, z + dz * i, 1, 0, 0, 0, 0);
    }
}
