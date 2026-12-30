package fw.aware;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A single contact or stance change, never a stream of per-particle packets.
 * The server chooses contact and direction. The client only draws the result. */
record Steel(int owner,int skill,int variant,Vec3 at,Vec3 facing) implements CustomPacketPayload {
 static final Type<Steel> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","steel"));
 public Type<Steel> type(){return TYPE;}
 static final StreamCodec<ByteBuf,Steel> CODEC=new StreamCodec<>(){
  public void encode(ByteBuf b,Steel f){
   b.writeInt(f.owner).writeByte(f.skill).writeShort(f.variant);
   b.writeDouble(f.at.x).writeDouble(f.at.y).writeDouble(f.at.z);
   b.writeFloat((float)f.facing.x).writeFloat((float)f.facing.y).writeFloat((float)f.facing.z);
  }
  public Steel decode(ByteBuf b){
   return new Steel(b.readInt(),b.readUnsignedByte(),b.readShort(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),
    new Vec3(b.readFloat(),b.readFloat(),b.readFloat()));
  }
 };
 static void show(ServerPlayer p,int skill,int variant,Vec3 at,Vec3 v){
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Steel(p.getId(),skill,variant,at,v));
 }
 static void local(ServerPlayer p,int skill,int variant){
  PacketDistributor.sendToPlayer(p,new Steel(p.getId(),skill,variant,p.position(),p.getLookAngle()));
 }
 static void impact(ServerPlayer p,LivingEntity x,int skill,int variant){
  Vec3 center=x.getBoundingBox().getCenter(),v=center.subtract(p.getEyePosition().add(0,-.36,0)).normalize();
  var at=center.subtract(v.scale(.47*Math.min(1.7,x.getBbWidth())));
  show(p,skill,variant,at,v);
 }
 static Vec3 face(ServerPlayer p){return Vec3.directionFromRotation(0,p.getYRot());}
 static Vec3 shield(ServerPlayer p){return p.getEyePosition().add(face(p).scale(.80)).add(0,-.31,0);}
}
