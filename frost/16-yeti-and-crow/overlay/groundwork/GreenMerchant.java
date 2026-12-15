
package groundwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class GreenMerchant extends SeatedCharacter {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
    public static final DeferredHolder<EntityType<?>,EntityType<GreenMerchant>> TYPE=TYPES.register("green_merchant",()->
        EntityType.Builder.<GreenMerchant>of(GreenMerchant::new,MobCategory.MISC)
            .sized(2.55f,3.55f).clientTrackingRange(12).updateInterval(20).build("luckygroundwork:green_merchant"));
    public static void register(IEventBus bus){TYPES.register(bus);}
    public GreenMerchant(EntityType<? extends GreenMerchant> kind,Level level){super(kind,level);}
    @Override protected String animationId(){return "green_merchant";}
}
