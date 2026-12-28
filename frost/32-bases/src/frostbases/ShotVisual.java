package frostbases;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Transient presentation of an already resolved flight. No owner, target,
 * future destination, damage, world ticket or client-to-server operation.
 * A moving projectile sends only this tick's swept interval. For a point
 * effect delta is a unit orientation, never an address to aim at.
 */
public record ShotVisual(Form form,End end,EquipmentSeries series,int lane,int detail,Vec3 at,Vec3 delta)
        implements CustomPacketPayload {
    public enum Form {
        DART, PAIR, ICE, RAIL, SIGHT, GALE, FLAME,
        MUZZLE, LATCH, BLANK, VENT, CAUTION;
        public boolean point(){return ordinal()>=MUZZLE.ordinal();}
        public boolean flight(){return this==DART || this==PAIR || this==ICE;}
    }
    public enum End { AIR, STOP, CONTACT, GUARD, STEAM, FADE }
    private static final Form[] FORMS=Form.values();
    private static final End[] ENDS=End.values();
    private static final EquipmentSeries[] SERIES=EquipmentSeries.values();
    static final Type<ShotVisual> ID=new Type<>(FrostBases.key("shot_visual"));
    // The integer cell keeps the same precision near the world border.
    // 23 bytes per interval, without a sound key or a particle per sample.
    private static final StreamCodec<ByteBuf,ShotVisual> CODEC=new StreamCodec<>(){
        public void encode(ByteBuf b,ShotVisual v){
            var cell=BlockPos.containing(v.at);
            b.writeByte(v.form.ordinal()<<4 | v.end.ordinal())
             .writeByte(v.series.ordinal()<<4 | v.detail).writeByte(v.lane)
             .writeLong(cell.asLong());
            vector(b,v.at.subtract(Vec3.atLowerCornerOf(cell)),8192);
            vector(b,v.delta,1024);
        }
        public ShotVisual decode(ByteBuf b){
            int a=b.readUnsignedByte(),c=b.readUnsignedByte(),track=b.readByte();
            if((a>>4)>=FORMS.length || (a&15)>=ENDS.length || (c>>4)>=SERIES.length ||
                (c&15)>2 || track< -4 || track>4)throw new IllegalArgumentException("Invalid shot appearance");
            var cell=BlockPos.of(b.readLong());
            var from=vector(b,8192);
            var delta=vector(b,1024);
            var form=FORMS[a>>4];
            double range=form.point()?1.01:form.flight()?2.1:form==Form.RAIL || form==Form.SIGHT?29:13;
            if(from.x<0 || from.y<0 || from.z<0 || from.x>1 || from.y>1 || from.z>1 ||
                delta.lengthSqr()>range*range)throw new IllegalArgumentException("Invalid shot span");
            return new ShotVisual(form,ENDS[a&15],SERIES[c>>4],track,c&15,Vec3.atLowerCornerOf(cell).add(from),delta);
        }
        private void vector(ByteBuf b,Vec3 v,double scale){
            b.writeShort((int)Math.round(v.x*scale)).writeShort((int)Math.round(v.y*scale))
                .writeShort((int)Math.round(v.z*scale));
        }
        private Vec3 vector(ByteBuf b,double scale){
            return new Vec3(b.readShort()/scale,b.readShort()/scale,b.readShort()/scale);
        }
    };
    @Override public Type<ShotVisual> type(){return ID;}
    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("b20_1").optional().playToClient(ID,CODEC,(picture,ctx)->
            ctx.enqueueWork(()->frostbases.client.ShotRenderer.receive(picture)));
    }
    static void flash(Station f,Form style,Vec3 at,Vec3 direction,int lane){
        new ShotVisual(style,End.AIR,f.n.series(),lane,Rules.PARTICLES.get(),at,direction.normalize()).show(f);
    }
    static void sweep(Station f,Form style,Vec3 a,Vec3 b,End tip,int lane){
        new ShotVisual(style,tip,f.n.series(),lane,Rules.PARTICLES.get(),a,b.subtract(a)).show(f);
    }
    static void caution(Station f,ServerPlayer p,Vec3 at,Vec3 axis,boolean fixed){
        // Personal warning already addressed to this player by the lock.
        // Do not turn it into a public indication of the player's position.
        new ShotVisual(Form.CAUTION,End.AIR,f.n.series(),fixed?1:0,Rules.PARTICLES.get(),at,axis.normalize()).send(p);
    }
    private void send(ServerPlayer p){
        if(p.connection.hasChannel(ID)){
            PacketDistributor.sendToPlayer(p,this);
            return;
        }
        // A previous client still needs a danger cue. Never layer these
        // compatibility particles over the new renderer.
        var effect=switch(form){
            case ICE,GALE->ParticleTypes.SNOWFLAKE;
            case FLAME->ParticleTypes.FLAME;
            case VENT,BLANK->ParticleTypes.POOF;
            default->ParticleTypes.ELECTRIC_SPARK;
        };
        int n=form.point()?1:Math.max(1,(int)Math.ceil(delta.length()/1.2));
        for(int i=1;i<=n;i++){
            var v=form.point()?at:at.add(delta.scale((double)i/n));
            p.serverLevel().sendParticles(p,effect,false,v.x,v.y,v.z,form.point()?5:2,.036,.036,.036,.008);
        }
    }
    private static boolean visible(Station f,ServerPlayer p,Vec3 eye,Vec3 point){
        if(eye.distanceToSqr(point)>32*32)return false;
        // A visitor behind glass can watch the range. A visitor behind
        // masonry or smoke must not receive the hidden muzzle or endpoint.
        var grid=f.n.grid;
        if(grid!=null && (!grid.clouds.isEmpty() || grid.air.haze())){
            int n=(int)Math.ceil(eye.distanceTo(point)*1.6);
            for(int i=1;i<=n;i++)if(grid.veil(BlockPos.containing(eye.lerp(point,(double)i/n))))return false;
        }
        return EffectSight.clear(p,eye,point);
    }
    private void show(Station f){
        for(var p:f.level().players()){
            if(p.connection==null || !p.connection.isAcceptingMessages() || p.getCamera()!=p)continue;
            var eye=p.getEyePosition();
            if(form.point()){
                if(visible(f,p,eye,at))send(p);
                continue;
            }
            double len=delta.length();
            if(eye.distanceToSqr(at)>(32+len)*(32+len))continue;
            int samples=Math.max(2,(int)Math.ceil(len/1.65));
            int first=-1;
            // Snip the obscured part instead of broadcasting the launch
            // coordinates to everyone near the other end of the range.
            for(int i=0;i<=samples+1;i++){
                if(i<=samples && visible(f,p,eye,at.add(delta.scale((double)i/samples)))){
                    if(first<0)first=i;
                }else if(first>=0){
                    int last=i-1;
                    if(first==0 && last==samples)send(p);
                    else if(last>first){
                        var begin=at.add(delta.scale((double)first/samples));
                        var part=delta.scale((double)(last-first)/samples);
                        new ShotVisual(form,last==samples?end:End.FADE,series,lane,detail,begin,part).send(p);
                    }
                    first=-1;
                }
            }
        }
    }
}
