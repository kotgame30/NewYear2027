package fw.aware;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Owner-only aiming state, or an observed shot / contact. No client-supplied position. */
record BowSignal(int kind,int actor,int mode,int value,Vec3 at,Vec3 other) implements CustomPacketPayload {
    static final int STATE=0, LOOSE=1, HEAD=2, IMPACT=3, PUSH=4, PINNED=5, BLOOD=6,
        WHISTLE=7, FIRST=8, STRING=9, CUT=10, CAUGHT=11, SALUTE=12, WEATHER=13, SHADOW=14,
        MISSED=15, CHIME=16, PREPARE=17, NOTCH=18, DRAWING=19;
    static final Type<BowSignal> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","bow"));
    @Override public Type<BowSignal> type(){return TYPE;}
    static final StreamCodec<ByteBuf,BowSignal> CODEC=new StreamCodec<>(){
        public void encode(ByteBuf b,BowSignal f){
            b.writeByte(f.kind).writeInt(f.actor).writeByte(f.mode).writeInt(f.value);
            if(f.kind==STATE)return;
            b.writeDouble(f.at.x).writeDouble(f.at.y).writeDouble(f.at.z);
            b.writeFloat((float)f.other.x).writeFloat((float)f.other.y).writeFloat((float)f.other.z);
        }
        public BowSignal decode(ByteBuf b){
            int k=b.readUnsignedByte(),id=b.readInt(),m=b.readUnsignedByte(),n=b.readInt();
            if(k==STATE)return new BowSignal(k,id,m,n,Vec3.ZERO,Vec3.ZERO);
            return new BowSignal(k,id,m,n,new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),
                    new Vec3(b.readFloat(),b.readFloat(),b.readFloat()));
        }
    };
    void to(ServerPlayer p){
        if(p.connection!=null&&!p.isFakePlayer())PacketDistributor.sendToPlayer(p,this);
    }
    void nearby(ServerLevel level){
        PacketDistributor.sendToPlayersNear(level,null,at.x,at.y,at.z,64,this);
    }
    static void state(ServerPlayer p,int bits,int mode,int remaining){
        new BowSignal(STATE,bits,mode,remaining,Vec3.ZERO,Vec3.ZERO).to(p);
    }
    static void fx(ServerLevel level,int kind,int id,int mode,int n,Vec3 at,Vec3 direction){
        new BowSignal(kind,id,mode,n,at,direction).nearby(level);
    }
}
