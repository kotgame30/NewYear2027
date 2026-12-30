package fw.aware;
import java.util.*;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public class Smoke {
 record Bank(ServerLevel level,Vec3 center,long start,int duration){}
 static final Map<UUID,Bank> banks=new HashMap<>();
 record Puff(Vec3 center,int age,int duration) implements CustomPacketPayload{
  static final Type<Puff> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","smoke"));
  public Type<Puff> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Puff> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Puff p){b.writeDouble(p.center.x).writeDouble(p.center.y).writeDouble(p.center.z).writeInt(p.age).writeInt(p.duration);}
   public Puff decode(ByteBuf b){return new Puff(new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readInt(),b.readInt());}
  };
 }
 @SubscribeEvent public static void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostsmoke").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");
   p.removeTag("fw_smoke1");p.removeTag("fw_smoke2");
   if(r>0)p.addTag("fw_smoke"+r);
   p.displayClientMessage(Component.literal("Дымовая завеса · "+r),false);return 1;
  })));
 }
 static int energy(ServerPlayer p,long t){var d=p.getPersistentData();return d.contains("fwSmokeEnergy")?(int)Math.min(100,d.getInt("fwSmokeEnergy")+Math.max(0,t-d.getLong("fwSmokeAt"))/10):100;}
 static final int COST=20, COOLDOWN=500;
 // Only Loadout.Request dispatches this ability, after validating the learned slot.
 static boolean cast(ServerPlayer p){
  if(!p.isAlive()||p.isSpectator())return false;
  int r=Stealth.rank(p,84);
  var d=p.getPersistentData();long t=p.level().getGameTime(),left=d.getLong("fwSmokeUntil")-t;
  int energy=energy(p,t);
  String fail=r==0?"Навык не изучен":left>0?"Дымовая завеса · "+((left+19)/20)+" с":energy<COST?"Не хватает выносливости":null;
  if(fail!=null){p.displayClientMessage(Component.literal(fail),true);return false;}
  Cloak.stop(p);
  Melee.state(p).clockChanged=true;
  d.putLong("fwSmokeUntil",t+COOLDOWN);
  d.putInt("fwSmokeEnergy",energy-COST);
  d.putLong("fwSmokeAt",t);
  var b=new Bank(p.serverLevel(),p.position().add(0,1.15,0),t,40+20*r);banks.put(p.getUUID(),b);
  sync(b,0);
  p.level().playSound(null,p.blockPosition(),SoundEvents.FIRE_EXTINGUISH,SoundSource.PLAYERS,.65f,.73f);
  p.level().playSound(null,p.blockPosition(),SoundEvents.WOOL_BREAK,SoundSource.PLAYERS,.7f,.6f);
  return true;
 }
 static void sync(Bank b,int age){PacketDistributor.sendToPlayersNear(b.level,null,b.center.x,b.center.y,b.center.z,80,new Puff(b.center,age,b.duration));}
 @SubscribeEvent public static void tick(ServerTickEvent.Post e){
  banks.values().removeIf(b->{int a=(int)(b.level.getGameTime()-b.start);if(a>=b.duration)return true;if(a>0&&a%10==0)sync(b,a);return false;});
 }
 @SubscribeEvent public static void stop(ServerStoppedEvent e){banks.clear();}
 static boolean blocked(Entity m,Entity p){
  if(banks.isEmpty()||m.level()!=p.level())return false;
  return blocked(m.level(),m.getEyePosition(),p.getEyePosition());
 }
 static boolean blocked(net.minecraft.world.level.Level level,Vec3 a,Vec3 end){
  Vec3 v=end.subtract(a);
  double inv=1/Math.max(.0001,v.lengthSqr());
  for(var b:banks.values())if(level==b.level&&b.level.getGameTime()-b.start<b.duration){
   double dx=b.center.x-a.x,dy=b.center.y-a.y,dz=b.center.z-a.z;
   double f=Math.clamp((dx*v.x+dy*v.y+dz*v.z)*inv,0,1);
   dx-=f*v.x;dy-=f*v.y;dz-=f*v.z;
   if(dx*dx+dy*dy+dz*dz<9)return true;
  }
  return false;
 }
}
