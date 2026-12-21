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

    // A bit in the existing print byte; regular print payloads are unchanged.
    static final int EDIT_COPY=0x40;
    record Print(UUID id,long revision,AtlasLibrary.Clip clip,boolean seal,int noteMode,boolean includeFolios) implements CustomPacketPayload {
        static final Type<Print> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_print"));
        Print(UUID id,long revision,AtlasLibrary.Clip clip,boolean seal){
            this(id,revision,clip,seal,AtlasLibrary.PRINT_PLAIN,false);
        }
        Print(UUID id,long revision,AtlasLibrary.Clip clip,boolean seal,int noteMode){
            this(id,revision,clip,seal,noteMode,false);
        }
        Print(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),new AtlasLibrary.Clip(in.readUnsignedShort(),in.readUnsignedShort(),
                in.readUnsignedShort(),in.readInt()),in.readBoolean(),in.readUnsignedByte(),in.readBoolean());
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeShort(clip.x()).writeShort(clip.z()).writeShort(clip.span())
                .writeInt(clip.mask()).writeBoolean(seal).writeByte(noteMode).writeBoolean(includeFolios);
        }
        public Type<Print> type(){return TYPE;}
    }

    record Annotate(UUID id,long revision,int x,int z,String seen,String guess,String answer,int ref) implements CustomPacketPayload {
        static final Type<Annotate> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_annotate"));
        Annotate(UUID id,long revision,int x,int z,String seen,String guess,String answer){
            this(id,revision,x,z,seen,guess,answer,-2);
        }
        Annotate(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),in.readUnsignedShort(),in.readUnsignedShort(),
                in.readUtf(AtlasLibrary.NOTE_LIMIT),in.readUtf(AtlasLibrary.NOTE_LIMIT),in.readUtf(AtlasLibrary.NOTE_LIMIT),in.readInt());
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeShort(x).writeShort(z);
            out.writeUtf(seen,AtlasLibrary.NOTE_LIMIT).writeUtf(guess,AtlasLibrary.NOTE_LIMIT).writeUtf(answer,AtlasLibrary.NOTE_LIMIT).writeInt(ref);
        }
        public Type<Annotate> type(){return TYPE;}
    }

    record Legend(UUID id,long revision,String text) implements CustomPacketPayload {
        static final Type<Legend> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_legend"));
        Legend(FriendlyByteBuf in){this(in.readUUID(),in.readLong(),in.readUtf(AtlasLegend.MAX_TEXT));}
        void write(FriendlyByteBuf out){out.writeUUID(id).writeLong(revision).writeUtf(text,AtlasLegend.MAX_TEXT);}
        public Type<Legend> type(){return TYPE;}
    }

    record Detach(UUID id,long revision,int x,int z) implements CustomPacketPayload {
        static final Type<Detach> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_detach"));
        Detach(FriendlyByteBuf in){this(in.readUUID(),in.readLong(),in.readUnsignedShort(),in.readUnsignedShort());}
        void write(FriendlyByteBuf out){out.writeUUID(id).writeLong(revision).writeShort(x).writeShort(z);}
        public Type<Detach> type(){return TYPE;}
    }

    /** Capture always uses the server reader's real position. Coordinates only address known rooms for edit/delete. */
    record Room(UUID id,long revision,int anchorX,int anchorZ,int action,int u,int v,int floor,int kind,
                String label,String seen,String guess,String answer) implements CustomPacketPayload {
        static final Type<Room> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_room"));
        Room(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),in.readUnsignedShort(),in.readUnsignedShort(),in.readUnsignedByte(),
                in.readByte(),in.readByte(),in.readByte(),in.readUnsignedByte(),in.readUtf(22),
                in.readUtf(AtlasLibrary.NOTE_LIMIT),in.readUtf(AtlasLibrary.NOTE_LIMIT),in.readUtf(AtlasLibrary.NOTE_LIMIT));
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeShort(anchorX).writeShort(anchorZ).writeByte(action)
                .writeByte(u).writeByte(v).writeByte(floor).writeByte(kind);
            out.writeUtf(label,22).writeUtf(seen,AtlasLibrary.NOTE_LIMIT).writeUtf(guess,AtlasLibrary.NOTE_LIMIT)
                .writeUtf(answer,AtlasLibrary.NOTE_LIMIT);
        }
        public Type<Room> type(){return TYPE;}
    }

    record RoomLink(UUID id,long revision,int anchorX,int anchorZ,int su,int sv,int sf,
                    int tu,int tv,int tf,boolean clear) implements CustomPacketPayload {
        static final Type<RoomLink> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("luckygroundwork","atlas_room_link"));
        RoomLink(FriendlyByteBuf in){
            this(in.readUUID(),in.readLong(),in.readUnsignedShort(),in.readUnsignedShort(),
                in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readBoolean());
        }
        void write(FriendlyByteBuf out){
            out.writeUUID(id).writeLong(revision).writeShort(anchorX).writeShort(anchorZ)
                .writeByte(su).writeByte(sv).writeByte(sf).writeByte(tu).writeByte(tv).writeByte(tf).writeBoolean(clear);
        }
        public Type<RoomLink> type(){return TYPE;}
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
        var registrar = event.registrar("9");
        registrar.playToClient(Bearing.TYPE,CustomPacketPayload.codec(Bearing::write,Bearing::new),
            (message,ctx)->guide.accept(message));
        registrar.playToServer(Navigate.TYPE,CustomPacketPayload.codec(Navigate::write,Navigate::new),
            (message,ctx)->{
                if(!(ctx.player() instanceof ServerPlayer player) || !accepts(player,message.id))return;
                var pages=AtlasLibrary.get(player.serverLevel());
                if(message.direction!=0 && (!pages.current(message.id,message.revision) ||
                    pages.sealed(message.id)!=(message.direction==3))){
                    // Navigation closes the atlas immediately, so its screen cannot show a receipt.
                    player.displayClientMessage(Component.literal("Лист изменился. Открой атлас и повтори"),true);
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
                if(!(ctx.player() instanceof ServerPlayer player))return;
                boolean editAfter=(message.noteMode & EDIT_COPY)!=0;
                int mode=message.noteMode & ~EDIT_COPY;
                if(!AtlasLibrary.validPrintMode(mode) || editAfter && message.seal || !accepts(player,message.id))return;
                AtlasItem.print(player,message.id,message.clip,message.revision,message.seal,mode,
                    message.includeFolios && !message.seal,editAfter);
            });
        registrar.playToServer(Annotate.TYPE,CustomPacketPayload.codec(Annotate::write,Annotate::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id))
                    annotate(player,message);
            });
        registrar.playToServer(Legend.TYPE,CustomPacketPayload.codec(Legend::write,Legend::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id))
                    legend(player,message);
            });
        registrar.playToServer(Detach.TYPE,CustomPacketPayload.codec(Detach::write,Detach::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id))
                    detach(player,message);
            });
        registrar.playToServer(Room.TYPE,CustomPacketPayload.codec(Room::write,Room::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id))
                    room(player,message);
            });
        registrar.playToServer(RoomLink.TYPE,CustomPacketPayload.codec(RoomLink::write,RoomLink::new),
            (message,ctx)->{
                if(ctx.player() instanceof ServerPlayer player && accepts(player,message.id))
                    roomLink(player,message);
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
        page.putIntArray("surveyActive",AtlasSurveyRun.active(player,id));
        UUID other=AtlasItem.id(player.getOffhandItem());
        if(other!=null && !other.equals(id) && pages.exists(other) && !pages.sealed(other) && nearTable(player)){
            var source=pages.packet(other,true);
            // Cartography previews show exactly the material eligible for transfer.
            var pins=source.getList("pins",net.minecraft.nbt.Tag.TAG_COMPOUND);
            for(int i=0;i<pins.size();i++){
                var pin=pins.getCompound(i);
                pin.remove("seen");
                pin.remove("guess");
                pin.remove("answer");
                pin.remove("ref");
                pin.remove("folio");
            }
            source.putUUID("id",other);
            page.put("other",source);
        }
        return page;
    }

    static void showDraft(ServerPlayer player,UUID copy,UUID original,AtlasLibrary pages){
        var data=page(player,copy,pages,true);
        if(data==null || !copy.equals(AtlasItem.id(player.getMainHandItem()))
                || !original.equals(AtlasItem.id(player.getOffhandItem())))return;
        data.remove("other");
        data.putUUID("draftOriginal",original);
        PacketDistributor.sendToPlayer(player,new View(copy,data,true));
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
        if(!AtlasItem.allowed(player)||AtlasBurn.active(player)||!id.equals(AtlasItem.id(player.getMainHandItem())))return false;
        int now=player.tickCount;
        if(lastEdit.getOrDefault(player,-10)+2>now){
            receipt(player,id,"Секунду, чернила сохнут",false);
            return false;
        }
        lastEdit.put(player,now);
        return true;
    }

    private static void annotate(ServerPlayer player,Annotate message){
        var pages=AtlasLibrary.get(player.serverLevel());
        if(!pages.current(message.id,message.revision)){
            receipt(player,message.id,"Лист обновлён. Повтори запись",true);
            return;
        }
        boolean changed=message.ref==-2
            ? pages.annotate(message.id,message.revision,message.x,message.z,message.seen,message.guess,message.answer)
            : pages.annotate(message.id,message.revision,message.x,message.z,message.seen,message.guess,message.answer,message.ref);
        if(!changed){
            receipt(player,message.id,"Заметки не изменились",false);
            return;
        }
        var data=pages.packet(message.id,false);
        data.putString("receipt","Заметки записаны");
        PacketDistributor.sendToPlayer(player,new View(message.id,data,false));
    }

    private static void detach(ServerPlayer player,Detach request){
        var pages=AtlasLibrary.get(player.serverLevel());
        if(!pages.current(request.id,request.revision) || pages.sealed(request.id)){
            receipt(player,request.id,"Лист обновлён. Повтори запись",true);
            return;
        }
        if(!AtlasLegend.blank(player.getOffhandItem())){
            receipt(player,request.id,"Возьми чистую книгу с пером во вторую руку",false);
            return;
        }
        var detached=pages.detach(request.id,request.revision,request.x,request.z);
        if(detached==null){
            receipt(player,request.id,"Здесь нет записей для отдельного листка",false);
            return;
        }
        writeOffhand(player,AtlasLegend.leaf(detached));
        var data=pages.packet(request.id,false);
        data.putString("receipt","Записи вынесены, метка осталась");
        data.putBoolean("detached",true);
        PacketDistributor.sendToPlayer(player,new View(request.id,data,false));
    }

    private static void room(ServerPlayer player,Room request){
        var pages=AtlasLibrary.get(player.serverLevel());
        // A running survey can publish more geometry between the screen opening and Stop.
        // Stopping this exact player's run only clears temporary state. Starting a run
        // or changing a page still requires the current revision and a writable book.
        int[] run=request.action==5?AtlasSurveyRun.active(player,request.id):new int[0];
        boolean stopping=run.length==2 && run[0]==request.anchorX && run[1]==request.anchorZ;
        if(pages.sealed(request.id) || !stopping && !pages.current(request.id,request.revision)){
            receipt(player,request.id,"Лист обновлён. Проверь схему и повтори.",true);
            return;
        }
        if(request.action==5){
            String notice=AtlasSurveyRun.toggle(player,pages,request.id,request.revision,request.anchorX,request.anchorZ);
            var active=AtlasSurveyRun.active(player,request.id);
            var data=pages.packet(request.id,false);
            data.putIntArray("surveyActive",active);
            data.putString("receipt",notice);
            if(active.length==2 && active[0]==request.anchorX && active[1]==request.anchorZ
                    && notice.startsWith("Съёмка началась")){
                data.putBoolean("surveyWalk",true);
                player.displayClientMessage(Component.literal(notice),true);
            }
            PacketDistributor.sendToPlayer(player,new View(request.id,data,false));
            return;
        }
        if(request.action==4){
            if(!AtlasLegend.blank(player.getOffhandItem())){
                receipt(player,request.id,"Возьми чистую книгу с пером во вторую руку.",false);
                return;
            }
            var leaf=pages.detachRoom(request.id,request.revision,request.anchorX,request.anchorZ,
                request.u,request.v,request.floor);
            if(leaf==null){
                receipt(player,request.id,"В этой комнате нет записей для отдельного листка.",false);
                return;
            }
            writeOffhand(player,AtlasLegend.leaf(leaf));
            var data=pages.packet(request.id,false);
            data.putString("receipt","Записи вынесены, схема и проходы остались.");
            data.putBoolean("roomDetached",true);
            data.putIntArray("roomFocus",new int[]{request.u,request.v,request.floor});
            PacketDistributor.sendToPlayer(player,new View(request.id,data,false));
            return;
        }
        if(request.action==3){
            var where=pages.locateInFolio(request.id,request.revision,request.anchorX,request.anchorZ,
                player.getBlockX(),player.getBlockY(),player.getBlockZ());
            var reply=new CompoundTag();
            reply.putString("receipt",where.status());
            if(where.cell()!=null){
                reply.putIntArray("roomCursor",where.cell());
                int pixel=pages.pixelInFolio(request.id,request.revision,request.anchorX,request.anchorZ,
                    player.getBlockX(),player.getBlockY(),player.getBlockZ());
                if(pixel>=0)reply.putInt("roomPixel",pixel);
            }
            PacketDistributor.sendToPlayer(player,new View(request.id,reply,false));
            return;
        }
        var result=switch(request.action){
            case 0->pages.captureRoom(request.id,request.revision,request.anchorX,request.anchorZ,
                player.getBlockX(),player.getBlockY(),player.getBlockZ(),request.kind,request.label,
                request.seen,request.guess,request.answer);
            case 1,2->pages.editRoom(request.id,request.revision,request.anchorX,request.anchorZ,
                request.u,request.v,request.floor,request.kind,request.label,request.seen,request.guess,request.answer,
                request.action==2);
            default->null;
        };
        roomReply(player,request.id,pages,result);
    }

    private static void roomLink(ServerPlayer player,RoomLink request){
        var pages=AtlasLibrary.get(player.serverLevel());
        if(!pages.current(request.id,request.revision) || pages.sealed(request.id)){
            receipt(player,request.id,"Лист обновлён. Проверь схему и повтори.",true);
            return;
        }
        roomReply(player,request.id,pages,pages.linkRoom(request.id,request.revision,request.anchorX,request.anchorZ,
            request.su,request.sv,request.sf,request.tu,request.tv,request.tf,request.clear));
    }

    private static void roomReply(ServerPlayer player,UUID id,AtlasLibrary pages,AtlasLibrary.RoomResult result){
        if(result==null){
            receipt(player,id,"Не удалось обновить страницу подземелья.",false);
            return;
        }
        if(!result.changed()){
            receipt(player,id,result.status(),false);
            return;
        }
        var data=pages.packet(id,false);
        data.putString("receipt",result.status());
        data.putIntArray("roomFocus",new int[]{result.u(),result.v(),result.floor()});
        PacketDistributor.sendToPlayer(player,new View(id,data,false));
    }

    private static void legend(ServerPlayer player,Legend message){
        var pages=AtlasLibrary.get(player.serverLevel());
        if(!pages.current(message.id,message.revision) || pages.sealed(message.id)){
            receipt(player,message.id,"Лист обновлён. Повтори запись",true);
            return;
        }
        var book=player.getOffhandItem();
        if(!AtlasLegend.blank(book)){
            receipt(player,message.id,"Возьми чистую книгу с пером во вторую руку",false);
            return;
        }
        var out=AtlasLegend.create(message.text);
        if(out.isEmpty()){
            receipt(player,message.id,"Легенда не записана: проверь строки",false);
            return;
        }
        writeOffhand(player,out);
        receipt(player,message.id,"Легенда записана в отдельную книгу",false);
    }

    private static void writeOffhand(ServerPlayer player,net.minecraft.world.item.ItemStack stack){
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,stack);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.PLAYERS,.8f,1.15f);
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
