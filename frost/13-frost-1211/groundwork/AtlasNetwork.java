package groundwork;

import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The stack only carries a random key. Send the chart exclusively to its current reader. */
final class AtlasNetwork {
    static Consumer<View> receive = ignored -> {};
    private static final WeakHashMap<ServerPlayer, Integer> lastEdit = new WeakHashMap<>();

    record View(UUID id, CompoundTag page, boolean open) implements CustomPacketPayload {
        static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_view"));
        View(FriendlyByteBuf in) { this(in.readUUID(), in.readNbt(), in.readBoolean()); }
        void write(FriendlyByteBuf out) { out.writeUUID(id).writeNbt(page).writeBoolean(open); }
        public Type<View> type() { return TYPE; }
    }

    record Edit(UUID id, int x, int z, int kind, String label) implements CustomPacketPayload {
        static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_edit"));
        Edit(FriendlyByteBuf in) {
            this(in.readUUID(), in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte(), in.readUtf(22));
        }
        void write(FriendlyByteBuf out) {
            out.writeUUID(id).writeByte(x).writeByte(z).writeByte(kind);
            out.writeUtf(label,22);
        }
        public Type<Edit> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(View.TYPE, CustomPacketPayload.codec(View::write, View::new),
            (message, ctx) -> receive.accept(message));
        registrar.playToServer(Edit.TYPE, CustomPacketPayload.codec(Edit::write, Edit::new),
            (message, ctx) -> {
                if (ctx.player() instanceof ServerPlayer player) edit(player, message);
            });
    }

    static void show(ServerPlayer player, UUID id, AtlasLibrary pages, boolean open) {
        if (!id.equals(AtlasItem.id(player.getMainHandItem()))) return;
        var page = pages.view(id);
        if (page != null) PacketDistributor.sendToPlayer(player, new View(id, page, open));
    }

    private static void edit(ServerPlayer player, Edit message) {
        if (!AtlasItem.allowed(player) || !message.id.equals(AtlasItem.id(player.getMainHandItem()))) return;
        if (lastEdit.getOrDefault(player,-10) + 2 > player.tickCount) return;
        lastEdit.put(player, player.tickCount);
        var pages = AtlasLibrary.get(player.serverLevel());
        if (!pages.edit(message.id, message.x, message.z, message.kind, message.label)) {
            player.displayClientMessage(Component.literal("Метка не изменилась. В атласе до 32 меток."), true);
        }
        show(player, message.id, pages, false);
    }
}
