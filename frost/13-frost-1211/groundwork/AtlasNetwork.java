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

    record Edit(UUID id, long revision, int x, int z, int kind, String label) implements CustomPacketPayload {
        static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_edit"));
        Edit(FriendlyByteBuf in) {
            this(in.readUUID(), in.readLong(), in.readUnsignedShort(), in.readUnsignedShort(), in.readUnsignedByte(), in.readUtf(22));
        }
        void write(FriendlyByteBuf out) {
            out.writeUUID(id).writeLong(revision).writeShort(x).writeShort(z).writeByte(kind);
            out.writeUtf(label,22);
        }
        public Type<Edit> type() { return TYPE; }
    }

    record Print(UUID id,long revision,AtlasLibrary.Clip clip) implements CustomPacketPayload {
        static final Type<Print> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_print"));
        Print(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),new AtlasLibrary.Clip(in.readUnsignedShort(),in.readUnsignedShort(),
                in.readUnsignedShort(),in.readInt()));
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeShort(clip.x()).writeShort(clip.z()).writeShort(clip.span()).writeInt(clip.mask());
        }
        public Type<Print> type(){return TYPE;}
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(Print.TYPE,CustomPacketPayload.codec(Print::write,Print::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id) && message.clip.valid())
                    AtlasItem.print(player,message.id,message.clip,message.revision);
            });
        registrar.playToClient(View.TYPE, CustomPacketPayload.codec(View::write, View::new),
            (message, ctx) -> receive.accept(message));
        registrar.playToServer(Edit.TYPE, CustomPacketPayload.codec(Edit::write, Edit::new),
            (message, ctx) -> {
                if (ctx.player() instanceof ServerPlayer player) edit(player, message);
            });
    }

    static void show(ServerPlayer player, UUID id, AtlasLibrary pages, boolean open) {
        if (!id.equals(AtlasItem.id(player.getMainHandItem()))) return;
        var page = pages.packet(id,open);
        if (page != null) PacketDistributor.sendToPlayer(player, new View(id, page, open));
    }

    static void receipt(ServerPlayer player,UUID id,String notice,boolean refresh){
        receipt(player,id,notice,refresh,false);
    }

    static void receipt(ServerPlayer player,UUID id,String notice,boolean refresh,boolean printed){
        var page=refresh?AtlasLibrary.get(player.serverLevel()).packet(id,true):new CompoundTag();
        if(page==null || !id.equals(AtlasItem.id(player.getMainHandItem())))return;
        page.putString("receipt",notice);
        page.putBoolean("printed",printed);
        PacketDistributor.sendToPlayer(player,new View(id,page,false));
    }

    private static boolean accepts(ServerPlayer player,UUID id){
        if(!AtlasItem.allowed(player)||!id.equals(AtlasItem.id(player.getMainHandItem())))return false;
        int now=player.tickCount;
        if(lastEdit.getOrDefault(player,-10)+2>now){
            receipt(player,id,"Секунду, чернила сохнут",false);
            return false;
        }
        lastEdit.put(player,now);
        return true;
    }

    private static void edit(ServerPlayer player, Edit message) {
        if(!accepts(player,message.id))return;
        var pages = AtlasLibrary.get(player.serverLevel());
        if (!pages.current(message.id,message.revision)){
            receipt(player,message.id,"Лист обновлён. Повтори запись",true);
            return;
        }
        if (!pages.edit(message.id, message.x, message.z, message.kind, message.label)) {
            player.displayClientMessage(Component.literal("Метка не изменилась. В атласе до 32 меток."), true);
        }
        show(player, message.id, pages, false);
    }
}
