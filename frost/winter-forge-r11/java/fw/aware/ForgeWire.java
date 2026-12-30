package fw.aware;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Fixed-size messages. No client-supplied damage, charges, locations, durations or target IDs. */
final class ForgeWire {
    static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String key){
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","forge_"+key));
    }
    static void send(ServerPlayer p,CustomPacketPayload m){
        if(p.connection!=null&&!p.isRemoved())PacketDistributor.sendToPlayer(p,m);
    }
    record Request(int action,int slot,int ticket) implements CustomPacketPayload {
        static final Type<Request> TYPE=id("action");
        public Type<Request> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.of((b,s)->b.writeByte(s.action).writeByte(s.slot).writeInt(s.ticket),
            b->new Request(b.readUnsignedByte(),b.readUnsignedByte(),b.readInt()));
        void run(ServerPlayer p){
            if(!p.isAlive()||p.isRemoved()||p.isSpectator()||p.isSleeping()||p.containerMenu!=p.inventoryMenu||slot>22)return;
            if(!Atelier.allow(p))return;
            switch(action){
                case 0->Atelier.refresh(p,slot,ticket);
                case 1,2,3->Atelier.begin(p,slot,action,ticket);
                case 4->Atelier.close(p,ticket);
                case 5->Signatures.action(p,slot,p.isShiftKeyDown());
                case 6->{if(slot>=1&&slot<=21)Atelier.open(p,slot,null);}
                default->{}
            }
        }
        static void send(int op,int i,int nonce){PacketDistributor.sendToServer(new Request(op,i,nonce));}
    }
    record Page(int ticket,int index,int kind,int note,int remaining,int[] entries) implements CustomPacketPayload {
        static final Type<Page> TYPE=id("page");
        public Type<Page> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Page> CODEC=new StreamCodec<>(){
            public void encode(ByteBuf b,Page a){
                b.writeInt(a.ticket).writeByte(a.index).writeByte(a.kind).writeByte(a.note).writeShort(a.remaining);
                for(int v:a.entries)b.writeInt(v);
            }
            public Page decode(ByteBuf b){
                int t=b.readInt(),i=b.readUnsignedByte(),k=b.readUnsignedByte(),n=b.readUnsignedByte(),r=b.readUnsignedShort();
                int[] cells=new int[21];for(int c=0;c<21;c++)cells[c]=b.readInt();
                return new Page(t,i,k,n,r,cells);
            }
        };
    }
    record Display(int actor,int weapon,int value,int extra,int flags,int waitTicks,int side) implements CustomPacketPayload {
        static final Type<Display> TYPE=id("display");
        public Type<Display> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Display> CODEC=StreamCodec.of((b,m)->b.writeInt(m.actor).writeByte(m.weapon)
            .writeInt(m.value).writeInt(m.extra).writeInt(m.flags).writeInt(m.waitTicks).writeInt(m.side),
            b->new Display(b.readInt(),b.readUnsignedByte(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt()));
    }
    static void point(ByteBuf b,Vec3 v){b.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);}
    static Vec3 point(ByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    record Scene(int actor,int target,int weapon,int act,int variant,int ticks,Vec3 a,Vec3 b) implements CustomPacketPayload {
        static final Type<Scene> TYPE=id("scene");
        public Type<Scene> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Scene> CODEC=StreamCodec.of((b,m)->{
            b.writeInt(m.actor).writeInt(m.target).writeByte(m.weapon).writeByte(m.act).writeInt(m.variant).writeShort(m.ticks);
            point(b,m.a);point(b,m.b);
        },b->new Scene(b.readInt(),b.readInt(),b.readUnsignedByte(),b.readUnsignedByte(),b.readInt(),b.readUnsignedShort(),point(b),point(b)));
    }
    static void fx(ServerPlayer p,Entity x,int i,int act,int variant,int ticks,Vec3 a,Vec3 b){
        if(p.connection!=null&&!p.isRemoved())PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
            new Scene(p.getId(),x==null?-1:x.getId(),i,act,variant,ticks,a,b));
    }
    static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("winterForge1");
        r.playToServer(Request.TYPE,Request.CODEC,(m,c)->c.enqueueWork(()->m.run((ServerPlayer)c.player())));
        r.playToClient(Page.TYPE,Page.CODEC,(m,c)->c.enqueueWork(()->ForgeBook.open(m)));
        r.playToClient(Scene.TYPE,Scene.CODEC,(m,c)->c.enqueueWork(()->AuroraArms.scene(m)));
        r.playToClient(Display.TYPE,Display.CODEC,(m,c)->c.enqueueWork(()->AuroraArms.display(m)));
    }
}
