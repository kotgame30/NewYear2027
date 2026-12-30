package fw.aware;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Mark {
 record Request() implements CustomPacketPayload{
  static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","mark"));
  public Type<Request> type(){return TYPE;}
 }
 static int rank(ServerPlayer p){return Stealth.rank(p,88);}
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostmark").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");
   p.removeTag("fw_mark1");p.removeTag("fw_mark2");if(r>0)p.addTag("fw_mark"+r);
   PacketDistributor.sendToPlayer(p,new Shadow.Fx(0,8,0));
   Cloak.msg(p,"Теневая метка · "+r);return 1;
  })));
 }
 static void cast(ServerPlayer p){
  if(!p.isAlive()||p.isRemoved()||p.isSpectator())return;
  int r=rank(p);long now=p.level().getGameTime();var d=p.getPersistentData();
  long left=d.getLong("fwMarkUntil")-now;
  if(r==0||left>0){Cloak.msg(p,r==0?"Навык не изучен":"Теневая метка · "+((left+19)/20)+" с");return;}
  var a=p.getEyePosition();var v=p.getLookAngle().scale(20);
  var wall=p.level().clip(new ClipContext(a,a.add(v),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
  var hit=ProjectileUtil.getEntityHitResult(p.level(),p,a,wall.getLocation(),p.getBoundingBox().expandTowards(v).inflate(1),
   x->x!=p&&x instanceof LivingEntity&&x.isPickable()&&!x.isSpectator(),0f);
  if(hit==null||!(hit.getEntity() instanceof LivingEntity t)||!(t instanceof Mob||t instanceof ServerPlayer)
   ||!Stealth.visible(p,t)){
   Cloak.msg(p,"Наведитесь на видимого противника");return;
  }
  int seconds=r==2?8:5;
  Melee.state(p).clockChanged=true;d.putLong("fwMarkUntil",now+900);
  PacketDistributor.sendToPlayer(p,new Shadow.Fx(t.getId(),8,seconds));
  p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.48f,.65f);
  Cloak.msg(p,"Теневая метка · "+seconds+" с");
 }
}
