package frostbases;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One small, short lived batch of visible drops. The only origin on the
 * wire is the first visible sample, never the hidden device or its owner.
 * The last flag is private to the player actually standing in white mist. */
public record MistPuffs(BlockPos base,int kind,int density,int[] points,boolean inside) implements CustomPacketPayload {
    public static final int SNOW=Still.SNOW, AMBER=Still.AMBER, FRAIL=Still.FRAIL, WHITE=Still.WHITE;
    public static final int PAPER=WHITE+1;
    static final int LIMIT=48;
    static final Type<MistPuffs> TYPE=new Type<>(FrostBases.key("puffs"));
    private static final StreamCodec<ByteBuf,MistPuffs> CODEC=new StreamCodec<>() {
        @Override public MistPuffs decode(ByteBuf b){
            var cell=BlockPos.of(b.readLong());
            int kind=b.readUnsignedByte(),density=b.readUnsignedByte(),count=b.readUnsignedByte();
            if(count>LIMIT || kind<Still.SNOW || kind>PAPER || kind==PAPER && count!=2 || density>5)throw new IllegalArgumentException("Invalid puff");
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
    public boolean suspended(){return density>=3;}
    public int detail(){return density%3;}
    private static boolean present(ServerPlayer p){
        return p.connection!=null && p.connection.isAcceptingMessages() && p.getCamera()==p;
    }
    private static void send(ServerPlayer p,int kind,int density,List<Vec3> samples,boolean inside){
        if(samples.isEmpty() && !inside)return;
        var base=samples.isEmpty()?BlockPos.ZERO:BlockPos.containing(samples.getFirst());
        int[] points=new int[samples.size()];
        for(int i=0;i<points.length;i++){
            var v=samples.get(i);
            points[i]=quantize(v.x-base.getX()) | quantize(v.y-base.getY())<<10 | quantize(v.z-base.getZ())<<20;
        }
        PacketDistributor.sendToPlayer(p,new MistPuffs(base,kind,density,points,inside));
    }
    static void paper(Station f,Vec3 start,Vec3 drift){
        var points=List.of(start,start.add(drift));
        for(var p:f.level().players()){
            var eye=p.getEyePosition();
            if(present(p) && eye.distanceToSqr(start)<=28*28 && EffectSight.clear(p,eye,start))
                send(p,PAPER,Rules.PARTICLES.get(),points,false);
        }
    }
    static void emit(Station f,int kind,List<Vec3> samples,Set<UUID> eyes){
        if(samples.isEmpty() && eyes.isEmpty())return;
        var visible=new ArrayList<Vec3>();
        for(var p:f.level().players()){
            if(!present(p))continue;
            var eye=p.getEyePosition();
            visible.clear();
            for(var point:samples){
                if(eye.distanceToSqr(point)<=28*28 && EffectSight.clear(p,eye,point))visible.add(point);
                if(visible.size()==LIMIT)break;
            }
            send(p,kind,Rules.PARTICLES.get(),visible,eyes.contains(p.getUUID()));
        }
    }
    // A group occupies one 4x4x4 cell. Only actual visible samples leave
    // the server. An empty eye cue never identifies a concealed source.
    record Drops(int kind,List<Vec3> samples){
        Drops(int kind){this(kind,new ArrayList<>());}
    }
    static void settled(ServerPlayer p,Collection<Drops> groups,boolean eyes){
        if(!present(p))return;
        int density=3+Rules.PARTICLES.get();
        if(eyes)send(p,WHITE,density,List.of(),true);
        var eye=p.getEyePosition();
        var near=new ArrayList<Drops>();
        int count=0,max=0;
        for(var group:groups){
            if(eye.distanceToSqr(group.samples.getFirst())>35*35)continue;
            near.add(group);
            count+=group.samples.size();
            max=Math.max(max,group.samples.size());
        }
        if(near.isEmpty())return;
        // The client has a 112-sample budget. Walk one layer at a time
        // across the near groups so a full cell cannot starve the next
        // window. Limit occlusion work even inside a huge flooded bunker.
        if(count>112)near.sort(Comparator.comparingDouble(g->eye.distanceToSqr(g.samples.getFirst())));
        int tests=0,accepted=0;
        var byKind=new HashMap<Integer,List<Vec3>>();
        samples:for(int layer=0;layer<max;layer++)for(var g:near){
            if(layer>=g.samples.size())continue;
            var v=g.samples.get(layer);
            if(eye.distanceToSqr(v)>28*28)continue;
            if(++tests>224)break samples;
            if(!EffectSight.clear(p,eye,v))continue;
            var batch=byKind.computeIfAbsent(g.kind,k->new ArrayList<>());
            // Rebasing is required before a signed 10-bit offset could wrap.
            if(!batch.isEmpty() && (batch.size()==LIMIT || batch.getFirst().distanceToSqr(v)>30*30)){
                send(p,g.kind,density,batch,false);
                batch.clear();
            }
            batch.add(v);
            if(++accepted>=112)break samples;
        }
        byKind.forEach((kind,batch)->send(p,kind,density,batch,false));
    }
}
