
package groundwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.*;
public final class BeaverMiner extends SeatedCharacter {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
 private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(BeaverMiner.class,EntityDataSerializers.INT);
 public static final DeferredHolder<EntityType<?>,EntityType<BeaverMiner>> TYPE=TYPES.register("beaver_miner",()->EntityType.Builder.<BeaverMiner>of(BeaverMiner::new,MobCategory.MISC).sized(1.7f,2.4f).clientTrackingRange(10).updateInterval(1).build("luckygroundwork:beaver_miner"));
 public static void register(IEventBus bus){TYPES.register(bus);}
 public BeaverMiner(EntityType<? extends BeaverMiner> type,Level level){super(type,level);}
 @Override protected String animationId(){return "beaver_miner";}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(PHASE,0);}
 int phaseServer(){return entityData.get(PHASE);}
 public int phase(){return entityData.get(PHASE);}
 void phase(int n){entityData.set(PHASE,n);}
 public boolean hasCharge(){return phase()==4||phase()==5||phase()==6;}
 void showMap(){if(!level().isClientSide()&&phaseServer()==0)triggerAnim("gesture","map");}
 private static RawAnimation loop(String n){return RawAnimation.begin().thenLoop("animation.beaver_miner."+n);}
 private static RawAnimation hold(String n){return RawAnimation.begin().thenPlayAndHold("animation.beaver_miner."+n);}
 private static final RawAnimation[] states={loop("idle"),hold("rise"),loop("walk"),hold("grab"),hold("carry"),loop("carry_walk"),hold("place"),hold("spark"),loop("run"),hold("duck"),loop("walk"),hold("sit")};
 @Override public void registerControllers(AnimatableManager.ControllerRegistrar reg){
  var map=RawAnimation.begin().thenPlay("animation.beaver_miner.show_map");
  reg.add(new AnimationController<>(this,"base",3,s->s.setAndContinue(states[Math.max(0,Math.min(states.length-1,phase()))])));
  reg.add(new AnimationController<>(this,"gesture",1,s->PlayState.STOP).triggerableAnim("map",map));
 }
}
