package fw.aware;
import java.util.*;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Cloak {
 static final Map<ServerPlayer,Long> active=new WeakHashMap<>();
 record Veil(int id,int ticks,int depth) implements CustomPacketPayload{
  Veil(int id,int ticks){this(id,ticks,0);}
  static final Type<Veil> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","veil"));
  public Type<Veil> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Veil> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Veil v){b.writeInt(v.id);b.writeInt(v.ticks);b.writeByte(v.depth);}
   public Veil decode(ByteBuf b){return new Veil(b.readInt(),b.readInt(),b.readUnsignedByte());}
  };
 }
 record Break() implements CustomPacketPayload{
  static final Type<Break> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","break"));
  public Type<Break> type(){return TYPE;}
 }
 record Cast() implements CustomPacketPayload{
  static final Type<Cast> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","cast"));
  public Type<Cast> type(){return TYPE;}
 }
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostcloak")
   .then(literal("cast").executes(c->{return Stealth.quick(c.getSource().getPlayerOrException(),83,0,0)?1:0;}))
   .then(argument("rank",integer(0,2)).requires(s->s.hasPermission(2)).executes(c->{
    var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");
    stop(p);p.removeTag("fw_cloak1");p.removeTag("fw_cloak2");if(r>0)p.addTag("fw_cloak"+r);
    msg(p,"Маскировка · "+r);return 1;
   })));
 }
 static void msg(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);}
 static boolean heavy(ServerPlayer p){
  for(var s:p.getArmorSlots())if(s.getItem() instanceof ArmorItem a){
   var mat=a.getMaterial();
   if(mat.equals(ArmorMaterials.IRON)||mat.equals(ArmorMaterials.DIAMOND)||mat.equals(ArmorMaterials.NETHERITE))return true;
  }
  return false;
 }
 // The elixir and the learned skill share one cooldown. Its original length survives
 // rank changes, swaps and respawns, just like its end time.
 static void cooldown(ServerPlayer p,long now,int duration){
  var d=p.getPersistentData();d.putInt("fwVeilSpan",duration);
  d.putLong("fwVeilUntil",now+duration);Melee.state(p).clockChanged=true;
 }
 static int span(ServerPlayer p,long left){
  int value=p.getPersistentData().getInt("fwVeilSpan");
  return left>1200||value==1500||value!=1200&&Stealth.rank(p,83)!=2?1500:1200;
 }
 static void cast(ServerPlayer p){
  if(!p.isAlive()||p.isSpectator()||p.isRemoved())return;
  int r=Stealth.rank(p,83);
  var d=p.getPersistentData();long now=p.level().getGameTime(),left=d.getLong("fwVeilUntil")-now;
  int energy=Smoke.energy(p,now);
  String fail=r==0?"Навык не изучен":left>0?"Маскировка · "+((left+19)/20)+" с":heavy(p)?"Снимите тяжёлую броню":energy<28?"Не хватает выносливости":null;
  if(fail!=null){msg(p,fail);return;}
  int time=Shade.merge(p,r==1?120:180);
  cooldown(p,now,r==1?1500:1200);d.putInt("fwSmokeEnergy",energy-28);d.putLong("fwSmokeAt",now);
  active.put(p,now+time);signal(p,time);
  msg(p,"Маскировка · "+time/20+" с");
 }
 static void signal(ServerPlayer p,int ticks){
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Veil(p.getId(),ticks,Shade.depth(p)));
  p.level().playSound(null,p.blockPosition(),SoundEvents.ILLUSIONER_MIRROR_MOVE,SoundSource.PLAYERS,.34f,ticks>0?1.32f:.82f);
 }
 static void stop(ServerPlayer p){if(active.remove(p)!=null){signal(p,0);Shade.stop(p);}}
 @SubscribeEvent public static void track(PlayerEvent.StartTracking e){
  if(e.getEntity() instanceof ServerPlayer viewer&&e.getTarget() instanceof ServerPlayer p&&active.containsKey(p))
   PacketDistributor.sendToPlayer(viewer,new Veil(p.getId(),(int)Math.max(0,active.get(p)-p.level().getGameTime()),Shade.depth(p)));
 }
 @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
  if(e.getEntity() instanceof ServerPlayer p&&active.containsKey(p)&&
   (p.level().getGameTime()>=active.get(p)||!p.isAlive()||p.isSpectator()||p.isCreative()||heavy(p)&&Shade.depth(p)!=2))stop(p);
 }
 @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)active.remove(p);}
 @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)stop(p);}
 @SubscribeEvent public static void attack(AttackEntityEvent e){if(e.getEntity() instanceof ServerPlayer p)stop(p);}
 @SubscribeEvent public static void shot(EntityJoinLevelEvent e){if(e.getEntity() instanceof Projectile a&&a.getOwner() instanceof ServerPlayer p)stop(p);}
 @SubscribeEvent public static void damage(LivingDamageEvent.Post e){
  if(e.getNewDamage()<=0)return;
  if(e.getEntity() instanceof ServerPlayer p)stop(p);
  if(e.getSource().getEntity() instanceof ServerPlayer p)stop(p);
 }
}
