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

/** Read-only picture and single-use server choices. Even the one-item action is explicitly minted.
 * No client-supplied quantity, slot, destination, player, equipment position or permission. */
public final class Panel extends AbstractContainerMenu {
    public enum Style { SETUP, HOME, LIST, BIND, FAULT, BREACH, GRID, RAID }
    public enum Mark { NEXT, BACK, ADD, KEY, SCOPE, CHECK, SIZE, LOCK, REPAIR, PICK, INFO, BOX, USER, TIME, REVOKE, EYE }
    public record Line(String text, Mark mark, boolean enabled, boolean single, ItemStack icon) {}
    public record View(Style style, EquipmentSeries series, ItemStack model, String title, String summary, String note,
                       List<Line> lines, int cells, int ticks, int nonce, int pack, int radius, int height,
                       int occupied, int slots, int capacity) {
        void encode(RegistryFriendlyByteBuf buf) {
            buf.writeEnum(style); buf.writeEnum(series); ItemStack.STREAM_CODEC.encode(buf, model);
            buf.writeUtf(title); buf.writeUtf(summary); buf.writeUtf(note);
            buf.writeVarInt(cells); buf.writeVarInt(ticks); buf.writeInt(nonce); buf.writeInt(pack);
            buf.writeVarInt(radius); buf.writeVarInt(height); buf.writeInt(occupied);
            buf.writeVarInt(slots); buf.writeVarInt(capacity); buf.writeVarInt(lines.size());
            for (var line : lines) {
                buf.writeUtf(line.text); buf.writeEnum(line.mark); buf.writeBoolean(line.enabled); buf.writeBoolean(line.single);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, line.icon);
            }
        }
        static View read(RegistryFriendlyByteBuf buf) {
            Style s = buf.readEnum(Style.class);
            var series = buf.readEnum(EquipmentSeries.class);
            var model = ItemStack.STREAM_CODEC.decode(buf);
            String title = buf.readUtf(), summary = buf.readUtf(), note = buf.readUtf();
            int cells = buf.readVarInt(), ticks = buf.readVarInt(), nonce = buf.readInt(), pack = buf.readInt();
            int radius = buf.readVarInt(), height = buf.readVarInt(), occupied = buf.readInt();
            int slots = buf.readVarInt(), capacity = buf.readVarInt(), n = buf.readVarInt();
            if (cells < 0 || cells > 9 || n < cells || n > 48 || pack < -1 ||
                    (pack >= 0 && (pack < cells || pack + 36 != n))) throw new IllegalArgumentException("Bad panel layout");
            var lines = new ArrayList<Line>(n);
            for (int i = 0; i < n; i++)
                lines.add(new Line(buf.readUtf(), buf.readEnum(Mark.class), buf.readBoolean(), buf.readBoolean(),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)));
            return new View(s, series, model, title, summary, note, List.copyOf(lines), cells, ticks, nonce, pack,
                radius, height, occupied, slots, capacity);
        }
    }

    static final class Page {
        final ServerPlayer player;
        final Node node;
        final BooleanSupplier valid;
        final String title, summary, note;
        final List<Line> lines = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>(), singles = new ArrayList<>();
        int cells, ticks, radius, height, slots, capacity;
        int occupied = -1, pack = -1;
        Style style = Style.LIST;

        Page(ServerPlayer player, Node node, BooleanSupplier valid, String title, String summary, String note) {
            this.player = player; this.node = node; this.valid = valid;
            this.title = title; this.summary = summary; this.note = note;
        }
        Page option(String text, Runnable action) { return option(Mark.NEXT, text, action); }
        Page option(Mark mark, String text, Runnable action) {
            return add(mark, text, ItemStack.EMPTY, action, null);
        }
        Page add(Mark mark, String text, ItemStack icon, Runnable action, Runnable single) {
            lines.add(new Line(text, mark, action != null, single != null, icon.copy()));
            actions.add(action); singles.add(single);
            return this;
        }
        void open() {
            if (!valid.getAsBoolean() || !player.containerMenu.getCarried().isEmpty()) {
                ShelterService.hint(player, "Действие устарело. Освободите курсор и подойдите снова.");
                return;
            }
            var model = (node.core() ? FrostBases.CORE_KIT : FrostBases.VAULT_KIT).get().stack(node.series());
            View v = new View(style, node.series(), model, title, summary, note, List.copyOf(lines), cells, ticks,
                ThreadLocalRandom.current().nextInt(1, 1 << 24), pack, radius, height, occupied, slots, capacity);
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> new Panel(id, v, this), Component.literal(title)), v::encode);
        }
    }
    private final View view;
    private final Page page;
    private final int[] energy = new int[3];
    private boolean used;
    public Panel(int id, Inventory inventory, RegistryFriendlyByteBuf input) { this(id, View.read(input), null); }
    private Panel(int id, View view, Page page) {
        super(FrostBases.PANEL.get(), id);
        this.view = view; this.page = page;
        if (view.capacity > 0) {
            updateEnergy();
            for(int i=0;i<energy.length;i++)addDataSlot(DataSlot.shared(energy,i));
        }
    }
    private void updateEnergy() {
        if (page == null || view.capacity <= 0) return;
        int current = page.node.charge();
        energy[0] = current & 65535; energy[1] = current >>> 16;
        energy[2]=page.node.standby();
    }
    @Override public void broadcastChanges() { updateEnergy(); super.broadcastChanges(); }
    public int standby(){return energy[2];}
    public int charge() { return (energy[0] & 65535) | (energy[1] << 16); }
    Node device() { return page == null ? null : page.node; }
    public View view() { return view; }
    public int code(int index) { return code(index, false); }
    public int code(int index, boolean single) { return (view.nonce << 7) | (single ? 64 : 0) | index; }
    @Override public boolean stillValid(Player p) {
        return page == null || (!used && p == page.player && page.valid.getAsBoolean());
    }
    @Override public boolean clickMenuButton(Player who, int code) {
        int i = code & 63;
        if (page == null || who.containerMenu != this || code < 0 || code >>> 7 != view.nonce ||
            i >= page.actions.size() || !stillValid(who) || !getCarried().isEmpty()) return false;
        Runnable action = ((code & 64) != 0 ? page.singles : page.actions).get(i);
        if (action == null) return false;
        used = true;
        action.run();
        if (who.containerMenu == this) page.player.closeContainer();
        return true;
    }
    @Override public void clicked(int slot, int button, ClickType click, Player player) {}
    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }
}
