
package groundwork;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.*;

public final class CrowHoarder extends SeatedCharacter {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
    public static final DeferredHolder<EntityType<?>,EntityType<CrowHoarder>> TYPE=TYPES.register("crow_hoarder",()->
        EntityType.Builder.<CrowHoarder>of(CrowHoarder::new,MobCategory.MISC)
            .sized(1.25f,1.52f).clientTrackingRange(10).updateInterval(20).build("luckygroundwork:crow_hoarder"));
    public static void register(IEventBus bus){TYPES.register(bus);}
    public CrowHoarder(EntityType<? extends CrowHoarder> type,Level level){super(type,level);}
    @Override protected String animationId(){return "crow_hoarder";}
    public void peck(){if(!level().isClientSide())triggerAnim("gesture","peck");}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){
        var idle=RawAnimation.begin().thenLoop("animation.crow_hoarder.idle");
        var peck=RawAnimation.begin().thenPlay("animation.crow_hoarder.peck");
        registrar.add(new AnimationController<>(this,"idle",5,s->s.setAndContinue(idle)));
        registrar.add(new AnimationController<>(this,"gesture",1,s->PlayState.STOP).triggerableAnim("peck",peck));
    }
}
