package fw.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Short mono samples. One positional event per cue, never one per viewer. */
enum Foley {
    IRIS, SHUTTER, RAG, REEL, BREATH, VELVET, LATCH, FLYRAIL, DRAFT, CHATTER, FLIGHT, STRAND;
    private DeferredHolder<SoundEvent,SoundEvent> sound;
    static void register(IEventBus bus){
        var registry=DeferredRegister.create(Registries.SOUND_EVENT,"frosttheatre");
        for(var cue:values()){
            var key=cue.name().toLowerCase(java.util.Locale.ROOT);
            cue.sound=registry.register(key,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frosttheatre",key)));
        }
        registry.register(bus);
    }
    void at(ServerLevel w,BlockPos pos,float volume,float pitch){
        if(!w.hasChunkAt(pos))return;
        SoundSource source=switch(this){
            case RAG,REEL,BREATH,VELVET,CHATTER,FLIGHT,STRAND->SoundSource.HOSTILE;
            case DRAFT->SoundSource.AMBIENT;
            default->SoundSource.BLOCKS;
        };
        w.playSound(null,pos,sound.get(),source,volume,pitch);
    }
}
