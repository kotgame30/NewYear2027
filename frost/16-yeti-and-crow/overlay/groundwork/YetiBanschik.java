
package groundwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class YetiBanschik extends SeatedCharacter {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
    public static final DeferredHolder<EntityType<?>,EntityType<YetiBanschik>> TYPE=TYPES.register("yeti_banschik",()->
        EntityType.Builder.<YetiBanschik>of(YetiBanschik::new,MobCategory.MISC)
            .sized(1.70f,2.52f).clientTrackingRange(12).updateInterval(20).build("luckygroundwork:yeti_banschik"));
    public static void register(IEventBus bus){TYPES.register(bus);}
    public YetiBanschik(EntityType<? extends YetiBanschik> kind,Level level){super(kind,level);}
    @Override protected String animationId(){return "yeti_banschik";}
    @Override public InteractionResult interact(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||player.isSpectator())return InteractionResult.PASS;
        if(!level().isClientSide()&&player.distanceToSqr(this)<=36&&player.hasLineOfSight(this)){
            greet();
            player.displayClientMessage(Component.literal("Йети: заходи, пар уже пошёл."),true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }
}
