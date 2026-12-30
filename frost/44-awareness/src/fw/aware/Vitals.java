package fw.aware;
import java.util.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.network.codec.*;
import io.netty.buffer.ByteBuf;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Vitals {
 public record Values(int mana,int stamina,boolean runeSight) implements CustomPacketPayload{
  static final Type<Values> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","vitals"));
  public Type<Values> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Values> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,Values::mana,ByteBufCodecs.VAR_INT,Values::stamina,ByteBufCodecs.BOOL,Values::runeSight,Values::new);
 }
 static final Map<ServerPlayer,Values> sent=new WeakHashMap<>();
 public static int mana(ServerPlayer p){var d=p.getPersistentData();return d.contains("fwMana")?Math.clamp(d.getInt("fwMana"),0,100):100;}
 public static void setMana(ServerPlayer p,int n){
  int old=mana(p);var d=p.getPersistentData();long until=d.getLong("fwMute");
  if(n>old&&until>p.level().getGameTime()){
   // Carry half points between single-point ticks, only within the same debuff.
   int credit=n-old+(d.getLong("fwHalfUntil")==until&&d.getBoolean("fwHalfMana")?1:0);
   d.putBoolean("fwHalfMana",(credit&1)!=0);d.putLong("fwHalfUntil",until);n=old+credit/2;
  }
  if(until<=p.level().getGameTime()||n>=100){d.remove("fwHalfMana");d.remove("fwHalfUntil");}
  d.putInt("fwMana",Math.clamp(n,0,100));
 }
 @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p)||p.connection==null||p instanceof net.neoforged.neoforge.common.util.FakePlayer)return;
  var v=new Values(mana(p),Smoke.energy(p,p.level().getGameTime()),northatlas.AtlasPoints.canUse(p)&&Codex.rank(p,72)>0);
  if(!v.equals(sent.get(p))){PacketDistributor.sendToPlayer(p,v);sent.put(p,v);}
 }
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostmana").requires(s->s.hasPermission(2)).then(argument("amount",integer(0,100)).executes(c->{
   setMana(c.getSource().getPlayerOrException(),getInteger(c,"amount"));return 1;
  })));
 }
}
