package fw.witchvisual;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.function.Supplier;

@Mod(WitchMod.ID)
public final class WitchMod {
    public static final String ID="frostwitchvisual";
    public static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    public static final Supplier<EntityType<WitchMob>> WITCH=TYPES.register("frost_witch",()->EntityType.Builder.of(WitchMob::new,MobCategory.MONSTER).sized(.85f,3.0f).clientTrackingRange(12).updateInterval(1).build(ID+":frost_witch"));
    public static final Supplier<EntityType<WitchMob>> REFLECTION=TYPES.register("ice_reflection",()->EntityType.Builder.of(WitchMob::new,MobCategory.MISC).sized(.85f,3.0f).noSave().noSummon().clientTrackingRange(12).updateInterval(1).build(ID+":ice_reflection"));
    public static final Supplier<EntityType<WitchCrystal>> CRYSTAL=TYPES.register("ice_crystal",()->EntityType.Builder.of(WitchCrystal::new,MobCategory.MISC).sized(.50f,.56f).noSave().noSummon().clientTrackingRange(12).updateInterval(1).build(ID+":ice_crystal"));
    public static final Supplier<EntityType<WitchNeedle>> NEEDLE=TYPES.register("ice_needle",()->EntityType.Builder.of(WitchNeedle::new,MobCategory.MISC).sized(.44f,.44f).noSave().noSummon().clientTrackingRange(10).updateInterval(1).build(ID+":ice_needle"));
    public WitchMod(IEventBus modBus){
        WitchContact.attach(modBus);
        WitchFoley.attach(modBus);
        TYPES.register(modBus);modBus.addListener(this::attributes);
    }
    private void attributes(EntityAttributeCreationEvent e){var attributes=Mob.createMobAttributes().add(Attributes.MAX_HEALTH,WitchBalance.BOSS_HP).add(Attributes.MOVEMENT_SPEED,WitchBalance.MOVE_SPEED).add(Attributes.KNOCKBACK_RESISTANCE,WitchBalance.KNOCKBACK_RESISTANCE).add(Attributes.FOLLOW_RANGE,22).build();e.put(WITCH.get(),attributes);e.put(REFLECTION.get(),attributes);e.put(CRYSTAL.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,12).add(Attributes.MOVEMENT_SPEED,0).add(Attributes.KNOCKBACK_RESISTANCE,1).build());}
}
