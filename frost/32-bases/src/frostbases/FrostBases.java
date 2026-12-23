package frostbases;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(FrostBases.ID)
public final class FrostBases {
    public static final String ID = "frostbases";

    public FrostBases(IEventBus modBus) {
        DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, ID);
        for (EquipmentSeries series : EquipmentSeries.values()) {
            for (EquipmentSeries.Signal signal : EquipmentSeries.Signal.values()) {
                String path = series.soundPath(signal);
                sounds.register(path, () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ID, path)));
            }
        }
        sounds.register(modBus);
    }
}
