package fw.theatre;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import static fw.theatre.Theatre.*;

/** The only separate message is sent when a viewer enters/leaves a waiting room.
 * Combat uses unused bits in the existing FLAGS snapshot, never a new pose stream. */
final class StageCues {
 static final int NOTICE=256, MISSED=512, CUT_LOOK=1024, LEFT=2048, ANGRY=4096;
 private static final Set<Integer> seats=new HashSet<>();
 private record Seat(boolean watching) implements CustomPacketPayload {
  static final Type<Seat> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("frosttheatre","seat"));
  static final StreamCodec<RegistryFriendlyByteBuf,Seat> CODEC=StreamCodec.of(
   (b,s)->b.writeBoolean(s.watching()),b->new Seat(b.readBoolean()));
  public Type<Seat> type(){return ID;}
 }
 static void register(RegisterPayloadHandlersEvent e){
  e.registrar("1").playToClient(Seat.ID,Seat.CODEC,(message,context)->FrontRow.seat(message.watching()));
 }
 static void clear(){seats.clear();}
 static void refresh(boolean idle){
  if(!idle&&seats.isEmpty())return;
  for(ServerPlayer p:world.players()){
   double z=p.getZ()-ORIGIN.z,y=p.getY()-ORIGIN.y;
   boolean ready=idle&&p.isAlive()&&!p.isSpectator()&&z>9.25&&z<=16.5&&y>=-.25&&y<3.75
     &&Math.abs(p.getX()-ORIGIN.x)<4.5;
   if(ready?seats.add(p.getId()):seats.remove(p.getId())){
    PacketDistributor.sendToPlayer(p,new Seat(ready));
    if(TRACE)LOG.info("STRINGS SEAT player={} ready={}",p.getId(),ready);
   }
  }
  if(!seats.isEmpty())seats.removeIf(id->!(world.getEntity(id) instanceof ServerPlayer));
 }
}
