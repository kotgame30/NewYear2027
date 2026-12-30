package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.*;
import net.minecraft.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import io.netty.buffer.ByteBuf;
import net.neoforged.neoforge.network.PacketDistributor;

final class Crush {
 record Frame(int id,int kind,Vec3 v) implements CustomPacketPayload{
  static final Type<Frame> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","crush"));
  public Type<Frame> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Frame> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Frame f){b.writeInt(f.id).writeByte(f.kind).writeDouble(f.v.x).writeDouble(f.v.y).writeDouble(f.v.z);}
   public Frame decode(ByteBuf b){return new Frame(b.readInt(),b.readByte(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()));}
  };
 }
 final Vec3 start,dir;
 final long launch;
 final ItemStack blade;
 final double length;
 final net.minecraft.world.level.Level world;
 boolean airborne;
 static double path(ServerPlayer p,Vec3 dir){
  double dist=Dash.advance(p,dir,5);
  if(dist<.65)return 0;
  // Check headroom along the jump, including the space below the arc.
  for(int j=0;j<=32;j++){
   double t=j/32.;
   double height=5.25*t*(1-t);
   var sample=p.getBoundingBox().move(dir.scale(dist*t));
   if(!Dash.free(p,sample.move(0,Math.min(.5,height),0).expandTowards(0,.18+Math.max(0,height-.5),0)))return 0;
  }
  return dist;
 }
 Crush(ServerPlayer p,Vec3 v,double dist){
  start=p.position();dir=v;length=dist;launch=Melee.now(p);world=p.level();blade=p.getMainHandItem();
  p.resetAttackStrengthTicker();
  signal(p,1,v.scale(dist));
 }
 void signal(ServerPlayer p,int phase,Vec3 v){
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Frame(p.getId(),phase,v));
 }
 static boolean fixed(LivingEntity x){
  return x.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)>=1||x.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
    ||Melee.dungeonBoss(x);
 }
 void tick(ServerPlayer p,Melee.State s){
  long t=Melee.now(p)-launch;
  double dy=p.getY()-start.y;
  if(t>26||p.level()!=world||p.getMainHandItem()!=blade||p.isUsingItem()||p.isPassenger()||p.isInWaterOrBubble()||p.isInLava()||p.isFallFlying()||p.getAbilities().flying||dy<-.7||dy>1.65||p.position().subtract(start).horizontalDistance()>length+.6){
   signal(p,0,p.position());s.crush=null;return;
  }
  if(!p.onGround()){if(dy>.2)airborne=true;return;}
  if(!airborne||t<10||world.noCollision(p,p.getBoundingBox().deflate(.04,0,.04).move(0,-.06,0)))return;
  var offset=p.position().subtract(start);
  if(offset.dot(dir)<-.05||Math.abs(offset.x*dir.z-offset.z*dir.x)>.72){signal(p,0,p.position());s.crush=null;return;}
  s.crush=null;
  var at=p.position();
  boolean charged=offset.dot(dir)>=4;
  signal(p,charged?3:2,at);
  var ground=p.getBlockStateOn();
  if(!ground.isAir())p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,ground),at.x,at.y+.12,at.z,13,.41,.06,.41,.12);
  world.playSound(null,p.blockPosition(),SoundEvents.MACE_SMASH_GROUND,SoundSource.PLAYERS,.83f,.89f);
  var list=world.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(2.5),x->Melee.valid(p,x)&&x.isPickable()&&Melee.floorGap(at,x)<=6.25&&Math.abs(x.getY()-at.y)<1.2&&world.clip(new ClipContext(at.add(0,.44,0),x.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS);
  LivingEntity main=null;double score=-10;
  for(var x:list){
   var delta=x.position().subtract(at).multiply(1,0,1);
   double aim=dir.dot(delta.normalize());
   if(aim<.45)continue;
   double weight=aim-.19*delta.length();
   if(weight>score){main=x;score=weight;}
  }
  for(var x:list){
   if(x==main){
    s.special=true;
    try{
     if(x.hurt(p.damageSources().playerAttack(p),(float)(Melee.base(p)*1.3))){
      Melee.refund(p,23);blade.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);Steel.impact(p,x,23,1);
      world.playSound(null,x.blockPosition(),SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,.68f,.70f);
     }
    }finally{s.special=false;}
   }else if(!fixed(x)){
    var v=at.subtract(x.position());
    x.knockback((charged?1:.66)*(.88-.16*v.horizontalDistance()),v.x,v.z);
   }
  }
 }
}
