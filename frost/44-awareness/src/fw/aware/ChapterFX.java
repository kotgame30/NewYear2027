package fw.aware;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** One cue per action. Clients integrate arcs, age, folds, sparks and trails at render time. */
record ChapterFX(int skill,int phase,int actor,int target,int duration,int value,Vec3 from,Vec3 to) implements CustomPacketPayload {
    static final int CAST=1,HIT=2,LINK=3,CIRCLE=4,GUARD=5,BUILD=6,BREAK=7,END=8,STEP=9,SWING=10,
        AURA=11,HINT=12,SIGHT=13,TRACK=14,STANCE=15,GAUGE=16,SWAP=17,LIGHT=18,CUT=19,PLACE=20,
        THREAT=21,INPUT=22,SCOPE=23,MARKER=24,RIBBON=25,CAMP=26,WEAPON=27,SKY=28,STATUS=29;
    static final Type<ChapterFX> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","volume"));
    @Override public Type<ChapterFX> type(){return TYPE;}
    static final StreamCodec<ByteBuf,ChapterFX> CODEC=new StreamCodec<>(){
        public void encode(ByteBuf b,ChapterFX f){
            b.writeShort(f.skill).writeByte(f.phase).writeInt(f.actor).writeInt(f.target).writeShort(f.duration).writeInt(f.value);
            b.writeDouble(f.from.x).writeDouble(f.from.y).writeDouble(f.from.z);
            b.writeFloat((float)(f.to.x-f.from.x)).writeFloat((float)(f.to.y-f.from.y)).writeFloat((float)(f.to.z-f.from.z));
        }
        public ChapterFX decode(ByteBuf b){
            int id=b.readUnsignedShort(),k=b.readUnsignedByte(),p=b.readInt(),v=b.readInt(),ticks=b.readUnsignedShort(),n=b.readInt();
            var a=new Vec3(b.readDouble(),b.readDouble(),b.readDouble());
            return new ChapterFX(id,k,p,v,ticks,n,a,a.add(b.readFloat(),b.readFloat(),b.readFloat()));
        }
    };
    void owner(ServerPlayer p){if(p.connection!=null&&!p.isFakePlayer())PacketDistributor.sendToPlayer(p,this);}
    static void send(ServerPlayer p,int id,int phase,Entity target,int ticks,int n,Vec3 a,Vec3 b){
        var cue=new ChapterFX(id,phase,p.getId(),target==null?-1:target.getId(),ticks,n,a,b);
        PacketDistributor.sendToPlayersNear(p.serverLevel(),null,a.x,a.y,a.z,phase==LIGHT?96:48,cue);
    }
    static void hit(ServerPlayer p,int id,Entity x){
        send(p,id,HIT,x,13,0,p.getEyePosition(),x.getBoundingBox().getCenter());
    }
    static void at(ServerPlayer p,int id,int phase,Vec3 at,int ticks,int n){
        send(p,id,phase,null,ticks,n,at,at.add(p.getLookAngle()));
    }
    static void local(ServerPlayer p,int id,int phase,int ticks,int n){
        new ChapterFX(id,phase,p.getId(),-1,ticks,n,p.position(),p.getEyePosition()).owner(p);
    }
    static void mark(ServerPlayer p,int id,int phase,Entity x,int ticks,int n,Vec3 a,Vec3 b){
        new ChapterFX(id,phase,p.getId(),x==null?-1:x.getId(),ticks,n,a,b).owner(p);
    }
}
