package fw.season;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A private one-use page. No template, script or unselected detail travels to a client. */
public final class Pages {
    private Pages() {}
    public record Button(String caption, Consumer<ServerPlayer> click) {
        @Override public String toString(){return "FrostSeason button";}
        public Button {
            Objects.requireNonNull(click);
            if (caption.isBlank() || caption.length() > 96) throw new IllegalArgumentException("FW30 P01");
        }
    }
    private record Active(ServerPlayer viewer, long token, long expires, List<Button> actions) {
        @Override public String toString(){return "FrostSeason view";}
    }
    private static final Map<UUID, Active> open = new HashMap<>();

    record Sheet(long token, String heading, String body, List<String> labels) implements CustomPacketPayload {
        static final Type<Sheet> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("frostseason","sheet"));
        @Override public String toString(){return "FrostSeason sheet";}
        public Type<Sheet> type() { return TYPE; }
        Sheet(FriendlyByteBuf b) { this(b.readLong(), b.readUtf(96), b.readUtf(2600), labels(b)); }
        private static List<String> labels(FriendlyByteBuf b) {
            int n = b.readUnsignedByte();
            if (n > 8) throw new IllegalArgumentException("FW30 P02");
            List<String> labels = new ArrayList<>();
            for (int i = 0; i < n; i++) labels.add(b.readUtf(96));
            return List.copyOf(labels);
        }
        void write(FriendlyByteBuf b) {
            b.writeLong(token).writeUtf(heading,96).writeUtf(body,2600);
            b.writeByte(labels.size());
            labels.forEach(label -> b.writeUtf(label,96));
        }
    }
    record Click(long token, int slot) implements CustomPacketPayload {
        static final Type<Click> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("frostseason","press"));
        @Override public String toString(){return "FrostSeason input";}
        public Type<Click> type() { return TYPE; }
        Click(FriendlyByteBuf b) { this(b.readLong(), b.readByte()); }
        void write(FriendlyByteBuf b) { b.writeLong(token); b.writeByte(slot); }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToClient(Sheet.TYPE, CustomPacketPayload.codec(Sheet::write, Sheet::new),
            (m,ctx) -> FolioScreen.accept(m));
        r.playToServer(Click.TYPE, CustomPacketPayload.codec(Click::write, Click::new),
            (m,ctx) -> { if (ctx.player() instanceof ServerPlayer p) handle(p, m); });
    }
    public static void show(ServerPlayer p, String heading, String body, Button... buttons) {
        if (!Season.active(p)) return;
        if (heading.isBlank() || heading.length() > 96 || body.length() > 2600 || buttons.length > 8)
            throw new IllegalArgumentException("FW30 P03");
        long token = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        var view = new Active(p, token, p.getServer().getTickCount() + 20L * 300, List.of(buttons));
        open.put(p.getUUID(), view);
        PacketDistributor.sendToPlayer(p, new Sheet(token, heading, body,
            view.actions.stream().map(Button::caption).toList()));
    }
    public static void close(ServerPlayer p) {
        Active view = open.remove(p.getUUID());
        if (view != null && !p.hasDisconnected())
            PacketDistributor.sendToPlayer(p, new Sheet(0,"","",List.of()));
    }
    private static void handle(ServerPlayer p, Click m) {
        Active view = open.get(p.getUUID());
        if (view == null || view.token != m.token || view.viewer != p) return;
        open.remove(p.getUUID());
        if (m.slot == -1) return;
        if (m.slot < 0 || m.slot >= view.actions.size() || p.getServer().getTickCount() > view.expires ||
            !Season.active(p) || p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()) return;
        try { view.actions.get(m.slot).click.accept(p); }
        catch (RuntimeException | LinkageError unavailable) { Season.warn("P04"); }
    }
    static void leave(ServerPlayer p) { open.remove(p.getUUID()); }
    static void clear() { open.clear(); }
}
