package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;

final class FrostArc {
 static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(net.minecraft.core.registries.Registries.MOB_EFFECT,"frosteye");
 static final class Rime extends MobEffect {
  Rime(){super(MobEffectCategory.HARMFUL,0x81dfff);
   addAttributeModifier(Attributes.MOVEMENT_SPEED,ResourceLocation.fromNamespaceAndPath("frosteye","rime_cut"),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,i->i==0?-.2:-.3);
  }
 }
 static final net.neoforged.neoforge.registries.DeferredHolder<MobEffect,Rime> RIME=EFFECTS.register("rime_cut",Rime::new);
 record Frame(int id,int kind,Vec3 pos,Vec3 dir) implements CustomPacketPayload{
  static final Type<Frame> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","arc"));
  public Type<Frame> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Frame> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Frame f){b.writeInt(f.id).writeInt(f.kind);for(Vec3 v:new Vec3[]{f.pos,f.dir})b.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);}
   private Vec3 read(ByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
   public Frame decode(ByteBuf b){return new Frame(b.readInt(),b.readInt(),read(b),read(b));}
  };
 }
 final int rank;
 final long start;
 final ItemStack blade;
 final net.minecraft.world.level.Level world;
 Vec3 origin,dir,side;
 double travel,damage;
 static final double SPEED=.91;
 FrostArc(ServerPlayer p,int r){
  start=Melee.now(p);world=p.level();rank=r;blade=p.getMainHandItem();
  p.getPersistentData().putLong("fwMeleeLock",start+17);p.resetAttackStrengthTicker();
  send(p,1,p.getEyePosition(),p.getLookAngle());
  p.level().playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.65f,1.48f);
 }
 void send(ServerPlayer p,int k,Vec3 a,Vec3 v){
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Frame(p.getId(),k,a,v));
 }
 static Vec3 axis(Vec3 d){
  Vec3 right=d.cross(new Vec3(0,1,0)).normalize();
  if(right.lengthSqr()<.01)right=new Vec3(1,0,0);
  return right.add(right.cross(d).scale(.32)).normalize();
 }
 static Vec3 curve(Vec3 a,Vec3 d,Vec3 axis,double dist,double u){
  double grow=Math.min(1,dist/1.35);
  return a.add(d.scale(dist-.46*u*u*grow)).add(axis.scale(.93*u*grow));
 }
 void tick(ServerPlayer p,Melee.State s){
  long t=Melee.now(p)-start;
  if(p.level()!=world||origin==null&&(p.getMainHandItem()!=blade||p.isUsingItem()||p.isPassenger())){
   send(p,0,p.position(),Vec3.ZERO);s.arc=null;return;
  }
  if(t<8)return;
  if(origin==null){
   origin=p.getEyePosition();dir=p.getLookAngle();side=axis(dir);
   damage=Melee.base(p)*(rank==1?1.05:1.15);
   send(p,2,origin,dir);
   p.level().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.9f,1.26f);
  }
  double end=Math.min(3+2*rank,travel+SPEED);
  Vec3 center=origin.add(dir.scale(travel));
  var candidates=world.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(2.2),
    x->x!=p&&x.isPickable()&&Melee.valid(p,x));
  double first=2;Vec3 at=null;LivingEntity victim=null;
  for(int j=-6;j<=6;j++){
   Vec3 a=curve(origin,dir,side,travel,j/6.),b=curve(origin,dir,side,end,j/6.);
   double length=a.distanceTo(b);
   var wall=world.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
   if(wall.getType()!=HitResult.Type.MISS){
    double f=a.distanceTo(wall.getLocation())/length;
    if(f<=first){first=f;at=wall.getLocation();victim=null;}
   }
   for(var x:candidates){
    var box=x.getBoundingBox().inflate(.075);
    Vec3 point=box.contains(a)?a:box.clip(a,b).orElse(null);
    if(point==null)continue;
    double f=a.distanceTo(point)/length;
    if(f<first){first=f;at=point;victim=x;}
   }
  }
  travel=end;
  if(at==null&&end<3+2*rank)return;
  s.arc=null;
  if(at==null){send(p,3,origin.add(dir.scale(end)),dir);return;}
  send(p,4,at,dir);
  world.playSound(null,net.minecraft.core.BlockPos.containing(at),SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,.44f,1.45f);
  p.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE,at.x,at.y,at.z,6,.09,.08,.09,.065);
  if(victim==null)return;
  double factor=Trail.iceFactor(victim);
  s.special=true;
  try{
   if(!Infusion.damage(p,victim,blade,(float)(damage*factor)))return;
   Melee.refund(p,21);
   // Once released, the wave belongs to the blade which launched it.
   // A hotbar swap neither avoids wear nor damages the replacement item.
   // Use a slotless break cue for a stowed blade, never break the held model.
   if(p.getMainHandItem()==blade)blade.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
   else if(p.getOffhandItem()==blade)blade.hurtAndBreak(1,p,EquipmentSlot.OFFHAND);
   else if(!blade.isEmpty())blade.hurtAndBreak(1,p.serverLevel(),p,item->{
    p.awardStat(net.minecraft.stats.Stats.ITEM_BROKEN.get(item));
    p.playNotifySound(SoundEvents.ITEM_BREAK,SoundSource.PLAYERS,.75f,1f);
   });
   Steel.impact(p,victim,21,rank);
   int duration=Trail.chilled(victim,40);
   if(victim.canBeAffected(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,duration,rank-1))
      &&victim.addEffect(new MobEffectInstance(RIME,duration,rank-1,false,false,false),p)){
    s.chilled=victim.getUUID();s.rimeUntil=Melee.now(p)+duration;
   }
  }finally{s.special=false;}
 }
}
