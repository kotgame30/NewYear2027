package frostdeath;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** Three short collision sections follow the coupé. One root draws the set.
 * They never enter a save, have no drops, no interaction or inventory. */
final class BayProp extends Entity {
    static final int PARTS=3;
    private static final EntityDataAccessor<Integer> MOUNT=field(EntityDataSerializers.INT),
        SCENE=field(EntityDataSerializers.INT), FOCUS=field(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> TIME=field(EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> FROM=field(EntityDataSerializers.VECTOR3);
    private static <T> EntityDataAccessor<T> field(EntityDataSerializer<T> s){return SynchedEntityData.defineId(BayProp.class,s);}
    BayProp(EntityType<? extends BayProp> type,Level level){
        super(type,level);noPhysics=true;setNoGravity(true);setInvulnerable(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(MOUNT,0).define(SCENE,0).define(FOCUS,-1).define(TIME,0L).define(FROM,new Vector3f());
    }
    int part(){return entityData.get(MOUNT)&3;}
    int turn(){return ((entityData.get(MOUNT)>>2)&3)*90;}
    boolean furnished(){return (entityData.get(MOUNT)&32)!=0&&!bare();}
    boolean glassResting(){return (entityData.get(MOUNT)&64)!=0;}
    void parked(boolean onDesk){
        int bits=entityData.get(MOUNT);
        if(((bits&64)!=0)!=onDesk)entityData.set(MOUNT,onDesk?bits|64:bits&~64);
    }
    boolean bare(){return (entityData.get(MOUNT)&16)!=0;}
    int watcher(){return entityData.get(FOCUS);}
    void watch(int target){entityData.set(FOCUS,target);}
    void stage(Blocking.Path path){
        entityData.set(FROM,new Vector3f((float)path.start().x,(float)path.start().z,path.angle()));
        entityData.set(SCENE,path.task().ordinal());entityData.set(TIME,path.time());
    }
    Blocking.Path motion(){
        var v=entityData.get(FROM);
        return new Blocking.Path(Blocking.Scene.of(entityData.get(SCENE)),entityData.get(TIME),new Vec3(v.x,0,v.y),v.z);
    }
    Vec3 local(Vec3 p){return position().add(Blocking.rot(p.subtract(Blocking.car(0,0,0)),-turn()));}
    Vec3 relative(Vec3 p){return Blocking.rot(p.subtract(position()),turn()).add(Blocking.car(0,0,0));}
    static Vec3 anchor(GarageLayout layout,int part){
        var at=Blocking.car(0,0,part==1?-1.84:part==2?1.84:0);
        return layout.at(at.x,1.,at.z);
    }
    void install(GarageLayout layout,int part){
        entityData.set(MOUNT,part|(layout.turn()/90<<2)|(layout.bind()?16:0)|(layout.template()>=5?32:0));
        setPos(anchor(layout,part));setBoundingBox(makeBoundingBox());
    }
    @Override protected AABB makeBoundingBox(){
        int part=entityData==null?0:part();
        double a=1.011,b=part==0?1.035:.833,h=part==0?1.337:1.04;
        boolean turn=entityData!=null&&turn()%180!=0;
        return AABB.ofSize(position().add(0,h*.5,0),2*(turn?b:a),h,2*(turn?a:b));
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key==MOUNT)setBoundingBox(makeBoundingBox());
    }
    @Override public void tick(){
        if(level().isClientSide)return;
        var current=FrostDeath.current;
        if(current==null||!current.shipping.floor.owns(this))discard();
    }
    @Override public boolean canBeCollidedWith(){return true;}
    // Only the two axle sections are useful targets. There is no vehicle inventory.
    @Override public boolean isPickable(){return part()!=0&&furnished()&&!isRemoved()&&(!level().isClientSide||Machining.workingOnCar(this));}
    @Override public InteractionResult interactAt(Player p,Vec3 local,InteractionHand hand){
        if(!isPickable()||hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(level().isClientSide)return Machining.workingOnCar(this)?InteractionResult.SUCCESS:InteractionResult.PASS;
        var death=FrostDeath.current;
        return death!=null&&p instanceof ServerPlayer visitor&&death.shipping.workshop.onCar(visitor,this,position().add(local))
            ?InteractionResult.CONSUME:InteractionResult.PASS;
    }
    @Override public boolean isAttackable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canBeHitByProjectile(){return false;}
    @Override public PushReaction getPistonPushReaction(){return PushReaction.IGNORE;}
    @Override public boolean shouldRenderAtSqrDistance(double d){return part()==0&&d<96*96;}
    @Override protected void readAdditionalSaveData(CompoundTag tag){}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
}
