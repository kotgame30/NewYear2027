package fw.ll;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// Attack-only volume. The visible geometry and the contact follow the same animation.
final class WeakSpot extends Entity {
 Actor owner;
 WeakSpot(EntityType<? extends WeakSpot> type,Level w){super(type,w);noPhysics=true;setNoGravity(true);}
 @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){}
 @Override protected void readAdditionalSaveData(CompoundTag t){}
 @Override protected void addAdditionalSaveData(CompoundTag t){}
 @Override public boolean isPickable(){return true;}
 @Override public void tick(){
  super.tick();
  if(!level().isClientSide&&(owner==null||!owner.isAlive()||!owner.exposed()))discard();
 }
 @Override public boolean hurt(DamageSource s,float amount){
  if(level().isClientSide||owner==null||!owner.exposed()||!owner.isAlive()||!(s.getEntity() instanceof ServerPlayer p)||!owner.target(p))return false;
  Vec3 c=getBoundingBox().getCenter();
  if(!Combat.visible(owner,p.getEyePosition(),c))return false;
  return owner.receive(s,amount,true);
 }
}