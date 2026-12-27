package fw.trials;

import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A private snapshot. The client can request its own page, never set a timer,
 * a destination, an identity, credit or a prize. No unexplored secret is sent. */
final class Journal {
    private static final Map<ServerPlayer,Long> requests=new WeakHashMap<>();
    static final int OPEN=0, COOLDOWN=1, WAITING=2, PREPARING=3, OFFLINE=4;
    static final int MINE=1, WON=2, HERE=4, EXTRA=8, EARNED=16, FOLIO=32;
    record Page(int cycle,int clears,int state,int seconds,int flags,String next,String path) {
        boolean has(int bit){return (flags&bit)!=0;}
        Page(RegistryFriendlyByteBuf b){
            this(b.readVarInt(),b.readVarInt(),b.readUnsignedByte(),b.readVarInt(),b.readUnsignedByte(),b.readUtf(64),b.readUtf(64));
        }
        void write(RegistryFriendlyByteBuf b){
            b.writeVarInt(cycle);b.writeVarInt(clears);b.writeByte(state);b.writeVarInt(seconds);
            b.writeByte(flags);b.writeUtf(next,64);b.writeUtf(path,64);
        }
    }
    record Request() implements CustomPacketPayload {
        static final Request ONE=new Request();
        static final Type<Request> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("frosttrials","journal_request"));
        public Type<Request> type(){return ID;}
    }
    record View(boolean open,int waiting,boolean casePending,List<Page> pages) implements CustomPacketPayload {
        static final Type<View> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("frosttrials","journal"));
        static final StreamCodec<RegistryFriendlyByteBuf,View> CODEC=StreamCodec.of((b,s)->{
            b.writeBoolean(s.open);b.writeVarInt(s.waiting);b.writeBoolean(s.casePending);
            for(var page:s.pages)page.write(b);
        },b->new View(b.readBoolean(),b.readVarInt(),b.readBoolean(),List.of(new Page(b),new Page(b),new Page(b))));
        public Type<View> type(){return ID;}
    }
    static void register(IEventBus mod){
        mod.addListener((RegisterPayloadHandlersEvent e)->{
            var r=e.registrar("1");
            r.playToClient(View.ID,View.CODEC,(m,c)->ExpeditionPane.accept(m));
            r.playToServer(Request.ID,StreamCodec.unit(Request.ONE),(m,c)->{
                if(c.player() instanceof ServerPlayer p&&Returns.current()!=null)show(p,false);
            });
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e)->e.getDispatcher().register(
            Commands.literal("dungeons").requires(c->c.isPlayer()&&Returns.current()!=null)
                .executes(c->show(c.getSource().getPlayerOrException(),true))
                .then(Commands.literal("chat").executes(c->chat(c.getSource().getPlayerOrException())))));
    }
    private static Page page(Returns loop,Dungeon d,ServerPlayer p,long now){
        var h=loop.data.entries.get(d);
        var r=h.round;
        var me=h.pages.get(p.getUUID());
        boolean here=p.level()==loop.world&&loop.sites.get(d).inside(p.blockPosition());
        int seconds=r.seconds(now);
        int state=!loop.online(d)?OFFLINE:!r.closed()?OPEN:seconds>0?COOLDOWN:loop.occupied(d)?WAITING:PREPARING;
        int bits=0;
        if(p.getUUID().equals(h.champion))bits|=MINE;
        if(h.champion!=null||h.historic&&d!=Dungeon.GLASS)bits|=WON;
        if(here)bits|=HERE;
        if(h.extra&&here&&!r.closed())bits|=EXTRA;
        if(me!=null){
            if(me.clears>0&&!me.pendingPoint)bits|=EARNED;
            if(me.edition!=null)bits|=FOLIO;
        }
        return new Page(r.number,me==null?0:me.clears,state,state==OFFLINE?0:seconds,bits,
            state==OPEN?loop.sites.get(d).hint(loop.world):"",me!=null&&me.learned?Relics.knowledge(d):"");
    }
    private static int show(ServerPlayer p,boolean open){
        var loop=Returns.current();
        if(loop==null)return 0;
        long tick=loop.world.getGameTime();
        if(tick-requests.getOrDefault(p,-100L)<(open?4:20))return 0;
        requests.put(p,tick);
        long now=System.currentTimeMillis();
        var view=new View(open,loop.data.waiting(p.getUUID()),fw.theatre.Encore.pending(loop.world,p),
            Arrays.stream(Dungeon.values()).map(d->page(loop,d,p,now)).toList());
        PacketDistributor.sendToPlayer(p,view);
        return 1;
    }
    private static int chat(ServerPlayer p){
        var loop=Returns.current();
        if(loop==null)return 0;
        long now=System.currentTimeMillis();
        for(var d:Dungeon.values()){
            Page me=page(loop,d,p,now);
            p.sendSystemMessage(Component.literal("§6"+d.title+" §8· §f"+loop.state(d,now)+" §8· §bПобед "+me.clears+
                (me.path.isEmpty()?"":" §8· §f"+me.path)));
        }
        if(loop.data.waiting(p.getUUID())>0||fw.theatre.Encore.pending(loop.world,p))
            p.sendSystemMessage(Component.literal("§eЧасть добычи ждёт свободного места в инвентаре."));
        return 1;
    }
}
