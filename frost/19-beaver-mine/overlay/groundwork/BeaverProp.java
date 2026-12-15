
package groundwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.AnimatableManager;
public final class BeaverProp extends SeatedCharacter {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
 private static final EntityDataAccessor<Integer> FORM=SynchedEntityData.defineId(BeaverProp.class,EntityDataSerializers.INT);
 public static final DeferredHolder<EntityType<?>,EntityType<BeaverProp>> TYPE=TYPES.register("beaver_prop",()->EntityType.Builder.<BeaverProp>of(BeaverProp::new,MobCategory.MISC).sized(1.45f,.85f).clientTrackingRange(10).updateInterval(2).build("luckygroundwork:beaver_prop"));
 public static void register(IEventBus bus){TYPES.register(bus);}
 public BeaverProp(EntityType<? extends BeaverProp> t,Level l){super(t,l);noPhysics=true;}
 public void form(int f){entityData.set(FORM,f);}
 public boolean charge(){return entityData.get(FORM)==1;}
 @Override protected String animationId(){return "beaver_miner";}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(FORM,0);}
 @Override protected void addAdditionalSaveData(CompoundTag n){n.putInt("form",entityData.get(FORM));}
 @Override protected void readAdditionalSaveData(CompoundTag n){form(n.getInt("form"));}
 @Override public boolean isPickable(){return false;}
 @Override public void registerControllers(AnimatableManager.ControllerRegistrar r){}
}
