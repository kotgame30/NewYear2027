package groundwork;

import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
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

    record Print(UUID id,long revision,AtlasLibrary.Clip clip,boolean seal) implements CustomPacketPayload {
        static final Type<Print> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_print"));
        Print(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),new AtlasLibrary.Clip(in.readUnsignedShort(),in.readUnsignedShort(),
                in.readUnsignedShort(),in.readInt()),in.readBoolean());
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeShort(clip.x()).writeShort(clip.z()).writeShort(clip.span()).writeInt(clip.mask()).writeBoolean(seal);
        }
        public Type<Print> type(){return TYPE;}
    }

    static Consumer<Bearing> guide = ignored -> {};

    record Bearing(UUID id,int dx,int dz,int n,int total,String label) implements CustomPacketPayload {
        static final Type<Bearing> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_bearing"));
        Bearing(FriendlyByteBuf in){
            this(in.readUUID(),in.readInt(),in.readInt(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUtf(64));
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeInt(dx).writeInt(dz).writeByte(n).writeByte(total).writeUtf(label,64);
        }
        public Type<Bearing> type(){return TYPE;}
    }

    static void bearing(ServerPlayer player,UUID id,int dx,int dz,int n,int total,String label) {
        PacketDistributor.sendToPlayer(player,new Bearing(id,dx,dz,n,total,label));
    }

    record Navigate(UUID id,long revision,int direction,int x,int z) implements CustomPacketPayload {
        static final Type<Navigate> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_navigate"));
        Navigate(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),in.readByte(),in.readUnsignedShort(),in.readUnsignedShort());
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeByte(direction).writeShort(x).writeShort(z);
        }
        public Type<Navigate> type(){return TYPE;}
    }

    record Trace(UUID id,long revision,UUID other,long fromRevision,AtlasLibrary.Clip clip) implements CustomPacketPayload {
        static final Type<Trace> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_trace"));
        Trace(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),in.readUUID(),in.readLong(),new AtlasLibrary.Clip(
                in.readUnsignedShort(),in.readUnsignedShort(),in.readUnsignedShort(),in.readInt()));
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeUUID(other).writeLong(fromRevision);
            out.writeShort(clip.x()).writeShort(clip.z()).writeShort(clip.span()).writeInt(clip.mask());
        }
        public Type<Trace> type(){return TYPE;}
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        registrar.playToClient(Bearing.TYPE,CustomPacketPayload.codec(Bearing::write,Bearing::new),
            (message,ctx)->guide.accept(message));
        registrar.playToServer(Navigate.TYPE,CustomPacketPayload.codec(Navigate::write,Navigate::new),
            (message,ctx)->{
                if(!(ctx.player() instanceof ServerPlayer player) || !accepts(player,message.id))return;
                var pages=AtlasLibrary.get(player.serverLevel());
                if(message.direction!=0 && (!pages.current(message.id,message.revision) ||
                    pages.sealed(message.id)!=(message.direction==3))){
                    receipt(player,message.id,"Лист изменился. Открой заново",true);
                    return;
                }
                if(message.direction>=-1 && message.direction<=3 && message.x<AtlasLibrary.SIZE && message.z<AtlasLibrary.SIZE)
                    AtlasGuide.start(player,message.id,message.direction,message.x,message.z);
            });
        registrar.playToServer(Trace.TYPE,CustomPacketPayload.codec(Trace::write,Trace::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id))trace(player,message);
            });
        registrar.playToServer(Print.TYPE,CustomPacketPayload.codec(Print::write,Print::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id) && message.clip.valid())
                    AtlasItem.print(player,message.id,message.clip,message.revision,message.seal);
            });
        registrar.playToClient(View.TYPE, CustomPacketPayload.codec(View::write, View::new),
            (message, ctx) -> receive.accept(message));
        registrar.playToServer(Edit.TYPE, CustomPacketPayload.codec(Edit::write, Edit::new),
            (message, ctx) -> {
                if (ctx.player() instanceof ServerPlayer player) edit(player, message);
            });
    }

    private static boolean nearTable(ServerPlayer player){
        var level=player.serverLevel();
        var pos=player.blockPosition();
        for(var block:BlockPos.betweenClosed(pos.offset(-4,-4,-4),pos.offset(4,4,4))){
            if(Vec3.atCenterOf(block).distanceToSqr(player.position())>16 || !level.hasChunkAt(block))continue;
            if(level.getBlockState(block).is(Blocks.CARTOGRAPHY_TABLE))return true;
        }
        return false;
    }

    private static void trace(ServerPlayer player,Trace request){
        UUID id=request.id;
        var pages=AtlasLibrary.get(player.serverLevel());
        if(!request.other.equals(AtlasItem.id(player.getOffhandItem())) || !nearTable(player)){
            receipt(player,id,"Проверь стол и обе книги",true);
            return;
        }
        if(!pages.merge(id,request.revision,request.other,request.fromRevision,request.clip)){
            receipt(player,id,"Проверь выбор и свободные места",true);
            return;
        }
        receipt(player,id,"Сведения перенесены в основной атлас",true,true);
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.PLAYERS,.8f,.9f);
    }

    private static CompoundTag page(ServerPlayer player,UUID id,AtlasLibrary pages,boolean full){
        var page=pages.packet(id,full);
        if(!full || page==null || pages.sealed(id))return page;
        UUID other=AtlasItem.id(player.getOffhandItem());
        if(other!=null && !other.equals(id) && pages.exists(other) && !pages.sealed(other) && nearTable(player)){
            var source=pages.packet(other,true);
            source.putUUID("id",other);
            page.put("other",source);
        }
        return page;
    }

    static void show(ServerPlayer player, UUID id, AtlasLibrary pages, boolean open) {
        if (!id.equals(AtlasItem.id(player.getMainHandItem()))) return;
        var page = page(player,id,pages,open);
        if (page != null) PacketDistributor.sendToPlayer(player, new View(id, page, open));
    }

    static void receipt(ServerPlayer player,UUID id,String notice,boolean refresh){
        receipt(player,id,notice,refresh,false);
    }

    static void receipt(ServerPlayer player,UUID id,String notice,boolean refresh,boolean printed){
        var page=refresh?page(player,id,AtlasLibrary.get(player.serverLevel()),true):new CompoundTag();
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
