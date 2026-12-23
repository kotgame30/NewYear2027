package frostbases;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/**
 * Read-only snapshot + one-use server choices. No transferable slots, no client-provided device,
 * scope, target, slot, quantity or position. A fresh nonce also protects wrapped menu IDs.
 */
public final class Panel extends AbstractContainerMenu {
    public enum Style { LIST, GRID, RAID }
    public record Line(String text, boolean enabled, ItemStack icon) {}
    public record View(Style style, String title, String summary, String note, List<Line> lines, int cells, int ticks, int nonce) {
        void encode(RegistryFriendlyByteBuf buf) {
            buf.writeEnum(style); buf.writeUtf(title); buf.writeUtf(summary); buf.writeUtf(note);
            buf.writeVarInt(cells); buf.writeVarInt(ticks); buf.writeInt(nonce); buf.writeVarInt(lines.size());
            for (var line : lines) {
                buf.writeUtf(line.text); buf.writeBoolean(line.enabled);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, line.icon);
            }
        }
        static View read(RegistryFriendlyByteBuf buf) {
            Style s = buf.readEnum(Style.class);
            String title = buf.readUtf(), summary = buf.readUtf(), note = buf.readUtf();
            int cells = buf.readVarInt(), ticks = buf.readVarInt(), nonce = buf.readInt(), n = buf.readVarInt();
            if (cells < 0 || cells > 9 || n < cells || n > 16) throw new IllegalArgumentException("Bad panel layout");
            var lines = new ArrayList<Line>(n);
            for (int i = 0; i < n; i++)
                lines.add(new Line(buf.readUtf(), buf.readBoolean(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)));
            return new View(s, title, summary, note, List.copyOf(lines), cells, ticks, nonce);
        }
    }

    static final class Page {
        final ServerPlayer player;
        final BooleanSupplier valid;
        final String title, summary, note;
        final List<Line> lines = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        int cells, ticks;
        Style style = Style.LIST;
        Page(ServerPlayer player, BooleanSupplier valid, String title, String summary, String note) {
            this.player = player; this.valid = valid;
            this.title = title; this.summary = summary; this.note = note;
        }
        Page option(String text, Runnable action) { return add(text, ItemStack.EMPTY, action); }
        Page add(String text, ItemStack icon, Runnable action) {
            lines.add(new Line(text, action != null, icon.copy())); actions.add(action); return this;
        }
        void open() {
            if (!valid.getAsBoolean() || !player.containerMenu.getCarried().isEmpty()) {
                ShelterService.hint(player, "Действие устарело. Освободите курсор и подойдите снова.");
                return;
            }
            View v = new View(style, title, summary, note, List.copyOf(lines), cells, ticks,
                ThreadLocalRandom.current().nextInt(1, 1 << 25));
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> new Panel(id, v, this), Component.literal(title)), v::encode);
        }
    }
    private final View view;
    private final Page page;
    private boolean used;
    public Panel(int id, Inventory inventory, RegistryFriendlyByteBuf input) { this(id, View.read(input), null); }
    private Panel(int id, View view, Page page) {
        super(FrostBases.PANEL.get(), id);
        this.view = view; this.page = page;
    }
    public View view() { return view; }
    public int code(int index) { return (view.nonce << 5) | index; }
    @Override public boolean stillValid(Player p) {
        return page == null || (!used && p == page.player && page.valid.getAsBoolean());
    }
    @Override public boolean clickMenuButton(Player who, int code) {
        int i = code & 31;
        if (page == null || who.containerMenu != this || code < 0 || code >>> 5 != view.nonce ||
            i >= page.actions.size() || !view.lines.get(i).enabled || !stillValid(who) || !getCarried().isEmpty())
            return false;
        used = true;
        page.player.closeContainer();
        page.actions.get(i).run();
        return true;
    }
    @Override public void clicked(int slot, int button, ClickType click, Player player) {}
    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }
}
