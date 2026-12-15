
package groundwork;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.*;

public final class WalrusFisherman extends SeatedCharacter {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
    public static final DeferredHolder<EntityType<?>,EntityType<WalrusFisherman>> TYPE=TYPES.register("walrus_fisherman",()->
        EntityType.Builder.<WalrusFisherman>of(WalrusFisherman::new,MobCategory.MISC)
            .sized(1.60f,2.52f).clientTrackingRange(10).updateInterval(20).build("luckygroundwork:walrus_fisherman"));
    public static void register(IEventBus bus){TYPES.register(bus);}
    public WalrusFisherman(EntityType<? extends WalrusFisherman> type,Level level){super(type,level);}
    @Override protected String animationId(){return "walrus_fisherman";}
    public void reel(){if(!level().isClientSide())triggerAnim("gesture","reel");}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){
        var idle=RawAnimation.begin().thenLoop("animation.walrus_fisherman.idle");
        var reel=RawAnimation.begin().thenPlay("animation.walrus_fisherman.reel");
        registrar.add(new AnimationController<>(this,"idle",5,s->s.setAndContinue(idle)));
        registrar.add(new AnimationController<>(this,"gesture",1,s->PlayState.STOP).triggerableAnim("reel",reel));
    }
}
