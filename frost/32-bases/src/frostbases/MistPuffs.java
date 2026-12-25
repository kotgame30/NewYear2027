package frostbases;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One small, short lived batch of visible drops. The only origin on the
 * wire is the first visible sample, never the hidden device or its owner.
 * The last flag is private to the player actually standing in white mist. */
public record MistPuffs(BlockPos base,int kind,int density,int[] points,boolean inside) implements CustomPacketPayload {
    public static final int SNOW=Still.SNOW, AMBER=Still.AMBER, FRAIL=Still.FRAIL, WHITE=Still.WHITE;
    static final int LIMIT=48;
    static final Type<MistPuffs> TYPE=new Type<>(FrostBases.key("puffs"));
    private static final StreamCodec<ByteBuf,MistPuffs> CODEC=new StreamCodec<>() {
        @Override public MistPuffs decode(ByteBuf b){
            var cell=BlockPos.of(b.readLong());
            int kind=b.readUnsignedByte(),density=b.readUnsignedByte(),count=b.readUnsignedByte();
            if(count>LIMIT || kind<Still.SNOW || kind>Still.WHITE || density>2)throw new IllegalArgumentException("Invalid puff");
            int[] p=new int[count];
            for(int i=0;i<count;i++)p[i]=b.readInt();
            return new MistPuffs(cell,kind,density,p,b.readBoolean());
        }
        @Override public void encode(ByteBuf b,MistPuffs value){
            b.writeLong(value.base.asLong()).writeByte(value.kind).writeByte(value.density).writeByte(value.points.length);
            for(int packed:value.points)b.writeInt(packed);
            b.writeBoolean(value.inside);
        }
    };
    @Override public Type<MistPuffs> type(){return TYPE;}
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(TYPE,CODEC,(value,ctx)->
            ctx.enqueueWork(()->frostbases.client.Vapour.puff(value)));
    }
    private static int quantize(double delta){return ((int)Math.round(delta*16))&1023;}
    public Vec3 unpack(int v){
        return new Vec3(base.getX()+(v<<22>>22)/16.,base.getY()+(v<<12>>22)/16.,base.getZ()+(v<<2>>22)/16.);
    }
    static void emit(Station f,int kind,List<Vec3> samples,Set<UUID> eyes){
        if(samples.isEmpty() && eyes.isEmpty())return;
        // A completely clipped cloud can still include the observer's eyes.
        // Do not substitute the behind-wall emitter as an empty batch's address.
        var base=samples.isEmpty()?BlockPos.ZERO:BlockPos.containing(samples.getFirst());
        int[] points=new int[Math.min(LIMIT,samples.size())];
        for(int i=0;i<points.length;i++){
            var v=samples.get(i);
            points[i]=quantize(v.x-base.getX()) | quantize(v.y-base.getY())<<10 | quantize(v.z-base.getZ())<<20;
        }
        int density=Rules.PARTICLES.get();
        var outside=new MistPuffs(base,kind,density,points,false);
        var inside=new MistPuffs(base,kind,density,points,true);
        for(var p:f.level().players()){
            boolean in=eyes.contains(p.getUUID());
            if(!in && (points.length==0 || p.distanceToSqr(f.at.getCenter())>28*28))continue;
            PacketDistributor.sendToPlayer(p,in?inside:outside);
        }
    }
}
