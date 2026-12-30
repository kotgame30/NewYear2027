package fw.aware;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static fw.aware.Codex.rank;

import net.minecraft.network.syncher.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Temporary, replicated walkable surface. The source water and block entities are untouched. */
public final class IceSpan extends Entity {
 static final DeferredHolder<EntityType<?>,EntityType<IceSpan>> TYPE=Knife.TYPES.register("ice_span",()->
  EntityType.Builder.<IceSpan>of(IceSpan::new,MobCategory.MISC).sized(.999f,.16f).clientTrackingRange(5).updateInterval(5).noSave().noSummon().build("frosteye:ice_span"));
 static final EntityDataAccessor<Long> UNTIL=SynchedEntityData.defineId(IceSpan.class,EntityDataSerializers.LONG);
 ServerPlayer owner;
 public IceSpan(EntityType<? extends IceSpan> type,Level world){super(type,world);setNoGravity(true);}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(UNTIL,0L);}
 @Override protected void readAdditionalSaveData(CompoundTag t){}
 @Override protected void addAdditionalSaveData(CompoundTag t){}
 @Override public boolean canBeCollidedWith(){return !isRemoved()&&remaining()>0;}
 @Override public boolean canCollideWith(Entity e){return false;}
 @Override public boolean isPickable(){return false;}
 @Override public boolean isPushable(){return false;}
 int remaining(){return (int)(entityData.get(UNTIL)-level().getGameTime());}
 @Override public void tick(){
  super.tick();
  if(!level().isClientSide()&&(remaining()<=0||owner==null||owner.isRemoved()||!owner.isAlive()||level()!=owner.level()||!water(owner,blockPosition())))discard();
 }
 static boolean water(ServerPlayer p,BlockPos pos){
  var l=p.level();
  if(!Aim.permitted(p,pos)||!Aim.permitted(p,pos.above()))return false;
  var state=l.getBlockState(pos);
  if(!state.is(Blocks.WATER)||!state.getFluidState().is(FluidTags.WATER)||!state.getFluidState().isSource())return false;
  return l.getBlockState(pos.above()).isAir()&&l.getBlockState(pos.above(2)).isAir();
 }
 static List<BlockPos> route(ServerPlayer p){
  List<BlockPos> cells=new ArrayList<>(3);var dir=p.getDirection();var l=p.level();
  var ray=l.clip(new ClipContext(p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(6)),ClipContext.Block.COLLIDER,ClipContext.Fluid.SOURCE_ONLY,p));
  var first=ray.getBlockPos();
  if(ray.getType()==HitResult.Type.MISS||!water(p,first))first=p.blockPosition().below().relative(dir);
  if(!water(p,first)||Vec3.atCenterOf(first).distanceTo(p.getEyePosition())>6.5||!Melee.clear(p,p.getEyePosition(),Vec3.atBottomCenterOf(first.above()).add(0,.1,0)))return List.of();
  int distance=3+Chapters.rankOf(p,Chapters.SPAN);
  if(p.isUnderWater()||p.isInWaterOrBubble()||!p.onGround())return List.of();
  for(int j=0;j<=distance;j++){
   var pos=first.relative(dir,j);
   if(!Aim.permitted(p,pos)||first.distManhattan(pos)>distance||Vec3.atCenterOf(pos).distanceTo(p.position())>7)return List.of();
   if(!water(p,pos)){
    var g=Aim.floor(p,Vec3.atBottomCenterOf(pos.above()),1.2,.65);
    return g!=null&&Aim.dry(p,g,.76,1.9)&&!Aim.door(p,g)?cells:List.of();
   }
   if(j==distance||!l.getEntitiesOfClass(IceSpan.class,new AABB(pos)).isEmpty())return List.of();
   cells.add(pos);
  }
  return List.of();
 }
 static void create(Magic m,List<BlockPos> cells){
  for(var pos:cells){
   var s=new IceSpan(TYPE.get(),m.level);s.owner=m.p;s.setYRot(m.p.getDirection().toYRot());s.setPos(pos.getX()+.5,pos.getY()+.855,pos.getZ()+.5);
   s.entityData.set(UNTIL,m.now()+240);
   if(m.level.addFreshEntity(s))m.bridge.add(s);
  }
 }
}
