
package groundwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.*;
public final class BeaverMiner extends SeatedCharacter {
 private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
 public static final DeferredHolder<EntityType<?>,EntityType<BeaverMiner>> TYPE=TYPES.register("beaver_miner",()->EntityType.Builder.<BeaverMiner>of(BeaverMiner::new,MobCategory.MISC).sized(1.7f,2.4f).clientTrackingRange(10).updateInterval(20).build("luckygroundwork:beaver_miner"));
 public static void register(IEventBus bus){TYPES.register(bus);}
 public BeaverMiner(EntityType<? extends BeaverMiner> type,Level level){super(type,level);}
 @Override protected String animationId(){return "beaver_miner";}
 void showMap(){if(!level().isClientSide())triggerAnim("gesture","map");}
 @Override public void registerControllers(AnimatableManager.ControllerRegistrar reg){
  var idle=RawAnimation.begin().thenLoop("animation.beaver_miner.idle");
  var map=RawAnimation.begin().thenPlay("animation.beaver_miner.show_map");
  reg.add(new AnimationController<>(this,"idle",5,s->s.setAndContinue(idle)));
  reg.add(new AnimationController<>(this,"gesture",2,s->PlayState.STOP).triggerableAnim("map",map));
 }
}
