package fw.aware;

import java.util.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.*;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public class Knife extends Projectile {
 static final DeferredItem<Item> ITEM=Pierce.ITEMS.registerSimpleItem("throwing_knife",new Item.Properties().stacksTo(16));
 static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"frosteye");
 static final DeferredHolder<EntityType<?>,EntityType<Knife>> TYPE=TYPES.register("flying_knife",()->EntityType.Builder.<Knife>of(Knife::new,MobCategory.MISC).sized(.12f,.12f).clientTrackingRange(6).updateInterval(1).noSave().build("frosteye:flying_knife"));
 record Request() implements CustomPacketPayload{
  static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","throw_knife"));
  public Type<Request> type(){return TYPE;}
 }
 record Wind(long release,Level world){}
 static final Map<ServerPlayer,Wind> pending=new WeakHashMap<>();
 public Knife(EntityType<? extends Knife> type,Level world){super(type,world);}
 @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){}
 double flown;
 int damage;
 static int rank(ServerPlayer p){return Stealth.effect(p,86);}
 static ItemStack ammo(ServerPlayer p){
  for(int i=0;i<p.getInventory().getContainerSize();i++){
   var s=p.getInventory().getItem(i);if(s.is(ITEM.get()))return s;
  }return ItemStack.EMPTY;
 }
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostthrow").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");
   p.removeTag("fw_throw1");p.removeTag("fw_throw2");pending.remove(p);
   if(r>0){p.addTag("fw_throw"+r);var stack=new ItemStack(ITEM.get(),12);p.addItem(stack);if(!stack.isEmpty())p.drop(stack,false);}
   Cloak.msg(p,"Метание кинжала · "+r);return 1;
  })));
 }
 static void start(ServerPlayer p){
  if(!p.isAlive()||p.isSpectator()||p.isRemoved()||pending.containsKey(p))return;
  long now=p.level().getGameTime(),left=p.getPersistentData().getLong("fwThrowUntil")-now;
  String fail=rank(p)==0?"Навык не изучен":left>0?"Метание кинжала · "+((left+19)/20)+" с":p.isUsingItem()?"Руки заняты":ammo(p).isEmpty()?"Нужен метательный кинжал":Smoke.energy(p,now)<18?"Не хватает выносливости":null;
  if(fail!=null){Cloak.msg(p,fail);return;}
  pending.put(p,new Wind(now+7,p.level()));
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Shadow.Fx(p.getId(),6,7));
  p.level().playSound(null,p.blockPosition(),SoundEvents.ARMOR_EQUIP_CHAIN.value(),SoundSource.PLAYERS,.28f,1.66f);
 }
 @SubscribeEvent public static void tickPlayer(PlayerTickEvent.Post e){
  if(!(e.getEntity() instanceof ServerPlayer p))return;
  Wind w=pending.get(p);if(w==null)return;
  long t=p.level().getGameTime();
  if(p.isRemoved()||!p.isAlive()||p.isSpectator()||w.world!=p.level()||p.isUsingItem()){pending.remove(p);return;}
  if(t<w.release)return;
  pending.remove(p);var stack=ammo(p);int energy=Smoke.energy(p,t);
  if(stack.isEmpty()||energy<18||rank(p)==0)return;
  var k=new Knife(TYPE.get(),p.level());k.setOwner(p);k.damage=3+rank(p);
  k.setPos(p.getEyePosition().add(0,-.09,0));
  k.setDeltaMovement(p.getLookAngle().scale(.98).add(0,.068,0));
  if(!p.level().addFreshEntity(k))return;
  Cloak.stop(p);stack.shrink(1);var d=p.getPersistentData();
  Melee.state(p).clockChanged=true;d.putLong("fwThrowUntil",t+200);d.putInt("fwSmokeEnergy",energy-18);d.putLong("fwSmokeAt",t);
  p.level().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THROW.value(),SoundSource.PLAYERS,.52f,1.65f);
 }
 @Override public void tick(){
  super.tick();
  Vec3 v=getDeltaMovement();double len=Math.min(v.length(),8-flown);
  if(len<=.00001||tickCount>25){discard();return;}
  Vec3 a=position(),b=a.add(v.normalize().scale(len));
  if(level() instanceof ServerLevel l){
   var wall=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
   var end=wall.getLocation();
   var hit=ProjectileUtil.getEntityHitResult(l,this,a,end,getBoundingBox().expandTowards(v).inflate(.5),
    x->x!=getOwner()&&canHitEntity(x),.025f);
   if(hit!=null||wall.getType()!=HitResult.Type.MISS){
    Vec3 at=hit!=null?hit.getLocation():end;
    boolean hurt=hit!=null&&hit.getEntity() instanceof LivingEntity victim&&getOwner() instanceof ServerPlayer source
     &&Stealth.target(source,victim)&&victim.hurt(damageSources().thrown(this,source),damage);
    l.sendParticles(hurt?ParticleTypes.CRIT:ParticleTypes.ELECTRIC_SPARK,at.x,at.y,at.z,8,.07,.07,.07,.095);
    l.playSound(null,at.x,at.y,at.z,hurt?SoundEvents.PLAYER_ATTACK_CRIT:SoundEvents.TRIDENT_HIT_GROUND,SoundSource.PLAYERS,.47f,1.35f);
    discard();return;
   }
  }
  setPos(b);flown+=len;
  setDeltaMovement(v.scale(isInWater()?.82:.992).add(0,-.032,0));
  if(flown>=7.999999&&!level().isClientSide)discard();
 }
}
