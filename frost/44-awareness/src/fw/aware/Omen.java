package fw.aware;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server to client only. Positions are the endpoints of the visual, never a request to hit. */
record Omen(int actor,int target,int spell,int phase,int variant,int ticks,Vec3 a,Vec3 b) implements CustomPacketPayload {
 static final int WIND=0,RELEASE=1,CONTACT=2,AURA=3,DISSOLVE=4,LINK=5,COMBO=6,STOP=7,PASSIVE=8,INFO=9,
   FLY=10,PULSE=11,IMPRINT=12,COMMAND=13,FADE=14,RECALL=15,MARK=16,LAND=17;
 static final Type<Omen> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","spell"));
 public Type<Omen> type(){return TYPE;}
 static final StreamCodec<ByteBuf,Omen> CODEC=new StreamCodec<>(){
  public void encode(ByteBuf b,Omen m){
   b.writeInt(m.actor).writeInt(m.target).writeByte(m.spell).writeByte(m.phase).writeShort(m.variant).writeShort(m.ticks);
   b.writeDouble(m.a.x).writeDouble(m.a.y).writeDouble(m.a.z);
   b.writeFloat((float)(m.b.x-m.a.x)).writeFloat((float)(m.b.y-m.a.y)).writeFloat((float)(m.b.z-m.a.z));
  }
  public Omen decode(ByteBuf b){
   int actor=b.readInt(),target=b.readInt(),spell=b.readUnsignedByte(),phase=b.readUnsignedByte(),variant=b.readShort(),ticks=b.readUnsignedShort();
   Vec3 a=new Vec3(b.readDouble(),b.readDouble(),b.readDouble());
   return new Omen(actor,target,spell,phase,variant,ticks,a,a.add(b.readFloat(),b.readFloat(),b.readFloat()));
  }
 };
 static Vec3 middle(Entity e){return e.getBoundingBox().getCenter();}
 static void emit(ServerPlayer p,Entity target,int s,int kind,int v,int ticks,Vec3 a,Vec3 b){
  if(p.connection==null||p.isRemoved())return;
  var msg=new Omen(p.getId(),target==null?-1:target.getId(),s,kind,v,ticks,a,b);
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,msg);
 }
 static void local(ServerPlayer p,Entity x,int s,int phase,int v,int ticks,Vec3 at){
  if(p.connection!=null)PacketDistributor.sendToPlayer(p,new Omen(p.getId(),x==null?-1:x.getId(),s,phase,v,ticks,at,at));
 }
 static void impact(ServerPlayer p,Entity x,int s,int v){
  emit(p,x,s,CONTACT,v,14,middle(x),middle(p));
 }
 static void pulse(ServerPlayer p,int s,int v,Vec3 at){
  emit(p,null,s,PULSE,v,s==44?42:s==63||s==75?23:15,at,at.add(Steel.face(p)));
 }
 static void aura(ServerPlayer p,Entity x,int s,int variant,int ticks){
  emit(p,x,s,AURA,variant,ticks,middle(x),middle(p));
 }
 static void stop(ServerPlayer p,Entity x,int s){
  emit(p,x,s,DISSOLVE,0,5,p.position(),p.position());
 }
 static void passive(ServerPlayer p,int id){local(p,p,id,PASSIVE,0,id==46?9:15,middle(p));}
}
