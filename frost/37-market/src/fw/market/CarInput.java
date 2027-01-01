package fw.market;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Cabin controls require the sender's own seat. Exterior use sends the click's view,
 * never a seat number or client-supplied position. A buckle is addressed
 * to the current boarding stop and one of the public, validated stops. */
public record CarInput(int car,int key) implements CustomPacketPayload {
    public static final int HORN=1,RADIO=2,HEAD=3,CEILING=4,DOOR=5,LEAVE=6,RIDE=7,TALK=8;
    static final int BOOK=16;
    public static int booking(int from,int to){return BOOK+from*Foma.stopCount()+to;}
    private static final Type<CarInput> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostmarket","cabin"));
    public Type<CarInput> type(){return TYPE;}
    private CarInput(FriendlyByteBuf buf){this(buf.readVarInt(),buf.readUnsignedByte());}
    private void write(FriendlyByteBuf buf){buf.writeVarInt(car);buf.writeByte(key);}
    public static void send(Gelik car,int key){PacketDistributor.sendToServer(new CarInput(car.getId(),key));}
    private record Touch(int car,float pitch,float yaw,boolean sneak) implements CustomPacketPayload {
        static final Type<Touch> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frostmarket","car_use"));
        public Type<Touch> type(){return TYPE;}
        Touch(FriendlyByteBuf b){this(b.readVarInt(),b.readFloat(),b.readFloat(),b.readBoolean());}
        void write(FriendlyByteBuf b){b.writeVarInt(car);b.writeFloat(pitch);b.writeFloat(yaw);b.writeBoolean(sneak);}
    }
    public static void touch(Gelik car,Player p){
        PacketDistributor.sendToServer(new Touch(car.getId(),p.getXRot(),p.getYRot(),p.isShiftKeyDown()));
    }
    static void register(RegisterPayloadHandlersEvent event){
        var channel=event.registrar("1");
        channel.playToServer(TYPE,CustomPacketPayload.codec(CarInput::write,CarInput::new),(m,c)->{
            if(c.player() instanceof ServerPlayer p&&p.getVehicle() instanceof Gelik g&&g.getId()==m.car)
                g.control(p,m.key);
        });
        channel.playToServer(Touch.TYPE,CustomPacketPayload.codec(Touch::write,Touch::new),(m,c)->{
            var car=Gelik.cabin(Foma.live);
            if(car!=null&&car.getId()==m.car&&c.player() instanceof ServerPlayer p)
                car.touch(p,m.pitch,m.yaw,m.sneak);
        });
    }
}
