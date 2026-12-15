
package groundwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class GreenMerchant extends Entity implements GeoEntity {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
    public static final DeferredHolder<EntityType<?>,EntityType<GreenMerchant>> TYPE=TYPES.register("green_merchant",()->
        EntityType.Builder.<GreenMerchant>of(GreenMerchant::new,MobCategory.MISC)
            .sized(2.55f,3.55f).clientTrackingRange(12).updateInterval(20).build("luckygroundwork:green_merchant"));
    private static final RawAnimation IDLE=RawAnimation.begin().thenLoop("animation.green_merchant.idle");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    public static void register(IEventBus bus){TYPES.register(bus);}
    public GreenMerchant(EntityType<? extends GreenMerchant> kind,Level level){
        super(kind,level);setNoGravity(true);setInvulnerable(true);setSilent(true);
    }
    @Override public boolean isPickable(){return isAlive();}
    @Override public boolean isPushable(){return false;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(2,3,2);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){}
    @Override protected void readAdditionalSaveData(CompoundTag tag){}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){
        registrar.add(new AnimationController<>(this,"idle",5,state->state.setAndContinue(IDLE)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
}
