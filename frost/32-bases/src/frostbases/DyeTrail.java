package frostbases;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A public splotch on one visible surface. No subject, home, handle or owner
 * in the packet. Only the server keeps the wet-sole timer, never in NBT. */
public record DyeTrail(BlockPos cell,int x,int y,int z,int bearing,int swatch,int life) implements CustomPacketPayload {
    private static final Type<DyeTrail> TYPE=new Type<>(FrostBases.key("sole"));
    private static final StreamCodec<ByteBuf,DyeTrail> CODEC=new StreamCodec<>(){
        public DyeTrail decode(ByteBuf b){
            return new DyeTrail(BlockPos.of(b.readLong()),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),
                    b.readByte(),b.readUnsignedByte()&15,Math.min(6000,b.readUnsignedShort()));
        }
        public void encode(ByteBuf b,DyeTrail v){
            b.writeLong(v.cell.asLong()).writeByte(v.x).writeByte(v.y).writeByte(v.z).writeByte(v.bearing).writeByte(v.swatch).writeShort(v.life);
        }
    };
    public Type<DyeTrail> type(){return TYPE;}
    // Rounding .999 to the byte 255 must not move a print onto the
    // other side of a slab or into an adjacent, possibly unloaded chunk.
    private static double offset(int n){return Math.min(n,254.5)/255.;}
    public Vec3 position(){return Vec3.atLowerCornerOf(cell).add(offset(x),offset(y),offset(z));}
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("b16_1").playToClient(TYPE,CODEC,(value,ctx)->ctx.enqueueWork(()->frostbases.client.SoleInk.add(value)));
    }
    private static final Map<ServerLevel,DyeTrail.Room> AREAS=new WeakHashMap<>();
    static Wet impression(ServerPlayer p){
        var m=AREAS.get(p.serverLevel());
        return m==null?null:m.soles.get(p);
    }
    static final class Wet {
        boolean cleaned;
        final long expires;
        final int dye;
        Vec3 last,takeoff;
        int left=Rules.INK_STEPS.get();
        final EquipmentSeries series;
        int laid;
        long nextStep;
        Wet(ServerPlayer p,int dye,EquipmentSeries series){
            this.series=series;last=p.position();this.dye=dye;
            expires=p.level().getGameTime()+20L*Rules.INK_WET.get();
            nextStep=p.level().getGameTime()+6;
        }
    }
    private record Drop(BlockPos cell,Vec3 at,int bearing,int dye,long until,Set<ServerPlayer> seen){}
    private static final class Room {
        final WeakHashMap<ServerPlayer,Wet> soles=new WeakHashMap<>();
        final Deque<Drop> dots=new ArrayDeque<>();
    }
    private static boolean washed(ServerPlayer p){
        if(p.isInWaterOrBubble())return true;
        var pos=p.blockPosition();
        return p.level().hasChunkAt(pos) && p.level().getBlockState(pos).getBlock() instanceof FloodWater;
    }
    // A client discards footprints on a world change. On return an
    // existing ServerPlayer can see an unexpired print again, but only
    // after a fresh distance, visibility and surface check in that world.
    static void left(ServerPlayer p){
        for(var room:AREAS.values()){
            room.soles.remove(p);
            for(var d:room.dots)d.seen.remove(p);
        }
    }
    static void newAttempt(ServerPlayer p){
        var room=AREAS.get(p.serverLevel());
        if(room!=null)room.soles.remove(p);
    }
    static boolean canMark(ServerPlayer p){
        return !p.isRemoved() && p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isPassenger() && !washed(p);
    }
    static boolean mark(ServerPlayer p,int dye,EquipmentSeries series){
        if(!canMark(p))return false;
        AREAS.computeIfAbsent(p.serverLevel(),k->new Room()).soles.put(p,new Wet(p,dye,series));
        return true;
    }
    static void splash(ServerLevel w,Vec3 from,Vec3 point,int dye,boolean hit){
        var dust=new DustParticleOptions(Vec3.fromRGB24(DyeColor.byId(dye).getTextureDiffuseColor()).toVector3f(),.72f);
        int pieces=Math.max(2,(int)(from.distanceTo(point)*7));
        for(var viewer:w.players()){
            if(viewer.getEyePosition().distanceToSqr(point)>13*13 || !visible(w,viewer,point))continue;
            for(int i=1;i<=pieces;i++){
                var a=from.lerp(point,i/(double)pieces);
                if(visible(w,viewer,a))w.sendParticles(viewer,dust,false,a.x,a.y,a.z,1,.014,.025,.014,.006);
            }
            if(hit)w.sendParticles(viewer,dust,false,point.x,point.y,point.z,12,.062,.105,.062,.15);
        }
    }
    private static boolean visible(ServerLevel w,ServerPlayer p,Vec3 at){
        var eye=p.getEyePosition();
        if(eye.distanceToSqr(at)>13*13)return false;
        int ax=net.minecraft.util.Mth.floor(at.x)>>4,az=net.minecraft.util.Mth.floor(at.z)>>4;
        for(int x=Math.min(ax,p.getBlockX()>>4);x<=Math.max(ax,p.getBlockX()>>4);x++)
            for(int z=Math.min(az,p.getBlockZ()>>4);z<=Math.max(az,p.getBlockZ()>>4);z++)
                if(!w.hasChunk(x,z))return false;
        var hit=w.clip(new ClipContext(eye,at,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS || hit.getLocation().distanceToSqr(at)<.0008;
    }
    private static int fraction(double x){return Math.clamp((int)Math.round((x-Math.floor(x))*255),0,255);}
    private static void place(ServerLevel w,Room room,ServerPlayer p,Wet wet,Vec3 travel){
        var d=travel.multiply(1,0,1).normalize();
        var foot=p.position().add(new Vec3(d.z,0,-d.x).scale((wet.left&1)!=0?.108:-.108));
        if(!w.hasChunkAt(BlockPos.containing(foot)))return;
        var hit=w.clip(new ClipContext(foot.add(0,.055,0),foot.add(0,-.14,0),ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY,CollisionContext.empty()));
        if(hit.getType()!=HitResult.Type.BLOCK || hit.getDirection()!=Direction.UP ||
                !w.getFluidState(hit.getBlockPos()).isEmpty())return;
        if(room.dots.size()>=384)room.dots.removeFirst();
        var at=hit.getLocation().add(0,.008,0);
        room.dots.addLast(new Drop(BlockPos.containing(at),at,(int)Math.round(Math.atan2(d.x,d.z)*128/Math.PI),
                wet.dye,w.getGameTime()+20L*Rules.INK_LIFE.get(),Collections.newSetFromMap(new WeakHashMap<>())));
        // A few sticky peels underfoot, never a beacon. Crouching
        // silences the boot, but still transfers wet pigment to the floor.
        if(wet.laid<7 && !p.isShiftKeyDown() && w.getGameTime()>=wet.nextStep){
            wet.nextStep=w.getGameTime()+10;
            w.playSound(null,foot.x,foot.y,foot.z,DeviceSound.event(wet.series,EquipmentSeries.Signal.INK_STEP),
                net.minecraft.sounds.SoundSource.PLAYERS,.38f,(wet.left&1)!=0?.94f:1.04f);
        }
        wet.laid++;wet.left--;
    }
    static void step(ServerLevel w){
        Room room=AREAS.get(w);
        if(room==null)return;
        long now=w.getGameTime();
        room.soles.entrySet().removeIf(entry->{
            var p=entry.getKey();var wet=entry.getValue();
            if(p==null || p.level()!=w || now>=wet.expires)return true;
            if(!canMark(p)){
                wet.cleaned=washed(p);
                return true;
            }
            Vec3 delta=p.position().subtract(wet.last);
            if(delta.lengthSqr()>9)return true;
            if(p.isSwimming() || p.isFallFlying() || p.onClimbable()){
                wet.takeoff=null;wet.last=p.position();return false;
            }
            if(!p.onGround()){
                if(wet.takeoff==null)wet.takeoff=wet.last;
                wet.last=p.position();return false;
            }
            // A running jump can touch the floor for just one tick. Test
            // the stride from takeoff and put pigment only on the landing.
            if(wet.takeoff!=null){
                delta=p.position().subtract(wet.takeoff);wet.takeoff=null;
            }
            if(delta.horizontalDistanceSqr()>=.50){
                place(w,room,p,wet,delta);
                wet.last=p.position();
            }
            return wet.left==0;
        });
        room.dots.removeIf(d->{
            var at=d.at;var pos=d.cell;
            if(now>=d.until || !w.hasChunkAt(pos) || !w.getFluidState(pos).isEmpty())return true;
            // Stagger ageing and visibility checks. Old marks stay local to
            // the surface and never send a player's identity or route.
            if(((d.until-now)&7)!=0)return false;
            var leg=w.clip(new ClipContext(at.add(0,.023,0),at.add(0,-.042,0),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()));
            if(leg.getType()!=HitResult.Type.BLOCK || leg.getDirection()!=Direction.UP)return true;
            for(var viewer:w.players()){
                double distance=viewer.position().distanceToSqr(at);
                if(viewer.isRemoved() || distance>19*19){
                    if(!d.seen.isEmpty())d.seen.remove(viewer);
                    continue;
                }
                if(d.seen.contains(viewer) || !visible(w,viewer,at))continue;
                PacketDistributor.sendToPlayer(viewer,new DyeTrail(pos,fraction(at.x),fraction(at.y),fraction(at.z),
                        d.bearing,d.dye,(int)(d.until-now)));
                d.seen.add(viewer);
            }
            return false;
        });
        if(room.soles.isEmpty() && room.dots.isEmpty())AREAS.remove(w);
    }
    static void clear(ServerLevel w){AREAS.remove(w);}
}
