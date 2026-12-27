package fw.ll;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

/** Mono cues have distinct envelopes for wind-up, contact and room acoustics. */
final class Chimes {
    private static final DeferredRegister<SoundEvent> sounds=DeferredRegister.create(Registries.SOUND_EVENT,Nocturne.ID);
    private static final Map<String,DeferredHolder<SoundEvent,SoundEvent>> bank=new HashMap<>();
    static void register(IEventBus bus){
        for(String name:List.of("bloom","ratchet","furnace","rack","lift","snap","pot","bird","ink","prism","edge","lens","crack","dome","pipe","whistle")){
            bank.put(name,sounds.register(name,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Nocturne.ID,name))));
        }
        sounds.register(bus);
    }
    static void cue(ServerLevel w,Vec3 at,String name,float vol,float pitch){
        w.playSound(null,at.x,at.y,at.z,bank.get(name).get(),SoundSource.BLOCKS,vol,pitch);
    }
    static void local(ServerPlayer p,String name,float vol,float pitch){
        p.playNotifySound(bank.get(name).get(),SoundSource.AMBIENT,vol,pitch);
    }
    static void action(Actor a,String clip){
        if(a.level().isClientSide)return;
        String id=switch(clip){
            case "bite" -> "snap";
            case "brace","slam" -> "pot";
            case "dive" -> "bird";
            case "strike","slip" -> "ink";
            case "charge" -> "prism";
            case "reflect","delay" -> "lens";
            case "sweep","duet","stab","clamp","ram","reverse","smash" -> "edge";
            case "phase","breach" -> "crack";
            default -> "";
        };
        if(id.isEmpty())return;
        float pitch=switch(clip){
            case "delay","smash","slam" -> .77f;
            case "stab","dive" -> 1.18f;
            default -> 1f;
        };
        a.level().playSound(null,a.getX(),a.getY(),a.getZ(),bank.get(id).get(),SoundSource.HOSTILE,a.kind==5?.79f:.42f,pitch);
    }
}
