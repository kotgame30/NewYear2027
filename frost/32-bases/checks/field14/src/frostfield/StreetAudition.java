package frostfield;

import frostbases.EquipmentSeries;
import frostbases.LocalSound;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** A single private audition of installed recordings in the selected
 * finish. No redstone, no fake combat packet and no global sound controls.
 * The horn stand routes a separate, real timed call through its post. */
final class StreetAudition {
    private StreetAudition(){}
    private record Request(Street.Bay bay,EquipmentSeries series){}
    private static final AtomicReference<Request> next=new AtomicReference<>();
    private static Request playing;
    private static volatile boolean cancel;
    private static final AtomicBoolean toggleVoices=new AtomicBoolean();
    static void toggle(){toggleVoices.set(true);}
    static void cancel(){next.set(null);cancel=true;}
    private static SimpleSoundInstance sample;
    private static int i,wait;
    static void request(Street.Bay b,EquipmentSeries series){next.set(new Request(b,series));}
    static void stop(){
        if(sample!=null)Minecraft.getInstance().getSoundManager().stop(sample);
        sample=null;
        playing=null;
        next.set(null);
    }
    static boolean playing(int id){return playing!=null && playing.bay.id()==id;}
    static void step(Minecraft mc){
        if(toggleVoices.getAndSet(false)){
            LocalSound.toggle();
            stop();
            if(mc.player!=null)mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                LocalSound.enabled()?"Личные голоса включены":"Слышны только приборы"),true);
        }
        var start=next.getAndSet(null);
        if(cancel){cancel=false;stop();}
        if(start!=null){
            boolean cancel=start.equals(playing);
            stop();
            if(cancel)return;
            playing=start;
            i=wait=0;
        }
        if(playing==null)return;
        if(!Street.active() || mc.player==null || !FieldTravel.available(mc) ||
             mc.player.distanceToSqr(playing.bay.button(2).getCenter())>225 && !playing.bay.contains(mc.player)){stop();return;}
        if(mc.isPaused() || wait-->0)return;
        if(sample!=null && mc.getSoundManager().isActive(sample))return;
        var b=playing.bay;
        if(i>=b.cues().size()){stop();return;}
        var cue=b.cues().get(i++);
        var id=ResourceLocation.fromNamespaceAndPath("frostbases",playing.series.soundPath(cue));
        sample=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id),1f,.76f);
        mc.getSoundManager().play(sample);
        wait=switch(cue){
            case WATCH_ALARM, WATCH_ANSWER, EVACUATION, CORE_BLAST->39;
            case AIM, FIX, TRIP_WARNING, TRAP_COMPRESS, TRAP_CATCH, TRAP_GATE_WARN->7;
            case ENGINE_WORK, AIR_WORK->32;
            default->14;
        };
    }
}
