
package groundwork;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public abstract class SeatedCharacter extends Entity implements GeoEntity {
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private long nextNodAt;
    private static final String GREETING="gesture";
    protected SeatedCharacter(EntityType<?> type,Level level){
        super(type,level);
        setNoGravity(true);
        setInvulnerable(true);
        setSilent(true);
    }
    protected abstract String animationId();
    public void greet(){
        if(level().isClientSide()||level().getGameTime()<nextNodAt)return;
        nextNodAt=level().getGameTime()+24;
        triggerAnim(GREETING,"nod");
        if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST CHARACTER NOD "+animationId());
    }
    @Override public boolean isPickable(){return isAlive();}
    @Override public boolean isPushable(){return false;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(2,3,2);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){}
    @Override protected void readAdditionalSaveData(CompoundTag tag){}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){
        String prefix="animation."+animationId()+".";
        var idle=RawAnimation.begin().thenLoop(prefix+"idle");
        var nod=RawAnimation.begin().thenPlay(prefix+"nod");
        registrar.add(new AnimationController<>(this,"idle",5,state->state.setAndContinue(idle)));
        registrar.add(new AnimationController<>(this,GREETING,2,state->PlayState.STOP).triggerableAnim("nod",nod));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
}
