package fw.aware;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.inventory.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;
import static fw.aware.Alchemy.*;
import static fw.aware.Elixir.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.*;
@EventBusSubscriber(modid="frosteye")
public final class Reactions {
 static final ResourceLocation PEN=ResourceLocation.fromNamespaceAndPath("frosteye","reagent");
 static void penalty(LivingEntity x,Holder<Attribute> key,double n,long end){
  var a=x.getAttribute(key);
  if(a==null){if(key==Attributes.ATTACK_SPEED&&x instanceof Mob)x.getPersistentData().putLong("fwSlow",end);return;}
  a.removeModifier(PEN);a.addTransientModifier(new AttributeModifier(PEN,n,n==-6?AttributeModifier.Operation.ADD_VALUE:AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
  x.getPersistentData().putLong(key==Attributes.ARMOR?"fwAcid":"fwSlow",end);
 }
 static boolean hostile(ServerPlayer p,LivingEntity x){
  if(p==x||x.isSpectator()||p.isAlliedTo(x)||x instanceof Player q&&(q.isCreative()||!p.canHarmPlayer(q)))return false;
  if(x instanceof OwnableEntity pet&&(p.getUUID().equals(pet.getOwnerUUID())||pet.getOwner()!=null&&p.isAlliedTo(pet.getOwner())))return false;
  return Melee.opponent(x)||x instanceof Mob mob&&mob.getTarget()==p;
 }
 // Block reapplication before poison can cause even one tick of damage.
 @SubscribeEvent public static void resist(MobEffectEvent.Applicable e){
  if(e.getEntity() instanceof ServerPlayer p&&e.getEffectInstance().is(MobEffects.POISON)&&p.getPersistentData().contains(KEY)&&state(p).getLong("clean")>time(p))
   e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
 }
 @SubscribeEvent public static void hurt(LivingIncomingDamageEvent e){
  if(e.getEntity() instanceof ServerPlayer p&&state(p).getLong("stone")>time(p)&&(e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)||e.getSource().getDirectEntity() instanceof LivingEntity)&&!e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR))e.setAmount(e.getAmount()*.8f);
 }
 @SubscribeEvent public static void hit(LivingDamageEvent.Post e){
  if(e.getNewDamage()<=0||!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||!e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK))return;
  var x=e.getEntity();if(!hostile(p,x))return;
  var s=Infusion.weapon(p,e.getSource());if(!Melee.sword(s)||!s.has(DataComponents.CUSTOM_DATA))return;
  var d=data(s);int count=Math.clamp(d.getInt("fwDose"),0,8),q=Math.clamp(d.getInt("fwOilQ"),0,2);
  if(count<=0)return;long t=time(x);
  switch(d.getInt("fwOil")){
   case 8->{effect(x,MobEffects.POISON,scaled(80,q),0);if(x.getPersistentData().getLong("fwBleed")<=t)x.getPersistentData().putLong("fwBleedAt",t);x.getPersistentData().putLong("fwBleed",t+scaled(80,q));}
   case 9->effect(x,MobEffects.MOVEMENT_SLOWDOWN,scaled(80,q),1);
   case 10->penalty(x,Attributes.ATTACK_SPEED,-.30,t+scaled(100,q));
   case 11->{if(!(x instanceof ServerPlayer))return;x.getPersistentData().putLong("fwMute",t+scaled(160,q));}
   default->{return;}
  }
  CustomData.update(DataComponents.CUSTOM_DATA,s,v->{if(count>1)v.putInt("fwDose",count-1);else{v.remove("fwOil");v.remove("fwDose");v.remove("fwOilQ");}});
  int k=d.getInt("fwOil");
  if(count==1){Cloak.msg(p,"Покрытие израсходовано · "+recipes[k].name());p.playNotifySound(SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,.22f,1.8f);}
  boolean reversed=(p.getMainArm()==HumanoidArm.LEFT)^(s==p.getOffhandItem());
  var pos=x.position();
  net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(p.serverLevel(),null,pos.x,pos.y,pos.z,40,new Burst(pos,k,reversed?2:1,15,x.getId()));
  x.level().playSound(null,x.blockPosition(),switch(k){case 8->SoundEvents.SLIME_SQUISH_SMALL;case 9->SoundEvents.AMETHYST_CLUSTER_BREAK;case 10->SoundEvents.TRIDENT_HIT;default->SoundEvents.ENDERMAN_TELEPORT;},SoundSource.PLAYERS,k==11?.22f:.38f,k==9?1.57f:k==11?1.77f:1.28f);
 }
 @SubscribeEvent public static void tick(EntityTickEvent.Post e){
  if(!(e.getEntity() instanceof LivingEntity x)||x.level().isClientSide)return;
  long now=time(x);var d=x.getPersistentData();
  if(d.contains("fwMute")&&now>=d.getLong("fwMute"))d.remove("fwMute");
  if(d.contains("fwBleed")){
   if(now>=d.getLong("fwBleed")){d.remove("fwBleed");d.remove("fwBleedAt");}else if(now>d.getLong("fwBleedAt")&&(now-d.getLong("fwBleedAt"))%30==0)x.hurt(DefenseDamage.bleed(x),1);
  }
  if(d.contains("fwAcid")||d.contains("fwSlow")){
   for(String k:new String[]{"fwAcid","fwSlow"})if(d.contains(k)){
    var a=x.getAttribute(k.equals("fwAcid")?Attributes.ARMOR:Attributes.ATTACK_SPEED);
    if(now>=d.getLong(k)){if(a!=null)a.removeModifier(PEN);d.remove(k);}
    else if(a!=null&&!a.hasModifier(PEN))penalty(x,k.equals("fwAcid")?Attributes.ARMOR:Attributes.ATTACK_SPEED,k.equals("fwAcid")?-6:-.3,d.getLong(k));
   }
  }
  if(x instanceof ServerPlayer p&&d.contains(KEY)){
   var st=state(p);
   if(st.getLong("warm")>now)p.setTicksFrozen(0);
   if(st.contains("clean")&&st.getLong("clean")<=now)st.remove("clean");
   if(st.getLong("hunter")<=now)p.removeTag("fw_hunter");
   else if(now%20==0||now==st.getLong("hunterStart")+1)net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new Shadow.Fx(p.getId(),9,(int)((st.getLong("hunter")-now+19)/20)));
  }
 }
 @SubscribeEvent public static void ally(PlayerInteractEvent.EntityInteract e){
  if(e.getHand()!=InteractionHand.MAIN_HAND||e.getEntity().isShiftKeyDown()||Alchemy.id(e.getItemStack())!=3||!(e.getTarget() instanceof Player))return;
  e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
  if(e.getEntity() instanceof ServerPlayer p&&e.getTarget() instanceof ServerPlayer q&&!help(p,q,e.getItemStack(),false))Cloak.msg(p,"Нужен раненый союзник в трёх блоках");
 }
 static void flash(LivingEntity x,int kind,boolean strike){
  var a=x.position();var fx=new Burst(a,kind,strike?1:0,strike?18:32,x.getId());
  if(kind==4&&x instanceof ServerPlayer p)net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,fx);
  else net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear((ServerLevel)x.level(),null,a.x,a.y,a.z,40,fx);
 }
 record Burst(Vec3 center,int kind,int radius,int duration,int target) implements net.minecraft.network.protocol.common.custom.CustomPacketPayload{
  static final Type<Burst> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","reaction"));
  public Type<Burst> type(){return TYPE;}
  static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf,Burst> CODEC=new net.minecraft.network.codec.StreamCodec<>(){
   public void encode(io.netty.buffer.ByteBuf b,Burst v){b.writeDouble(v.center.x).writeDouble(v.center.y).writeDouble(v.center.z).writeByte(v.kind).writeByte(v.radius).writeInt(v.duration).writeInt(v.target);}
   public Burst decode(io.netty.buffer.ByteBuf b){return new Burst(new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readUnsignedByte(),b.readUnsignedByte(),b.readInt(),b.readInt());}
  };
 }
 record Field(ServerLevel l,UUID owner,Vec3 center,int kind,double radius,long end,int q){}
 static final List<Field> fields=new ArrayList<>();
 @SubscribeEvent public static void impact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent e){
  if(!(e.getProjectile() instanceof Snowball b)||!(b.level() instanceof ServerLevel l)||!(b.getOwner() instanceof ServerPlayer p))return;
  var s=b.getItem();int k=Alchemy.id(s);if(k<12||k>15)return;
  var d=data(s);int q=Math.clamp(d.getInt("quality"),0,2),area=Math.clamp(d.getInt("area"),0,2);Vec3 a=e.getRayTraceResult().getLocation().subtract(b.getDeltaMovement().normalize().scale(.09));
  var floor=l.clip(new ClipContext(a,a.add(0,-2.5,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,b));
  Vec3 ground=floor.getType()==HitResult.Type.MISS?a:floor.getLocation().add(0,.045,0);
  net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(l,null,a.x,a.y,a.z,48,new Burst(ground,k,5+area,scaled(80,q),-1));
  l.playSound(null,b.blockPosition(),switch(k){case 12->SoundEvents.LAVA_EXTINGUISH;case 13->SoundEvents.FIRECHARGE_USE;case 14->SoundEvents.BREWING_STAND_BREW;default->SoundEvents.AMETHYST_BLOCK_CHIME;},SoundSource.PLAYERS,.55f,k==15?1.36f:.88f);
  fields.add(new Field(l,p.getUUID(),ground,k,2.5+.5*area,time(p)+scaled(80,q),q));
  l.playSound(null,b.blockPosition(),SoundEvents.SPLASH_POTION_BREAK,SoundSource.PLAYERS,.8f,1);
  l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,s),a.x,a.y,a.z,14,.2,.1,.2,.13);
  e.setCanceled(true);b.discard();
 }
 @SubscribeEvent public static void clear(net.neoforged.neoforge.event.server.ServerStoppedEvent e){fields.clear();}
 @SubscribeEvent public static void fields(ServerTickEvent.Post e){
  fields.removeIf(f->f.l.getGameTime()>=f.end||f.l.getPlayerByUUID(f.owner)==null);
  for(var f:fields){
   long t=f.l.getGameTime();if((scaled(80,f.q)-(f.end-t))%20!=0)continue;
   var p=(ServerPlayer)f.l.getPlayerByUUID(f.owner);var a=f.center;
   for(var x:f.l.getEntitiesOfClass(LivingEntity.class,new AABB(a,a).inflate(f.radius))){
    if(x.isSpectator()||x.getBoundingBox().distanceToSqr(a)>f.radius*f.radius||f.l.clip(new ClipContext(a,x.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,x)).getType()!=HitResult.Type.MISS)continue;
    if(f.kind==15){if(x==p||x instanceof ServerPlayer&&p.isAlliedTo(x))x.heal(1);continue;}
    if(!hostile(p,x))continue;
    switch(f.kind){case 12->penalty(x,Attributes.ARMOR,-6,t+120);case 13->x.igniteForSeconds(3);case 14->effect(x,MobEffects.POISON,70,0);}
   }
  }
 }
}
